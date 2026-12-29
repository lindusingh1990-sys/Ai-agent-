package com.example.data.repository

import com.example.data.ai.AiBrainRouter
import com.example.data.ai.GeneratedEmailDraft
import com.example.data.ai.ScamScanResult
import com.example.data.backup.AmkhBackupPayload
import com.example.data.backup.BackupManager
import com.example.data.local.AmkhDao
import com.example.data.local.AgentEntity
import com.example.data.local.BridgeChannel
import com.example.data.local.BridgeDirection
import com.example.data.local.BridgeMessageEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.EmailDraftEntity
import com.example.data.local.EmailStatus
import com.example.data.local.MessageSender
import com.example.data.local.StarterAgents
import com.example.data.local.TaskLogEntity
import com.example.data.local.TaskSource
import com.example.data.messaging.TelegramBotInfo
import com.example.data.messaging.TelegramBridgeClient
import com.example.data.messaging.TelegramIncomingMessage
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.SecretCredentials
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

class AmkhRepository(
    private val dao: AmkhDao,
    val prefsRepo: AppPreferencesRepository,
    val aiRouter: AiBrainRouter = AiBrainRouter(),
    val telegramClient: TelegramBridgeClient = TelegramBridgeClient()
) {
    val agents: Flow<List<AgentEntity>> = dao.observeAgents()
    val recentMessages: Flow<List<ChatMessageEntity>> = dao.observeRecentMessages()
    val emailDrafts: Flow<List<EmailDraftEntity>> = dao.observeEmailDrafts()
    val taskLogs: Flow<List<TaskLogEntity>> = dao.observeTaskLogs()
    val bridgeMessages: Flow<List<BridgeMessageEntity>> = dao.observeBridgeMessages()
    val preferences: Flow<AppPreferences> = prefsRepo.preferences
    val secrets: StateFlow<SecretCredentials> = prefsRepo.secrets

    fun observeMessages(agentId: String): Flow<List<ChatMessageEntity>> = dao.observeMessagesForAgent(agentId)

    suspend fun ensureStarterAgentsSeeded() {
        if (dao.getAllAgentsOnce().isEmpty()) {
            dao.upsertAgents(StarterAgents.defaults())
            dao.upsertMessages(StarterAgents.starterWelcomeMessages())
        }
    }

    suspend fun saveAgent(agent: AgentEntity) = dao.upsertAgent(agent)
    suspend fun deleteAgent(agentId: String) = dao.deleteAgentWithChildren(agentId)
    suspend fun saveMessage(message: ChatMessageEntity) = dao.upsertMessage(message)
    suspend fun saveTranslation(messageId: String, translated: String, lang: String) =
        dao.updateMessageTranslation(messageId, translated, lang)
    suspend fun clearAgentChat(agentId: String) = dao.clearChatForAgent(agentId)

    suspend fun saveEmailDraft(draft: EmailDraftEntity) = dao.upsertEmailDraft(draft)
    suspend fun deleteEmailDraft(id: String) = dao.deleteEmailDraft(id)

    suspend fun logTask(
        agentId: String,
        title: String,
        source: TaskSource,
        brainUsed: String
    ) {
        dao.insertTaskLog(
            TaskLogEntity(
                agentId = agentId,
                title = title.take(120),
                source = source.name,
                brainUsed = brainUsed,
                completed = true
            )
        )
    }

    suspend fun logBridgeMessage(
        channel: BridgeChannel,
        direction: BridgeDirection,
        externalSender: String,
        externalChatId: String,
        targetAgentId: String?,
        targetAgentName: String,
        content: String,
        status: String
    ) {
        dao.insertBridgeMessage(
            BridgeMessageEntity(
                channel = channel.name,
                direction = direction.name,
                externalSender = externalSender,
                externalChatId = externalChatId,
                targetAgentId = targetAgentId,
                targetAgentName = targetAgentName,
                content = content,
                status = status
            )
        )
    }

    suspend fun clearBridgeLogs() = dao.clearBridgeMessages()

    suspend fun streamReply(
        agent: AgentEntity,
        history: List<ChatMessageEntity>,
        prompt: String,
        onChunk: (String) -> Unit
    ): Result<String> {
        val prefs = prefsRepo.preferences.first()
        val creds = prefsRepo.secrets.value
        return aiRouter.streamAgentReply(
            provider = agent.provider(),
            modelName = agent.modelName,
            systemPrompt = agent.systemPrompt,
            history = history,
            userMessage = prompt,
            secrets = creds,
            customBaseUrl = prefs.customBaseUrl,
            customModel = prefs.customModel,
            onChunk = onChunk
        )
    }

    suspend fun draftOrReviseEmail(
        instruction: String,
        existing: EmailDraftEntity? = null
    ): Result<GeneratedEmailDraft> = aiRouter.draftOrReviseEmail(
        instruction = instruction,
        existingRecipient = existing?.recipient.orEmpty(),
        existingSubject = existing?.subject.orEmpty(),
        existingBody = existing?.body.orEmpty()
    )

    suspend fun scanEmailForScam(draft: EmailDraftEntity): Result<ScamScanResult> =
        aiRouter.scanForScamRisk(draft.recipient, draft.subject, draft.body)

    suspend fun translate(text: String, targetLangName: String): Result<String> =
        aiRouter.translateText(text, targetLangName)

    suspend fun verifyTelegramBot(token: String): Result<TelegramBotInfo> =
        telegramClient.verifyBot(token)

    suspend fun fetchTelegramUpdates(token: String, offset: Long): Result<List<TelegramIncomingMessage>> =
        telegramClient.fetchUpdates(token, offset)

    suspend fun sendTelegramMessage(token: String, chatId: String, text: String): Result<Unit> =
        telegramClient.sendMessage(token, chatId, text)

    suspend fun exportBackupJson(passphrase: String?): String {
        val payload = AmkhBackupPayload(
            agents = dao.getAllAgentsOnce(),
            messages = dao.getAllMessagesOnce(),
            emailDrafts = dao.getAllEmailDraftsOnce(),
            taskLogs = dao.getAllTaskLogsOnce(),
            bridgeMessages = dao.getAllBridgeMessagesOnce()
        )
        return BackupManager.serialize(payload, passphrase)
    }

    suspend fun importBackupJson(rawText: String, passphrase: String?): Result<Int> {
        return try {
            val payload = BackupManager.deserialize(rawText, passphrase)
            dao.upsertAgents(payload.agents)
            dao.upsertMessages(payload.messages)
            dao.upsertEmailDrafts(payload.emailDrafts)
            dao.insertTaskLogs(payload.taskLogs)
            dao.insertBridgeMessages(payload.bridgeMessages)
            Result.success(
                payload.agents.size + payload.messages.size + payload.emailDrafts.size + payload.bridgeMessages.size
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isEncryptedBackup(rawText: String): Boolean = BackupManager.isEncryptedBackup(rawText)

    suspend fun createDraftFromReply(agentId: String, bodyText: String, subjectHint: String = "Draft from AmKH"): EmailDraftEntity {
        val draft = EmailDraftEntity(
            agentId = agentId,
            recipient = "",
            subject = subjectHint,
            body = bodyText,
            status = EmailStatus.PENDING_APPROVAL.name,
            safetyNote = "Review recipient, links, and attachments before sending."
        )
        dao.upsertEmailDraft(draft)
        return draft
    }

    suspend fun appendRemoteInboundAndReply(
        agent: AgentEntity,
        sender: MessageSender,
        authorName: String,
        inboundText: String,
        replyText: String,
        source: TaskSource
    ) {
        val now = System.currentTimeMillis()
        dao.upsertMessage(
            ChatMessageEntity(
                agentId = agent.id,
                sender = sender.name,
                authorName = authorName,
                content = inboundText,
                brainUsed = agent.brainProvider,
                timestamp = now
            )
        )
        dao.upsertMessage(
            ChatMessageEntity(
                agentId = agent.id,
                sender = MessageSender.AGENT.name,
                authorName = agent.name,
                content = replyText,
                brainUsed = agent.brainProvider,
                timestamp = now + 5L
            )
        )
        logTask(agent.id, inboundText, source, agent.brainProvider)
    }
}
