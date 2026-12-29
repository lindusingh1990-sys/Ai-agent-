package com.example.data.ai

import android.util.Log
import com.example.data.local.BrainProvider
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MessageSender
import com.example.data.preferences.SecretCredentials
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "AiBrainRouter"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class GeneratedEmailDraft(
    val recipient: String,
    val subject: String,
    val body: String,
    val safetyNote: String
)

data class ScamScanResult(
    val riskLevel: String,
    val summary: String,
    val safeToProceed: Boolean
)

class AiBrainRouter {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val emailDraftSchema = Schema.obj(
        properties = mapOf(
            "recipient" to Schema.string(description = "Recipient email address if known, otherwise empty string"),
            "subject" to Schema.string(description = "Clear concise email subject line"),
            "body" to Schema.string(description = "Polite complete email body"),
            "safetyNote" to Schema.string(description = "Short safety check note warning of any scam/phishing signs or confirming draft looks safe to review")
        )
    )

    private val scamScanSchema = Schema.obj(
        properties = mapOf(
            "riskLevel" to Schema.enumeration(listOf("LOW", "CAUTION", "HIGH"), description = "Scam/phishing risk rating"),
            "summary" to Schema.string(description = "Brief 1-2 sentence explanation of risks or confirmation"),
            "safeToProceed" to Schema.boolean(description = "True if no strong phishing or scam markers were detected")
        )
    )

