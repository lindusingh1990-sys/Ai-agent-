package com.example.data.messaging

import com.example.data.local.AgentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class TelegramBotInfo(
    val id: Long,
    val username: String,
    val firstName: String
)

data class TelegramIncomingMessage(
    val updateId: Long,
    val chatId: String,
    val senderName: String,
    val text: String,
    val timestampMs: Long
)

sealed interface RemoteCommand {
    data object Help : RemoteCommand
    data object ListAgents : RemoteCommand
    data object Status : RemoteCommand
    data class DraftEmail(val instruction: String) : RemoteCommand
    data class RunAgentTask(val targetAgent: AgentEntity?, val prompt: String) : RemoteCommand
}

class TelegramBridgeClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(token: String) = "https://api.telegram.org/bot${token.trim()}"

    suspend fun verifyBot(token: String): Result<TelegramBotInfo> = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter your Telegram Bot Token from @BotFather."))
        }
        try {
            val req = Request.Builder()
                .url("${baseUrl(token)}/getMe")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw)
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    return@withContext Result.failure(
                        IllegalStateException(json.optString("description", "HTTP ${resp.code}: Invalid bot token"))
                    )
                }
                val result = json.getJSONObject("result")
                Result.success(
                    TelegramBotInfo(
                        id = result.optLong("id", 0L),
                        username = result.optString("username"),
                        firstName = result.optString("first_name", "AmKH Bot")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchUpdates(token: String, lastUpdateId: Long): Result<List<TelegramIncomingMessage>> =
        withContext(Dispatchers.IO) {
            if (token.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Configure your Telegram Bot Token first."))
            }
            try {
                val offsetParam = if (lastUpdateId > 0L) "?timeout=0&offset=${lastUpdateId + 1}" else "?timeout=0"
                val req = Request.Builder()
                    .url("${baseUrl(token)}/getUpdates$offsetParam")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val json = JSONObject(raw)
                    if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                        return@withContext Result.failure(
                            IllegalStateException(json.optString("description", "Failed to read updates (HTTP ${resp.code})"))
                        )
                    }
                    val arr = json.optJSONArray("result") ?: return@withContext Result.success(emptyList())
                    val list = mutableListOf<TelegramIncomingMessage>()
                    for (i in 0 until arr.length()) {
                        val update = arr.getJSONObject(i)
                        val updateId = update.optLong("update_id", 0L)
                        val msg = update.optJSONObject("message") ?: update.optJSONObject("edited_message") ?: continue
                        val text = msg.optString("text").takeIf { it.isNotBlank() } ?: continue
                        val chat = msg.optJSONObject("chat") ?: continue
                        val chatId = chat.opt("id")?.toString() ?: continue
                        val from = msg.optJSONObject("from")
                        val senderName = buildString {
                            val first = from?.optString("first_name").orEmpty()
                            val last = from?.optString("last_name").orEmpty()
                            val user = from?.optString("username").orEmpty()
                            append(listOf(first, last).filter { it.isNotBlank() }.joinToString(" "))
                            if (isEmpty() && user.isNotBlank()) append("@$user")
                            if (isEmpty()) append("Telegram User")
                        }
                        val dateSec = msg.optLong("date", System.currentTimeMillis() / 1000L)
                        list.add(
                            TelegramIncomingMessage(
                                updateId = updateId,
                                chatId = chatId,
                                senderName = senderName,
                                text = text.trim(),
                                timestampMs = dateSec * 1000L
                            )
                        )
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun sendMessage(token: String, chatId: String, text: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (token.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Telegram Bot Token is not configured."))
            }
            if (chatId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Chat ID is missing. Send any message to your bot and pull updates to auto-detect it."))
            }
            try {
                val payload = JSONObject()
                    .put("chat_id", chatId.trim())
                    .put("text", text.take(4000))
                val req = Request.Builder()
                    .url("${baseUrl(token)}/sendMessage")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val json = JSONObject(raw)
                    if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                        return@withContext Result.failure(
                            IllegalStateException(json.optString("description", "HTTP ${resp.code}: Failed to send Telegram message"))
                        )
                    }
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    companion object {
        fun parseRemoteCommand(rawText: String, agents: List<AgentEntity>): RemoteCommand {
            val trimmed = rawText.trim()
            val lower = trimmed.lowercase()
            return when {
                lower == "/start" || lower == "/help" -> RemoteCommand.Help
                lower == "/agents" -> RemoteCommand.ListAgents
                lower == "/status" -> RemoteCommand.Status
                lower.startsWith("/email ") -> RemoteCommand.DraftEmail(trimmed.substringAfter(" ").trim())
                trimmed.startsWith("@") -> {
                    val token = trimmed.substringAfter("@").substringBefore(" ").trim()
                    val rest = trimmed.substringAfter(" ", "").trim()
                    val match = agents.firstOrNull {
                        it.name.equals(token, ignoreCase = true) ||
                            it.name.replace(" ", "").equals(token, ignoreCase = true)
                    }
                    if (match != null && rest.isNotBlank()) {
                        RemoteCommand.RunAgentTask(match, rest)
                    } else {
                        RemoteCommand.RunAgentTask(null, trimmed)
                    }
                }
                else -> RemoteCommand.RunAgentTask(null, trimmed)
            }
        }
    }
}
