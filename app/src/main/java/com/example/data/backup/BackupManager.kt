package com.example.data.backup

import android.util.Base64
import com.example.data.local.AgentEntity
import com.example.data.local.BridgeMessageEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.EmailDraftEntity
import com.example.data.local.TaskLogEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class AmkhBackupPayload(
    val agents: List<AgentEntity>,
    val messages: List<ChatMessageEntity>,
    val emailDrafts: List<EmailDraftEntity>,
    val taskLogs: List<TaskLogEntity>,
    val bridgeMessages: List<BridgeMessageEntity>
)

object BackupManager {
    private const val BACKUP_VERSION = 1
    private const val PBKDF2_ITERATIONS = 100_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12

    fun serialize(payload: AmkhBackupPayload, passphrase: String? = null): String {
        val root = JSONObject().apply {
            put("app", "AmKH")
            put("version", BACKUP_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("includesSecrets", false)

            put("agents", JSONArray().apply {
                payload.agents.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("name", a.name)
                        put("role", a.role)
                        put("systemPrompt", a.systemPrompt)
                        put("brainProvider", a.brainProvider)
                        put("modelName", a.modelName)
                        put("accentHex", a.accentHex)
                        if (a.parentAgentId != null) put("parentAgentId", a.parentAgentId)
                        put("pinned", a.pinned)
                        put("createdAt", a.createdAt)
                    })
                }
            })

            put("messages", JSONArray().apply {
                payload.messages.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("agentId", m.agentId)
                        put("sender", m.sender)
                        put("authorName", m.authorName)
                        put("content", m.content)
                        if (m.translatedContent != null) put("translatedContent", m.translatedContent)
                        if (m.translatedLang != null) put("translatedLang", m.translatedLang)
                        put("brainUsed", m.brainUsed)
                        put("timestamp", m.timestamp)
                    })
                }
            })

            put("emailDrafts", JSONArray().apply {
                payload.emailDrafts.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("agentId", d.agentId)
                        put("recipient", d.recipient)
                        put("subject", d.subject)
                        put("body", d.body)
                        put("status", d.status)
                        if (d.safetyNote != null) put("safetyNote", d.safetyNote)
                        put("safetyChecked", d.safetyChecked)
                        put("createdAt", d.createdAt)
                        put("updatedAt", d.updatedAt)
                    })
                }
            })

            put("taskLogs", JSONArray().apply {
                payload.taskLogs.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("agentId", t.agentId)
                        put("title", t.title)
                        put("source", t.source)
                        put("brainUsed", t.brainUsed)
                        put("completed", t.completed)
                        put("timestamp", t.timestamp)
                    })
                }
            })

            put("bridgeMessages", JSONArray().apply {
                payload.bridgeMessages.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("channel", b.channel)
                        put("direction", b.direction)
                        put("externalSender", b.externalSender)
                        put("externalChatId", b.externalChatId)
                        if (b.targetAgentId != null) put("targetAgentId", b.targetAgentId)
                        put("targetAgentName", b.targetAgentName)
                        put("content", b.content)
                        put("status", b.status)
                        put("timestamp", b.timestamp)
                    })
                }
            })
        }

        val plainJson = root.toString(2)
        if (passphrase.isNullOrBlank()) return plainJson

        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val secretKey = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        return JSONObject().apply {
            put("app", "AmKH")
            put("encrypted", true)
            put("kdf", "PBKDF2WithHmacSHA256")
            put("iterations", PBKDF2_ITERATIONS)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("data", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }.toString(2)
    }

    fun deserialize(rawText: String, passphrase: String? = null): AmkhBackupPayload {
        val outer = JSONObject(rawText)
        val root = if (outer.optBoolean("encrypted", false)) {
            require(!passphrase.isNullOrBlank()) { "This backup is encrypted. Please enter your passphrase." }
            val salt = Base64.decode(outer.getString("salt"), Base64.NO_WRAP)
            val iv = Base64.decode(outer.getString("iv"), Base64.NO_WRAP)
            val ciphertext = Base64.decode(outer.getString("data"), Base64.NO_WRAP)
            val iterations = outer.optInt("iterations", PBKDF2_ITERATIONS)
            val key = deriveKey(passphrase, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val plain = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            JSONObject(plain)
        } else {
            outer
        }

        require(root.optString("app") == "AmKH") { "Not a valid AmKH backup file." }

        val agents = parseArray(root.optJSONArray("agents")) { o ->
            AgentEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                role = o.optString("role"),
                systemPrompt = o.optString("systemPrompt"),
                brainProvider = o.optString("brainProvider", "GEMINI"),
                modelName = o.optString("modelName", "gemini-4-hydrogen"),
                accentHex = o.optString("accentHex", "#38BDF8"),
                parentAgentId = o.optString("parentAgentId").takeIf { it.isNotBlank() },
                pinned = o.optBoolean("pinned", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val messages = parseArray(root.optJSONArray("messages")) { o ->
            ChatMessageEntity(
                id = o.getString("id"),
                agentId = o.getString("agentId"),
                sender = o.optString("sender", "AGENT"),
                authorName = o.optString("authorName"),
                content = o.optString("content"),
                translatedContent = o.optString("translatedContent").takeIf { it.isNotBlank() },
                translatedLang = o.optString("translatedLang").takeIf { it.isNotBlank() },
                brainUsed = o.optString("brainUsed", "GEMINI"),
                timestamp = o.optLong("timestamp", System.currentTimeMillis())
            )
        }

        val emailDrafts = parseArray(root.optJSONArray("emailDrafts")) { o ->
            EmailDraftEntity(
                id = o.getString("id"),
                agentId = o.getString("agentId"),
                recipient = o.optString("recipient"),
                subject = o.optString("subject"),
                body = o.optString("body"),
                status = o.optString("status", "DRAFT"),
                safetyNote = o.optString("safetyNote").takeIf { it.isNotBlank() },
                safetyChecked = o.optBoolean("safetyChecked", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val taskLogs = parseArray(root.optJSONArray("taskLogs")) { o ->
            TaskLogEntity(
                id = o.getString("id"),
                agentId = o.getString("agentId"),
                title = o.optString("title"),
                source = o.optString("source", "APP"),
                brainUsed = o.optString("brainUsed", "GEMINI"),
                completed = o.optBoolean("completed", true),
                timestamp = o.optLong("timestamp", System.currentTimeMillis())
            )
        }

        val bridgeMessages = parseArray(root.optJSONArray("bridgeMessages")) { o ->
            BridgeMessageEntity(
                id = o.getString("id"),
                channel = o.optString("channel", "TELEGRAM"),
                direction = o.optString("direction", "INBOUND"),
                externalSender = o.optString("externalSender"),
                externalChatId = o.optString("externalChatId"),
                targetAgentId = o.optString("targetAgentId").takeIf { it.isNotBlank() },
                targetAgentName = o.optString("targetAgentName"),
                content = o.optString("content"),
                status = o.optString("status", "Synced"),
                timestamp = o.optLong("timestamp", System.currentTimeMillis())
            )
        }

        return AmkhBackupPayload(
            agents = agents,
            messages = messages,
            emailDrafts = emailDrafts,
            taskLogs = taskLogs,
            bridgeMessages = bridgeMessages
        )
    }

    fun isEncryptedBackup(rawText: String): Boolean = try {
        JSONObject(rawText).optBoolean("encrypted", false)
    } catch (_: Exception) {
        false
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val encoded = factory.generateSecret(spec).encoded
        return SecretKeySpec(encoded, "AES")
    }

    private fun <T> parseArray(array: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                add(mapper(array.getJSONObject(i)))
            }
        }
    }
}
