package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccentPalette
import com.example.data.local.AgentEntity
import com.example.data.local.AmkhDatabase
import com.example.data.local.AppLanguage
import com.example.data.local.BrainProvider
import com.example.data.local.BridgeChannel
import com.example.data.local.BridgeDirection
import com.example.data.local.BridgeMessageEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DashboardWidget
import com.example.data.local.EmailDraftEntity
import com.example.data.local.EmailStatus
import com.example.data.local.MessageSender
import com.example.data.local.TaskLogEntity
import com.example.data.local.TaskSource
import com.example.data.local.ThemeMode
import com.example.data.messaging.IntentHandoffs
import com.example.data.messaging.RemoteCommand
import com.example.data.messaging.TelegramBridgeClient
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.SecretCredentials
import com.example.data.repository.AmkhRepository
import com.example.voice.VoiceAction
import com.example.voice.VoiceCommandParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "AmkhViewModel"

enum class AmkhTab {
    DASHBOARD,
    AGENTS,
    EMAILS,
    BRIDGE,
    SETTINGS
}

data class TelegramSyncState(
    val isBusy: Boolean = false,
    val statusText: String = "Not checked yet",
    val verifiedUsername: String? = null,
    val error: String? = null
)

data class ChatStreamState(
    val isStreaming: Boolean = false,
    val activeAgentId: String? = null,
    val streamingText: String = "",
    val activeAuthor: String = "",
    val error: String? = null
)

class AmkhViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AmkhDatabase.getInstance(application)
    private val prefsRepo = AppPreferencesRepository(application)
    val repository = AmkhRepository(db.dao(), prefsRepo)

    val agents: StateFlow<List<AgentEntity>> = repository.agents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val recentMessages: StateFlow<List<ChatMessageEntity>> = repository.recentMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val emailDrafts: StateFlow<List<EmailDraftEntity>> = repository.emailDrafts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val taskLogs: StateFlow<List<TaskLogEntity>> = repository.taskLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val bridgeMessages: StateFlow<List<BridgeMessageEntity>> = repository.bridgeMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val preferences: StateFlow<AppPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), AppPreferences())

    val secrets: StateFlow<SecretCredentials> = repository.secrets

    private val _selectedTab = MutableStateFlow(AmkhTab.DASHBOARD)
    val selectedTab: StateFlow<AmkhTab> = _selectedTab.asStateFlow()

    private val _openedChatAgentId = MutableStateFlow<String?>(null)
    val openedChatAgentId: StateFlow<String?> = _openedChatAgentId.asStateFlow()

    private val _chatStreamState = MutableStateFlow(ChatStreamState())
    val chatStreamState: StateFlow<ChatStreamState> = _chatStreamState.asStateFlow()

    private val _telegramSyncState = MutableStateFlow(TelegramSyncState())
    val telegramSyncState: StateFlow<TelegramSyncState> = _telegramSyncState.asStateFlow()

    private val _isDraftingEmail = MutableStateFlow(false)
    val isDraftingEmail: StateFlow<Boolean> = _isDraftingEmail.asStateFlow()

    private val _isScanningEmail = MutableStateFlow(false)
    val isScanningEmail: StateFlow<Boolean> = _isScanningEmail.asStateFlow()

    private val _isProcessingWhatsApp = MutableStateFlow(false)
    val isProcessingWhatsApp: StateFlow<Boolean> = _isProcessingWhatsApp.asStateFlow()

    private val _lastWhatsAppReply = MutableStateFlow<String?>(null)
    val lastWhatsAppReply: StateFlow<String?> = _lastWhatsAppReply.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _showCreateAgentDialog = MutableStateFlow(false)
    val showCreateAgentDialog: StateFlow<Boolean> = _showCreateAgentDialog.asStateFlow()

    private val _createSubAgentParentId = MutableStateFlow<String?>(null)
    val createSubAgentParentId: StateFlow<String?> = _createSubAgentParentId.asStateFlow()

    private val _editingAgent = MutableStateFlow<AgentEntity?>(null)
    val editingAgent: StateFlow<AgentEntity?> = _editingAgent.asStateFlow()

    private val _showSearchSheet = MutableStateFlow(false)
    val showSearchSheet: StateFlow<Boolean> = _showSearchSheet.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _pendingEmailApproval = MutableStateFlow<EmailDraftEntity?>(null)
    val pendingEmailApproval: StateFlow<EmailDraftEntity?> = _pendingEmailApproval.asStateFlow()

    private val _showEmailComposer = MutableStateFlow(false)
    val showEmailComposer: StateFlow<Boolean> = _showEmailComposer.asStateFlow()

    private val _editingDraft = MutableStateFlow<EmailDraftEntity?>(null)
    val editingDraft: StateFlow<EmailDraftEntity?> = _editingDraft.asStateFlow()

    private val _draftInstructionSeed = MutableStateFlow("")
    val draftInstructionSeed: StateFlow<String> = _draftInstructionSeed.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureStarterAgentsSeeded()
        }
    }

    fun observeMessagesForAgent(agentId: String) = repository.observeMessages(agentId)

    fun selectTab(tab: AmkhTab) {
        _openedChatAgentId.value = null
        _selectedTab.value = tab
    }

    fun openAgentChat(agentId: String) {
        _chatStreamState.value = ChatStreamState()
        _openedChatAgentId.value = agentId
    }

    fun closeAgentChat() {
        _openedChatAgentId.value = null
        _chatStreamState.value = ChatStreamState()
    }

    fun postNotice(message: String) {
        _snackbarMessage.value = message
    }

    fun clearNotice() {
        _snackbarMessage.value = null
    }

    fun openSearch(initialQuery: String = "") {
        _searchQuery.value = initialQuery
        _showSearchSheet.value = true
    }

    fun closeSearch() {
        _showSearchSheet.value = false
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openCreateAgent(parentAgentId: String? = null, editAgent: AgentEntity? = null) {
        _createSubAgentParentId.value = parentAgentId
        _editingAgent.value = editAgent
        _showCreateAgentDialog.value = true
    }

    fun closeCreateAgent() {
        _showCreateAgentDialog.value = false
        _createSubAgentParentId.value = null
        _editingAgent.value = null
    }

    fun openEmailComposer(existing: EmailDraftEntity? = null, seedInstruction: String = "") {
        _editingDraft.value = existing
        _draftInstructionSeed.value = seedInstruction
        _showEmailComposer.value = true
    }

    fun closeEmailComposer() {
        _showEmailComposer.value = false
        _editingDraft.value = null
        _draftInstructionSeed.value = ""
    }

    fun requestEmailApproval(draft: EmailDraftEntity) {
        _pendingEmailApproval.value = draft
    }

    fun dismissEmailApproval() {
        _pendingEmailApproval.value = null
    }

    fun setConsentAccepted(accepted: Boolean) {
        viewModelScope.launch { prefsRepo.setConsentAccepted(accepted) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { prefsRepo.setAccentPalette(palette) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(language) }
    }

    fun setWidgetEnabled(widget: DashboardWidget, enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setWidgetEnabled(widget, enabled) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setTtsEnabled(enabled) }
    }

    fun saveAgent(
        id: String?,
        name: String,
        role: String,
        systemPrompt: String,
        provider: BrainProvider,
        modelName: String,
        accentHex: String,
        parentAgentId: String?,
        pinned: Boolean
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            postNotice("Agent name cannot be empty.")
            return
        }
        viewModelScope.launch {
            val entity = AgentEntity(
                id = id ?: UUID.randomUUID().toString(),
                name = cleanName,
                role = role.trim().ifBlank { "Custom AI Assistant" },
                systemPrompt = systemPrompt.trim().ifBlank {
                    "You are $cleanName, a helpful AI agent inside AmKH."
                },
                brainProvider = provider.name,
                modelName = modelName.trim().ifBlank { provider.defaultModel },
                accentHex = accentHex,
                parentAgentId = parentAgentId,
                pinned = pinned
            )
            repository.saveAgent(entity)
            closeCreateAgent()
            postNotice(if (parentAgentId != null) "Sub-agent \"$cleanName\" saved!" else "Agent \"$cleanName\" saved!")
        }
    }

    fun deleteAgent(agentId: String) {
        viewModelScope.launch {
            if (_openedChatAgentId.value == agentId) closeAgentChat()
            repository.deleteAgent(agentId)
            postNotice("Agent removed.")
        }
    }

    fun sendAgentMessage(
        agent: AgentEntity,
        prompt: String,
        source: TaskSource = TaskSource.APP,
        delegateSubAgent: AgentEntity? = null,
        onCompleteReply: ((String) -> Unit)? = null
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) return
        if (_chatStreamState.value.isStreaming) {
            postNotice("Please wait for the current reply to finish.")
            return
        }

        val runner = delegateSubAgent ?: agent
        val senderType = if (delegateSubAgent != null) MessageSender.SUB_AGENT else MessageSender.AGENT

        viewModelScope.launch {
            val historySnapshot = repository.observeMessages(agent.id).first()
            repository.saveMessage(
                ChatMessageEntity(
                    agentId = agent.id,
                    sender = if (source == TaskSource.TELEGRAM) MessageSender.TELEGRAM.name
                    else if (source == TaskSource.WHATSAPP) MessageSender.WHATSAPP.name
                    else MessageSender.USER.name,
                    authorName = if (delegateSubAgent != null) "You → @${delegateSubAgent.name}" else "You",
                    content = cleanPrompt,
                    brainUsed = runner.brainProvider
                )
            )
            _chatStreamState.value = ChatStreamState(
                isStreaming = true,
                activeAgentId = agent.id,
                streamingText = "",
                activeAuthor = runner.name,
                error = null
            )

            try {
                val result = repository.streamReply(
                    agent = runner,
                    history = historySnapshot,
                    prompt = cleanPrompt,
                    onChunk = { accumulated ->
                        _chatStreamState.value = _chatStreamState.value.copy(streamingText = accumulated)
                    }
                )
                result.fold(
                    onSuccess = { finalReply ->
                        repository.saveMessage(
                            ChatMessageEntity(
                                agentId = agent.id,
                                sender = senderType.name,
                                authorName = runner.name,
                                content = finalReply,
                                brainUsed = runner.brainProvider
                            )
                        )
                        repository.logTask(agent.id, cleanPrompt, source, runner.brainProvider)
                        _chatStreamState.value = ChatStreamState()
                        onCompleteReply?.invoke(finalReply)
                    },
                    onFailure = { err ->
                        Log.e(TAG, "Agent reply failed", err)
                        _chatStreamState.value = ChatStreamState(
                            isStreaming = false,
                            activeAgentId = agent.id,
                            error = err.localizedMessage ?: "Generation failed."
                        )
                    }
                )
            } catch (e: CancellationException) {
                _chatStreamState.value = ChatStreamState()
                throw e
            }
        }
    }

    fun clearChat(agentId: String) {
        viewModelScope.launch {
            repository.clearAgentChat(agentId)
            postNotice("Chat cleared.")
        }
    }

    fun translateMessage(message: ChatMessageEntity, targetLanguage: AppLanguage) {
        viewModelScope.launch {
            postNotice("Translating to ${targetLanguage.nativeName}…")
            repository.translate(message.content, targetLanguage.nativeName).fold(
                onSuccess = { translated ->
                    repository.saveTranslation(message.id, translated, targetLanguage.code)
                    postNotice("Translated to ${targetLanguage.nativeName}.")
                },
                onFailure = { err ->
                    postNotice(err.localizedMessage ?: "Translation failed.")
                }
            )
        }
    }

    fun createDraftFromMessage(agentId: String, body: String) {
        viewModelScope.launch {
            val draft = repository.createDraftFromReply(
                agentId = agentId,
                bodyText = body,
                subjectHint = body.lineSequence().firstOrNull()?.take(48) ?: "Draft from AmKH"
            )
            postNotice("Saved to Email Vault for review.")
            openEmailComposer(existing = draft)
        }
    }

    fun saveEmailDraft(draft: EmailDraftEntity) {
        viewModelScope.launch {
            repository.saveEmailDraft(draft.copy(updatedAt = System.currentTimeMillis()))
            postNotice("Email draft saved.")
        }
    }

    fun deleteEmailDraft(id: String) {
        viewModelScope.launch {
            repository.deleteEmailDraft(id)
            postNotice("Draft deleted.")
        }
    }

    fun generateOrReviseDraft(
        agentId: String,
        instruction: String,
        existing: EmailDraftEntity?,
        onGenerated: (EmailDraftEntity) -> Unit
    ) {
        if (instruction.isBlank()) {
            postNotice("Tell the agent what email to write or change.")
            return
        }
        viewModelScope.launch {
            _isDraftingEmail.value = true
            repository.draftOrReviseEmail(instruction, existing).fold(
                onSuccess = { generated ->
                    val draft = EmailDraftEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        agentId = existing?.agentId ?: agentId,
                        recipient = generated.recipient.ifBlank { existing?.recipient.orEmpty() },
                        subject = generated.subject.ifBlank { existing?.subject.orEmpty() },
                        body = generated.body,
                        status = EmailStatus.PENDING_APPROVAL.name,
                        safetyNote = generated.safetyNote,
                        safetyChecked = false,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                    repository.saveEmailDraft(draft)
                    repository.logTask(draft.agentId, "Draft email: ${draft.subject}", TaskSource.APP, BrainProvider.GEMINI.name)
                    onGenerated(draft)
                    postNotice("Email draft ready for your review!")
                },
                onFailure = { err ->
                    postNotice(err.localizedMessage ?: "Failed to draft email.")
                }
            )
            _isDraftingEmail.value = false
        }
    }

    fun runScamScan(draft: EmailDraftEntity, onUpdated: (EmailDraftEntity) -> Unit) {
        viewModelScope.launch {
            _isScanningEmail.value = true
            repository.scanEmailForScam(draft).fold(
                onSuccess = { scan ->
                    val updated = draft.copy(
                        safetyNote = "[${scan.riskLevel}] ${scan.summary}",
                        safetyChecked = scan.safeToProceed,
                        updatedAt = System.currentTimeMillis()
                    )
                    repository.saveEmailDraft(updated)
                    onUpdated(updated)
                    postNotice("ScamShield verdict: ${scan.riskLevel}")
                },
                onFailure = { err ->
                    postNotice(err.localizedMessage ?: "Scam scan failed.")
                }
            )
            _isScanningEmail.value = false
        }
    }

    fun approveAndLaunchEmail(context: Context, draft: EmailDraftEntity) {
        val result = IntentHandoffs.launchEmailIntent(context, draft.recipient, draft.subject, draft.body)
        result.fold(
            onSuccess = { msg ->
                viewModelScope.launch {
                    repository.saveEmailDraft(
                        draft.copy(
                            status = EmailStatus.HANDED_OFF.name,
                            safetyChecked = true,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    repository.logTask(draft.agentId, "Approved email: ${draft.subject}", TaskSource.APP, BrainProvider.GEMINI.name)
                }
                dismissEmailApproval()
                postNotice(msg)
            },
            onFailure = { err ->
                postNotice(err.localizedMessage ?: "Could not launch email app.")
            }
        )
    }

    fun saveAiKeys(
        openAiKey: String,
        claudeKey: String,
        customBaseUrl: String,
        customApiKey: String,
        customModel: String
    ) {
        viewModelScope.launch {
            prefsRepo.updateAiKeys(openAiKey, claudeKey, customBaseUrl, customApiKey, customModel)
            postNotice("AI keys saved securely in device Keystore.")
        }
    }

    fun saveTelegramConfig(
        botToken: String,
        chatId: String,
        botUsername: String,
        defaultAgentId: String,
        autoReply: Boolean,
        autoPollOnOpen: Boolean
    ) {
        viewModelScope.launch {
            prefsRepo.updateTelegramSettings(
                botToken = botToken,
                chatId = chatId,
                botUsername = botUsername,
                defaultAgentId = defaultAgentId,
                autoReply = autoReply,
                autoPollOnOpen = autoPollOnOpen
            )
            postNotice("Telegram bridge configuration saved.")
        }
    }

    fun saveWhatsAppConfig(defaultNumber: String, defaultAgentId: String) {
        viewModelScope.launch {
            prefsRepo.updateWhatsAppSettings(defaultNumber, defaultAgentId)
            postNotice("WhatsApp hub settings saved.")
        }
    }

    fun verifyTelegramBot(tokenOverride: String? = null) {
        val token = (tokenOverride ?: secrets.value.telegramBotToken).trim()
        viewModelScope.launch {
            _telegramSyncState.value = TelegramSyncState(isBusy = true, statusText = "Checking @BotFather token…")
            repository.verifyTelegramBot(token).fold(
                onSuccess = { info ->
                    val currentPrefs = preferences.value
                    prefsRepo.updateTelegramSettings(
                        botToken = token,
                        chatId = secrets.value.telegramChatId,
                        botUsername = info.username,
                        defaultAgentId = currentPrefs.telegramDefaultAgentId,
                        autoReply = currentPrefs.telegramAutoReply,
                        autoPollOnOpen = currentPrefs.telegramAutoPollOnOpen
                    )
                    _telegramSyncState.value = TelegramSyncState(
                        isBusy = false,
                        statusText = "Connected to @${info.username} (${info.firstName})",
                        verifiedUsername = info.username
                    )
                    postNotice("Verified @${info.username}!")
                },
                onFailure = { err ->
                    _telegramSyncState.value = TelegramSyncState(
                        isBusy = false,
                        statusText = "Verification failed",
                        error = err.localizedMessage ?: "Invalid bot token."
                    )
                }
            )
        }
    }

    fun syncTelegramInstructions() {
        val token = secrets.value.telegramBotToken.trim()
        if (token.isBlank()) {
            _telegramSyncState.value = TelegramSyncState(
                isBusy = false,
                statusText = "Token needed",
                error = "Enter your Telegram Bot Token first in Bridges."
            )
            return
        }
        viewModelScope.launch {
            val prefs = preferences.value
            val currentAgents = agents.value.ifEmpty { repository.agents.first() }
            if (currentAgents.isEmpty()) {
                postNotice("Create an agent first to handle remote commands.")
                return@launch
            }
            _telegramSyncState.value = _telegramSyncState.value.copy(
                isBusy = true,
                statusText = "Pulling Telegram commands…",
                error = null
            )

            repository.fetchTelegramUpdates(token, prefs.telegramLastUpdateId).fold(
                onSuccess = { updates ->
                    if (updates.isEmpty()) {
                        _telegramSyncState.value = _telegramSyncState.value.copy(
                            isBusy = false,
                            statusText = "Up to date · No new remote commands."
                        )
                        return@fold
                    }

                    var maxOffset = prefs.telegramLastUpdateId
                    var handledCount = 0

                    for (incoming in updates) {
                        maxOffset = maxOf(maxOffset, incoming.updateId)
                        if (secrets.value.telegramChatId.isBlank()) {
                            prefsRepo.updateTelegramChatId(incoming.chatId)
                        }

                        val defaultAgent = currentAgents.firstOrNull { it.id == prefs.telegramDefaultAgentId }
                            ?: currentAgents.first()
                        val command = TelegramBridgeClient.parseRemoteCommand(incoming.text, currentAgents)

                        val replyPayload: Pair<AgentEntity, String> = when (command) {
                            RemoteCommand.Help -> defaultAgent to buildString {
                                appendLine("AmKH Remote Commands:")
                                appendLine("• /agents — list your agents & sub-agents")
                                appendLine("• /status — summary of local studio")
                                appendLine("• /email <topic> — draft email (held for approval)")
                                appendLine("• @AgentName <task> — target a specific agent")
                                appendLine("• Or send any plain message to ${defaultAgent.name}")
                            }
                            RemoteCommand.ListAgents -> defaultAgent to buildString {
                                appendLine("Your AmKH Crew (${currentAgents.size}):")
                                currentAgents.forEach { a ->
                                    val prefix = if (a.parentAgentId != null) "  ↳" else "•"
                                    appendLine("$prefix ${a.name} — ${a.role}")
                                }
                            }
                            RemoteCommand.Status -> defaultAgent to
                                "AmKH Status: ${currentAgents.size} agents, ${emailDrafts.value.count { it.emailStatus() != EmailStatus.HANDED_OFF }} email drafts pending review, ${taskLogs.value.size} tasks completed."
                            is RemoteCommand.DraftEmail -> {
                                val draftRes = repository.draftOrReviseEmail(command.instruction)
                                draftRes.fold(
                                    onSuccess = { g ->
                                        val draft = EmailDraftEntity(
                                            agentId = defaultAgent.id,
                                            recipient = g.recipient,
                                            subject = g.subject,
                                            body = g.body,
                                            status = EmailStatus.PENDING_APPROVAL.name,
                                            safetyNote = "Remote Telegram draft: ${g.safetyNote}"
                                        )
                                        repository.saveEmailDraft(draft)
                                        defaultAgent to "Draft saved in AmKH Email Vault for your approval:\nSubject: ${draft.subject}\n\n${draft.body.take(400)}"
                                    },
                                    onFailure = { e -> defaultAgent to "Could not draft email: ${e.localizedMessage}" }
                                )
                            }
                            is RemoteCommand.RunAgentTask -> {
                                val chosen = command.targetAgent ?: defaultAgent
                                val history = repository.observeMessages(chosen.id).first()
                                val res = repository.streamReply(chosen, history, command.prompt) {}
                                chosen to res.getOrElse { "Error from ${chosen.name}: ${it.localizedMessage}" }
                            }
                        }

                        val (routedAgent, replyText) = replyPayload
                        repository.logBridgeMessage(
                            channel = BridgeChannel.TELEGRAM,
                            direction = BridgeDirection.INBOUND,
                            externalSender = incoming.senderName,
                            externalChatId = incoming.chatId,
                            targetAgentId = routedAgent.id,
                            targetAgentName = routedAgent.name,
                            content = incoming.text,
                            status = "Processed"
                        )
                        repository.appendRemoteInboundAndReply(
                            agent = routedAgent,
                            sender = MessageSender.TELEGRAM,
                            authorName = "${incoming.senderName} (Telegram)",
                            inboundText = incoming.text,
                            replyText = replyText,
                            source = TaskSource.TELEGRAM
                        )

                        val sendStatus = if (prefs.telegramAutoReply) {
                            val sendRes = repository.sendTelegramMessage(
                                token = token,
                                chatId = incoming.chatId,
                                text = "[${routedAgent.name}] $replyText"
                            )
                            if (sendRes.isSuccess) "Replied on Telegram" else "Reply failed: ${sendRes.exceptionOrNull()?.localizedMessage}"
                        } else {
                            "Saved locally (auto-reply off)"
                        }

                        repository.logBridgeMessage(
                            channel = BridgeChannel.TELEGRAM,
                            direction = BridgeDirection.OUTBOUND,
                            externalSender = "AmKH · ${routedAgent.name}",
                            externalChatId = incoming.chatId,
                            targetAgentId = routedAgent.id,
                            targetAgentName = routedAgent.name,
                            content = replyText,
                            status = sendStatus
                        )
                        handledCount++
                    }

                    prefsRepo.updateTelegramOffset(maxOffset)
                    _telegramSyncState.value = _telegramSyncState.value.copy(
                        isBusy = false,
                        statusText = "Processed $handledCount remote command(s)!"
                    )
                    postNotice("Synced $handledCount Telegram command(s)!")
                },
                onFailure = { err ->
                    _telegramSyncState.value = _telegramSyncState.value.copy(
                        isBusy = false,
                        statusText = "Sync failed",
                        error = err.localizedMessage ?: "Telegram sync failed."
                    )
                }
            )
        }
    }

    fun sendTextToTelegram(text: String, authorName: String = "AmKH") {
        val token = secrets.value.telegramBotToken.trim()
        val chatId = secrets.value.telegramChatId.trim()
        if (token.isBlank() || chatId.isBlank()) {
            postNotice("Configure Telegram Bot Token & Chat ID in Bridges first.")
            selectTab(AmkhTab.BRIDGE)
            return
        }
        viewModelScope.launch {
            repository.sendTelegramMessage(token, chatId, "[$authorName] $text").fold(
                onSuccess = {
                    repository.logBridgeMessage(
                        channel = BridgeChannel.TELEGRAM,
                        direction = BridgeDirection.OUTBOUND,
                        externalSender = authorName,
                        externalChatId = chatId,
                        targetAgentId = null,
                        targetAgentName = authorName,
                        content = text,
                        status = "Sent"
                    )
                    postNotice("Sent to Telegram!")
                },
                onFailure = { err ->
                    postNotice(err.localizedMessage ?: "Failed to send to Telegram.")
                }
            )
        }
    }

    fun processIncomingWhatsAppInstruction(
        senderLabel: String,
        instructionText: String,
        selectedAgentId: String
    ) {
        val clean = instructionText.trim()
        if (clean.isBlank()) {
            postNotice("Paste a WhatsApp instruction first.")
            return
        }
        viewModelScope.launch {
            val currentAgents = agents.value.ifEmpty { repository.agents.first() }
            val defaultAgent = currentAgents.firstOrNull { it.id == selectedAgentId }
                ?: currentAgents.firstOrNull()
                ?: return@launch
            val cmd = TelegramBridgeClient.parseRemoteCommand(clean, currentAgents)
            val targetAgent = (cmd as? RemoteCommand.RunAgentTask)?.targetAgent ?: defaultAgent
            val prompt = when (cmd) {
                is RemoteCommand.RunAgentTask -> cmd.prompt
                is RemoteCommand.DraftEmail -> "Draft an email for this request (do not send): ${cmd.instruction}"
                RemoteCommand.ListAgents -> "List available agents: ${currentAgents.joinToString { it.name }}"
                RemoteCommand.Status -> "Give a quick status summary of AmKH."
                RemoteCommand.Help -> "Explain how to message AmKH agents via WhatsApp."
            }

            _isProcessingWhatsApp.value = true
            repository.logBridgeMessage(
                channel = BridgeChannel.WHATSAPP,
                direction = BridgeDirection.INBOUND,
                externalSender = senderLabel.ifBlank { "WhatsApp Contact" },
                externalChatId = preferences.value.whatsappDefaultNumber,
                targetAgentId = targetAgent.id,
                targetAgentName = targetAgent.name,
                content = clean,
                status = "Running"
            )

            val history = repository.observeMessages(targetAgent.id).first()
            repository.streamReply(targetAgent, history, prompt) {}.fold(
                onSuccess = { reply ->
                    repository.appendRemoteInboundAndReply(
                        agent = targetAgent,
                        sender = MessageSender.WHATSAPP,
                        authorName = "${senderLabel.ifBlank { "WhatsApp" }} (WA)",
                        inboundText = clean,
                        replyText = reply,
                        source = TaskSource.WHATSAPP
                    )
                    repository.logBridgeMessage(
                        channel = BridgeChannel.WHATSAPP,
                        direction = BridgeDirection.OUTBOUND,
                        externalSender = "AmKH · ${targetAgent.name}",
                        externalChatId = preferences.value.whatsappDefaultNumber,
                        targetAgentId = targetAgent.id,
                        targetAgentName = targetAgent.name,
                        content = reply,
                        status = "Ready for WhatsApp handoff"
                    )
                    _lastWhatsAppReply.value = "[${targetAgent.name}] $reply"
                    postNotice("Agent ${targetAgent.name} prepared your WhatsApp reply!")
                },
                onFailure = { err ->
                    postNotice(err.localizedMessage ?: "WhatsApp task failed.")
                }
            )
            _isProcessingWhatsApp.value = false
        }
    }

    fun sendTextToWhatsApp(context: Context, phoneNumber: String?, text: String, agentLabel: String = "AmKH") {
        IntentHandoffs.launchWhatsAppIntent(context, phoneNumber, text).fold(
            onSuccess = { msg ->
                viewModelScope.launch {
                    repository.logBridgeMessage(
                        channel = BridgeChannel.WHATSAPP,
                        direction = BridgeDirection.OUTBOUND,
                        externalSender = agentLabel,
                        externalChatId = phoneNumber.orEmpty(),
                        targetAgentId = null,
                        targetAgentName = agentLabel,
                        content = text,
                        status = "Handed off to WhatsApp"
                    )
                }
                postNotice(msg)
            },
            onFailure = { err ->
                postNotice(err.localizedMessage ?: "Could not open WhatsApp.")
            }
        )
    }

    fun clearBridgeLogs() {
        viewModelScope.launch {
            repository.clearBridgeLogs()
            postNotice("Bridge log cleared.")
        }
    }

    fun handleVoiceCommand(spokenText: String) {
        when (val action = VoiceCommandParser.parse(spokenText)) {
            is VoiceAction.Navigate -> when (action.destination) {
                "dashboard" -> selectTab(AmkhTab.DASHBOARD)
                "agents" -> selectTab(AmkhTab.AGENTS)
                "emails" -> selectTab(AmkhTab.EMAILS)
                "bridge" -> selectTab(AmkhTab.BRIDGE)
                "settings" -> selectTab(AmkhTab.SETTINGS)
            }
            is VoiceAction.Search -> openSearch(action.query)
            VoiceAction.OpenCreateAgent -> {
                selectTab(AmkhTab.AGENTS)
                openCreateAgent()
            }
            is VoiceAction.DraftEmail -> {
                selectTab(AmkhTab.EMAILS)
                openEmailComposer(seedInstruction = action.instruction)
            }
            VoiceAction.SyncTelegram -> {
                selectTab(AmkhTab.BRIDGE)
                syncTelegramInstructions()
            }
            is VoiceAction.SetDarkMode -> {
                setThemeMode(if (action.dark) ThemeMode.DARK else ThemeMode.LIGHT)
                postNotice(if (action.dark) "Dark mode enabled." else "Light mode enabled.")
            }
            is VoiceAction.SetLanguage -> {
                setLanguage(action.language)
                postNotice("Switched to ${action.language.nativeName}.")
            }
            is VoiceAction.RunTask -> {
                val active = _openedChatAgentId.value?.let { id -> agents.value.firstOrNull { it.id == id } }
                    ?: agents.value.firstOrNull()
                if (active != null) {
                    openAgentChat(active.id)
                    sendAgentMessage(active, action.prompt, source = TaskSource.VOICE)
                } else {
                    postNotice("Create an agent first to run voice tasks.")
                }
            }
        }
    }

    suspend fun exportBackupJson(passphrase: String?): String = repository.exportBackupJson(passphrase)

    suspend fun importBackupJson(rawText: String, passphrase: String?): Result<Int> =
        repository.importBackupJson(rawText, passphrase)

    fun isEncryptedBackup(rawText: String): Boolean = repository.isEncryptedBackup(rawText)
}
