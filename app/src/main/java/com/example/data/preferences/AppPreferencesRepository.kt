package com.example.data.preferences

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.AccentPalette
import com.example.data.local.AppLanguage
import com.example.data.local.DashboardWidget
import com.example.data.local.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.amkhDataStore: DataStore<Preferences> by preferencesDataStore(name = "amkh_settings")

data class AppPreferences(
    val hasAcceptedConsent: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.ELECTRIC_CYAN,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val enabledWidgets: Set<DashboardWidget> = DashboardWidget.entries.toSet(),
    val ttsEnabled: Boolean = false,
    val telegramBotUsername: String = "",
    val telegramLastUpdateId: Long = 0L,
    val telegramDefaultAgentId: String = "agent-quack-pilot",
    val telegramAutoReply: Boolean = true,
    val telegramAutoPollOnOpen: Boolean = false,
    val whatsappDefaultNumber: String = "",
    val whatsappDefaultAgentId: String = "agent-quack-pilot",
    val customBaseUrl: String = "",
    val customModel: String = "gpt-4o-mini"
)

data class SecretCredentials(
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val openAiKey: String = "",
    val claudeKey: String = "",
    val customApiKey: String = ""
) {
    val hasTelegramConfigured: Boolean
        get() = telegramBotToken.isNotBlank()

    val hasOpenAiKey: Boolean
        get() = openAiKey.isNotBlank()

    val hasClaudeKey: Boolean
        get() = claudeKey.isNotBlank()

    val hasCustomKey: Boolean
        get() = customApiKey.isNotBlank()
}

private class KeystoreSecretVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("amkh_secret_vault", Context.MODE_PRIVATE)
    private val keyAlias = "amkh_vault_aes_key"

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    fun save(key: String, value: String) {
        if (value.isBlank()) {
            prefs.edit().remove(key).apply()
            return
        }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            prefs.edit().putString(key, Base64.encodeToString(combined, Base64.NO_WRAP)).apply()
        } catch (_: Exception) {
            prefs.edit().remove(key).apply()
        }
    }

    fun read(key: String): String {
        val encoded = prefs.getString(key, null) ?: return ""
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherText = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }
}

class AppPreferencesRepository(private val context: Context) {
    private val vault = KeystoreSecretVault(context)

    private object Keys {
        val CONSENT = booleanPreferencesKey("consent_accepted")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_palette")
        val LANGUAGE = stringPreferencesKey("language_code")
        val WIDGETS = stringSetPreferencesKey("enabled_widgets")
        val TTS = booleanPreferencesKey("tts_enabled")
        val TG_USERNAME = stringPreferencesKey("tg_bot_username")
        val TG_OFFSET = longPreferencesKey("tg_last_update_id")
        val TG_DEFAULT_AGENT = stringPreferencesKey("tg_default_agent_id")
        val TG_AUTO_REPLY = booleanPreferencesKey("tg_auto_reply")
        val TG_AUTO_POLL = booleanPreferencesKey("tg_auto_poll")
        val WA_DEFAULT_NUMBER = stringPreferencesKey("wa_default_number")
        val WA_DEFAULT_AGENT = stringPreferencesKey("wa_default_agent_id")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
        val CUSTOM_MODEL = stringPreferencesKey("custom_model")
    }

    private val _secrets = MutableStateFlow(loadSecrets())
    val secrets: StateFlow<SecretCredentials> = _secrets.asStateFlow()