    private fun geminiModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: String? = null,
        schema: Schema? = null
    ): GenerativeModel {
        val sysContent = systemInstruction?.takeIf { it.isNotBlank() }?.let {
            content { text(it) }
        }
        val config = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            if (schema != null) {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
            }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            systemInstruction = sysContent
        )
    }

    private val primaryEmailModel by lazy {
        geminiModel("gemini-4-hydrogen", ThinkingLevel.LOW, schema = emailDraftSchema)
    }
    private val fallbackEmailModel by lazy {
        geminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, schema = emailDraftSchema)
    }

    private val primaryScanModel by lazy {
        geminiModel("gemini-4-hydrogen", ThinkingLevel.LOW, schema = scamScanSchema)
    }
    private val fallbackScanModel by lazy {
        geminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, schema = scamScanSchema)
    }

    private val primaryTranslateModel by lazy {
        geminiModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstruction = "Translate accurately while preserving tone and emojis. Return only the translated text with no preamble."
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamAgentReply(
        provider: BrainProvider,
        modelName: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userMessage: String,
        secrets: SecretCredentials,
        customBaseUrl: String,
        customModel: String,
        onChunk: (String) -> Unit
    ): Result<String> {
        return try {
            val reply = when (provider) {
                BrainProvider.GEMINI -> {
                    val primary = geminiModel(
                        modelName = "gemini-4-hydrogen",
                        level = ThinkingLevel.LOW,
                        systemInstruction = systemPrompt
                    )
                    val fallback = geminiModel(
                        modelName = "gemini-3.5-flash-lite",
                        level = ThinkingLevel.MINIMAL,
                        systemInstruction = systemPrompt
                    )
                    val chatHistory = history.takeLast(16).map { msg ->
                        val role = if (msg.senderType() == MessageSender.USER ||
                            msg.senderType() == MessageSender.TELEGRAM ||
                            msg.senderType() == MessageSender.WHATSAPP
                        ) "user" else "model"
                        content(role) { text(msg.content) }
                    }
                    runWithFallback(primary, fallback) { model ->
                        val buffer = StringBuilder()
                        val chat = model.startChat(history = chatHistory)
                        chat.sendMessageStream(userMessage).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                buffer.append(delta)
                                onChunk(buffer.toString())
                            }
                        }
                        buffer.toString()
                    }
                }

                BrainProvider.OPENAI -> {
                    require(secrets.openAiKey.isNotBlank()) {
                        "ChatGPT API key missing. Add your key in Settings -> AI Brains or switch this agent to Gemini."
                    }
                    val text = callOpenAiCompatible(
                        url = "https://api.openai.com/v1/chat/completions",
                        apiKey = secrets.openAiKey,
                        model = modelName.ifBlank { BrainProvider.OPENAI.defaultModel },
                        systemPrompt = systemPrompt,
                        history = history,
                        userMessage = userMessage
                    )
                    onChunk(text)
                    text
                }

                BrainProvider.CLAUDE -> {
                    require(secrets.claudeKey.isNotBlank()) {
                        "Claude API key missing. Add your key in Settings -> AI Brains or switch this agent to Gemini."
                    }
                    val text = callAnthropic(
                        apiKey = secrets.claudeKey,
                        model = modelName.ifBlank { BrainProvider.CLAUDE.defaultModel },
                        systemPrompt = systemPrompt,
                        history = history,
                        userMessage = userMessage
                    )
                    onChunk(text)
                    text
                }

                BrainProvider.CUSTOM -> {
                    require(customBaseUrl.isNotBlank() && secrets.customApiKey.isNotBlank()) {
                        "Custom AI endpoint or API key missing. Configure it in Settings -> AI Brains."
                    }
                    val normalized = customBaseUrl.trimEnd('/')
                    val url = if (normalized.endsWith("/chat/completions")) normalized else "$normalized/chat/completions"
                    val text = callOpenAiCompatible(
                        url = url,
                        apiKey = secrets.customApiKey,
                        model = customModel.ifBlank { modelName.ifBlank { "gpt-4o-mini" } },
                        systemPrompt = systemPrompt,
                        history = history,
                        userMessage = userMessage
                    )
                    onChunk(text)
                    text
                }
            }

            if (reply.isBlank()) {
                Result.failure(IllegalStateException("Model returned an empty response."))
            } else {
                Result.success(reply.trim())
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI generation timed out", e)
            Result.failure(Exception("Response timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI brain failure (${provider.name})", e)
            Result.failure(e)
        }
    }

    suspend fun draftOrReviseEmail(
        instruction: String,
        existingRecipient: String = "",
        existingSubject: String = "",
        existingBody: String = ""
    ): Result<GeneratedEmailDraft> {
        return try {
            val prompt = buildString {
                appendLine("Create or revise an email based on the user's instruction.")
                appendLine("Instruction: $instruction")
                if (existingRecipient.isNotBlank() || existingSubject.isNotBlank() || existingBody.isNotBlank()) {
                    appendLine("Current draft:")
                    appendLine("To: $existingRecipient")
                    appendLine("Subject: $existingSubject")
                    appendLine("Body: $existingBody")
                }
                appendLine("Also check whether the instruction/draft involves any sensitive data sharing, OTPs, money transfers, or suspicious requests and note it in safetyNote.")
            }

            val jsonText = runWithFallback(primaryEmailModel, fallbackEmailModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Draft model returned empty output."))
            }
            val json = JSONObject(jsonText)
            Result.success(
                GeneratedEmailDraft(
                    recipient = json.optString("recipient", existingRecipient),
                    subject = json.optString("subject", existingSubject),
                    body = json.optString("body", existingBody),
                    safetyNote = json.optString("safetyNote", "Please review recipient and links before sending.")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Email drafting timed out", e)
            Result.failure(Exception("Email draft timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Email draft generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun scanForScamRisk(recipient: String, subject: String, body: String): Result<ScamScanResult> {
        return try {
            val prompt = """
                Analyze this outgoing email draft for potential scam, phishing, accidental secret leakage (passwords/OTPs/bank details), or suspicious links.
                Recipient: $recipient
                Subject: $subject
                Body: $body
            """.trimIndent()
            val jsonText = runWithFallback(primaryScanModel, fallbackScanModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Safety scan returned empty result."))
            }
            val json = JSONObject(jsonText)
            Result.success(
                ScamScanResult(
                    riskLevel = json.optString("riskLevel", "LOW"),
                    summary = json.optString("summary", "Double-check recipient email before sending."),
                    safeToProceed = json.optBoolean("safeToProceed", true)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Safety scan timed out. Please review manually before sending."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Scam scan failed", e)
            Result.failure(e)
        }
    }

    suspend fun translateText(text: String, targetLanguageName: String): Result<String> {
        return try {
            val response = withTimeout(PRIMARY_TIMEOUT_MS) {
                val buffer = StringBuilder()
                primaryTranslateModel
                    .generateContentStream("Translate the following text into $targetLanguageName:\n\n$text")
                    .collect { chunk -> buffer.append(chunk.text.orEmpty()) }
                buffer.toString()
            }
            if (response.isBlank()) Result.failure(IllegalStateException("Translation returned empty."))
            else Result.success(response.trim())
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Translation timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(e)
        }
    }

    private suspend fun callOpenAiCompatible(
        url: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userMessage: String
    ): String = withContext(Dispatchers.IO) {
        val messages = JSONArray().apply {
            if (systemPrompt.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
            }
            history.takeLast(14).forEach { msg ->
                val role = if (msg.senderType() == MessageSender.USER ||
                    msg.senderType() == MessageSender.TELEGRAM ||
                    msg.senderType() == MessageSender.WHATSAPP
                ) "user" else "assistant"
                put(JSONObject().put("role", role).put("content", msg.content))
            }
            put(JSONObject().put("role", "user").put("content", userMessage))
        }
        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("temperature", 0.7)

        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Provider HTTP ${resp.code}: ${extractErrorMessage(raw)}")
            }
            val json = JSONObject(raw)
            json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }
    }

    private suspend fun callAnthropic(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userMessage: String
    ): String = withContext(Dispatchers.IO) {
        val messages = JSONArray().apply {
            history.takeLast(14).forEach { msg ->
                val role = if (msg.senderType() == MessageSender.USER ||
                    msg.senderType() == MessageSender.TELEGRAM ||
                    msg.senderType() == MessageSender.WHATSAPP
                ) "user" else "assistant"
                put(JSONObject().put("role", role).put("content", msg.content))
            }
            put(JSONObject().put("role", "user").put("content", userMessage))
        }
        val payload = JSONObject()
            .put("model", model)
            .put("max_tokens", 1024)
            .put("system", systemPrompt)
            .put("messages", messages)

        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Claude HTTP ${resp.code}: ${extractErrorMessage(raw)}")
            }
            val json = JSONObject(raw)
            val contentArr = json.getJSONArray("content")
            buildString {
                for (i in 0 until contentArr.length()) {
                    val item = contentArr.getJSONObject(i)
                    if (item.optString("type") == "text") {
                        append(item.optString("text"))
                    }
                }
            }
        }
    }

    private fun extractErrorMessage(raw: String): String {
        return try {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: raw.take(180)
        } catch (_: Exception) {
            raw.take(180)
        }
    }
}
