package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class BrainProvider(val displayName: String, val defaultModel: String) {
    GEMINI("Gemini (Built-in)", "gemini-4-hydrogen"),
    OPENAI("ChatGPT (OpenAI)", "gpt-4o-mini"),
    CLAUDE("Claude (Anthropic)", "claude-sonnet-4-20250514"),
    CUSTOM("Custom AI", "gpt-4o-mini")
}

enum class MessageSender {
    USER,
    AGENT,
    SUB_AGENT,
    TELEGRAM,
    WHATSAPP
}

enum class EmailStatus {
    DRAFT,
    PENDING_APPROVAL,
    HANDED_OFF
}

enum class TaskSource {
    APP,
    VOICE,
    TELEGRAM,
    WHATSAPP
}

enum class BridgeChannel {
    TELEGRAM,
    WHATSAPP
}

enum class BridgeDirection {
    INBOUND,
    OUTBOUND
}

enum class AccentPalette(val label: String) {
    ELECTRIC_CYAN("Cyan"),
    DUCK_GOLD("Duck Gold"),
    MINT_PULSE("Mint"),
    CORAL_GLOW("Coral"),
    VIOLET_SPARK("Violet")
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class AppLanguage(val code: String, val nativeName: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी"),
    SPANISH("es", "Español")
}

enum class DashboardWidget(val titleKey: String) {
    HERO_BOT("hero_bot"),
    STATS_OVERVIEW("stats_overview"),
    TASK_CHART("task_chart"),
    PENDING_EMAILS("pending_emails"),
    BRAIN_SPLIT("brain_split"),
    BRIDGE_STATUS("bridge_status"),
    QUICK_ACTIONS("quick_actions")
}

@Entity(tableName = "agents")
data class AgentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val role: String,
    val systemPrompt: String,
    val brainProvider: String = BrainProvider.GEMINI.name,
    val modelName: String = BrainProvider.GEMINI.defaultModel,
    val accentHex: String = "#38BDF8",
    val parentAgentId: String? = null,
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun provider(): BrainProvider =
        BrainProvider.entries.firstOrNull { it.name == brainProvider } ?: BrainProvider.GEMINI
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val agentId: String,
    val sender: String,
    val authorName: String,
    val content: String,
    val translatedContent: String? = null,
    val translatedLang: String? = null,
    val brainUsed: String = BrainProvider.GEMINI.name,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun senderType(): MessageSender =
        MessageSender.entries.firstOrNull { it.name == sender } ?: MessageSender.AGENT
}

@Entity(tableName = "email_drafts")
data class EmailDraftEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val agentId: String,
    val recipient: String,
    val subject: String,
    val body: String,
    val status: String = EmailStatus.PENDING_APPROVAL.name,
    val safetyNote: String? = null,
    val safetyChecked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun emailStatus(): EmailStatus =
        EmailStatus.entries.firstOrNull { it.name == status } ?: EmailStatus.DRAFT
}

@Entity(tableName = "task_logs")
data class TaskLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val agentId: String,
    val title: String,
    val source: String = TaskSource.APP.name,
    val brainUsed: String = BrainProvider.GEMINI.name,
    val completed: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun taskSource(): TaskSource =
        TaskSource.entries.firstOrNull { it.name == source } ?: TaskSource.APP
}

@Entity(tableName = "bridge_messages")
data class BridgeMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val channel: String,
    val direction: String,
    val externalSender: String,
    val externalChatId: String,
    val targetAgentId: String?,
    val targetAgentName: String,
    val content: String,
    val status: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun channelType(): BridgeChannel =
        BridgeChannel.entries.firstOrNull { it.name == channel } ?: BridgeChannel.TELEGRAM

    fun directionType(): BridgeDirection =
        BridgeDirection.entries.firstOrNull { it.name == direction } ?: BridgeDirection.INBOUND
}