    val preferences: Flow<AppPreferences> = context.amkhDataStore.data.map { prefs ->
        val savedWidgets = prefs[Keys.WIDGETS]?.mapNotNull { name ->
            DashboardWidget.entries.firstOrNull { it.name == name }
        }?.toSet() ?: DashboardWidget.entries.toSet()

        AppPreferences(
            hasAcceptedConsent = prefs[Keys.CONSENT] ?: false,
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.DARK,
            accentPalette = AccentPalette.entries.firstOrNull { it.name == prefs[Keys.ACCENT] }
                ?: AccentPalette.ELECTRIC_CYAN,
            language = AppLanguage.entries.firstOrNull { it.code == prefs[Keys.LANGUAGE] }
                ?: AppLanguage.ENGLISH,
            enabledWidgets = if (savedWidgets.isEmpty()) setOf(DashboardWidget.HERO_BOT) else savedWidgets,
            ttsEnabled = prefs[Keys.TTS] ?: false,
            telegramBotUsername = prefs[Keys.TG_USERNAME] ?: "",
            telegramLastUpdateId = prefs[Keys.TG_OFFSET] ?: 0L,
            telegramDefaultAgentId = prefs[Keys.TG_DEFAULT_AGENT] ?: "agent-quack-pilot",
            telegramAutoReply = prefs[Keys.TG_AUTO_REPLY] ?: true,
            telegramAutoPollOnOpen = prefs[Keys.TG_AUTO_POLL] ?: false,
            whatsappDefaultNumber = prefs[Keys.WA_DEFAULT_NUMBER] ?: "",
            whatsappDefaultAgentId = prefs[Keys.WA_DEFAULT_AGENT] ?: "agent-quack-pilot",
            customBaseUrl = prefs[Keys.CUSTOM_BASE_URL] ?: "",
            customModel = prefs[Keys.CUSTOM_MODEL] ?: "gpt-4o-mini"
        )
    }

    private fun loadSecrets(): SecretCredentials = SecretCredentials(
        telegramBotToken = vault.read("tg_token"),
        telegramChatId = vault.read("tg_chat_id"),
        openAiKey = vault.read("openai_key"),
        claudeKey = vault.read("claude_key"),
        customApiKey = vault.read("custom_key")
    )

    suspend fun setConsentAccepted(accepted: Boolean) {
        context.amkhDataStore.edit { it[Keys.CONSENT] = accepted }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.amkhDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.amkhDataStore.edit { it[Keys.ACCENT] = palette.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.amkhDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setWidgetEnabled(widget: DashboardWidget, enabled: Boolean) {
        context.amkhDataStore.edit { prefs ->
            val current = prefs[Keys.WIDGETS]?.toMutableSet()
                ?: DashboardWidget.entries.map { it.name }.toMutableSet()
            if (enabled) current.add(widget.name) else current.remove(widget.name)
            prefs[Keys.WIDGETS] = current
        }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.amkhDataStore.edit { it[Keys.TTS] = enabled }
    }

    suspend fun updateTelegramSettings(
        botToken: String,
        chatId: String,
        botUsername: String,
        defaultAgentId: String,
        autoReply: Boolean,
        autoPollOnOpen: Boolean
    ) {
        vault.save("tg_token", botToken.trim())
        vault.save("tg_chat_id", chatId.trim())
        _secrets.value = loadSecrets()
        context.amkhDataStore.edit {
            it[Keys.TG_USERNAME] = botUsername.trim().removePrefix("@")
            it[Keys.TG_DEFAULT_AGENT] = defaultAgentId
            it[Keys.TG_AUTO_REPLY] = autoReply
            it[Keys.TG_AUTO_POLL] = autoPollOnOpen
        }
    }

    suspend fun updateTelegramOffset(offset: Long) {
        context.amkhDataStore.edit { it[Keys.TG_OFFSET] = offset }
    }

    suspend fun updateTelegramChatId(chatId: String) {
        vault.save("tg_chat_id", chatId.trim())
        _secrets.value = loadSecrets()
    }

    suspend fun updateWhatsAppSettings(defaultNumber: String, defaultAgentId: String) {
        context.amkhDataStore.edit {
            it[Keys.WA_DEFAULT_NUMBER] = defaultNumber.trim()
            it[Keys.WA_DEFAULT_AGENT] = defaultAgentId
        }
    }

    suspend fun updateAiKeys(
        openAiKey: String,
        claudeKey: String,
        customBaseUrl: String,
        customApiKey: String,
        customModel: String
    ) {
        vault.save("openai_key", openAiKey.trim())
        vault.save("claude_key", claudeKey.trim())
        vault.save("custom_key", customApiKey.trim())
        _secrets.value = loadSecrets()
        context.amkhDataStore.edit {
            it[Keys.CUSTOM_BASE_URL] = customBaseUrl.trim()
            it[Keys.CUSTOM_MODEL] = customModel.trim().ifBlank { "gpt-4o-mini" }
        }
    }
}
