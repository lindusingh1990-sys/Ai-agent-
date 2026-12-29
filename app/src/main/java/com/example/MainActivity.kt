package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appcheck.configureAppCheck
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutFromGoogle
import com.example.data.local.AppLanguage
import com.example.ui.components.ConsentPromiseDialog
import com.example.ui.components.GlobalSearchSheet
import com.example.ui.components.SearchShortcutItem
import com.example.ui.components.VoiceListeningOverlay
import com.example.ui.i18n.LocalAmkhStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AgentChatScreen
import com.example.ui.screens.AgentEditorSheet
import com.example.ui.screens.AgentsScreen
import com.example.ui.screens.AuthConsentScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmailApprovalDialog
import com.example.ui.screens.EmailComposerSheet
import com.example.ui.screens.EmailVaultScreen
import com.example.ui.screens.MessagingBridgeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AmkhTheme
import com.example.viewmodel.AmkhTab
import com.example.viewmodel.AmkhViewModel
import com.example.voice.AmkhVoiceController
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge display.
        enableEdgeToEdge()

        setContent {
            AmkhRootApp()
        }
    }
}

@Composable
private fun AmkhRootApp(viewModel: AmkhViewModel = viewModel()) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val strings = remember(prefs.language) { stringsFor(prefs.language) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { /* Keep AuthConsentScreen visible */ }
            )
        }
    }

    AmkhTheme(
        themeMode = prefs.themeMode,
        accentPalette = prefs.accentPalette
    ) {
        CompositionLocalProvider(LocalAmkhStrings provides strings) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                val user = currentUser
                if (user == null) {
                    AuthConsentScreen(
                        consentAccepted = prefs.hasAcceptedConsent,
                        onAcceptConsent = { viewModel.setConsentAccepted(true) },
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                    )
                } else {
                    key(user.uid) {
                        AmkhWorkspace(
                            viewModel = viewModel,
                            userName = user.displayName.orEmpty(),
                            userEmail = user.email.orEmpty(),
                            onSignOut = {
                                signOutFromGoogle(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onComplete = { currentUser = null }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

private data class NavItem(
    val tab: AmkhTab,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
private fun AmkhWorkspace(
    viewModel: AmkhViewModel,
    userName: String,
    userEmail: String,
    onSignOut: () -> Unit
) {
    val s = LocalAmkhStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val agents by viewModel.agents.collectAsStateWithLifecycle()
    val drafts by viewModel.emailDrafts.collectAsStateWithLifecycle()
    val taskLogs by viewModel.taskLogs.collectAsStateWithLifecycle()
    val bridgeLogs by viewModel.bridgeMessages.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val secrets by viewModel.secrets.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val openedChatAgentId by viewModel.openedChatAgentId.collectAsStateWithLifecycle()
    val chatStreamState by viewModel.chatStreamState.collectAsStateWithLifecycle()
    val telegramSyncState by viewModel.telegramSyncState.collectAsStateWithLifecycle()
    val isDraftingEmail by viewModel.isDraftingEmail.collectAsStateWithLifecycle()
    val isScanningEmail by viewModel.isScanningEmail.collectAsStateWithLifecycle()
    val isProcessingWhatsApp by viewModel.isProcessingWhatsApp.collectAsStateWithLifecycle()
    val lastWhatsAppReply by viewModel.lastWhatsAppReply.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val showCreateAgent by viewModel.showCreateAgentDialog.collectAsStateWithLifecycle()
    val createSubParentId by viewModel.createSubAgentParentId.collectAsStateWithLifecycle()
    val editingAgent by viewModel.editingAgent.collectAsStateWithLifecycle()
    val showSearchSheet by viewModel.showSearchSheet.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val pendingApproval by viewModel.pendingEmailApproval.collectAsStateWithLifecycle()
    val showEmailComposer by viewModel.showEmailComposer.collectAsStateWithLifecycle()
    val editingDraft by viewModel.editingDraft.collectAsStateWithLifecycle()
    val draftSeed by viewModel.draftInstructionSeed.collectAsStateWithLifecycle()

    var showConsentReview by remember { mutableStateOf(false) }
    var isVoiceListening by remember { mutableStateOf(false) }
    var voicePartialText by remember { mutableStateOf("") }
    var pendingBackupPassphrase by remember { mutableStateOf<String?>(null) }

    val voiceController = remember(context) { AmkhVoiceController(context) }
    DisposableEffect(voiceController) {
        onDispose { voiceController.release() }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearNotice()
        }
    }

    // Auto-poll Telegram when user enables auto-poll and opens Bridges
    LaunchedEffect(selectedTab, prefs.telegramAutoPollOnOpen) {
        if (selectedTab == AmkhTab.BRIDGE && prefs.telegramAutoPollOnOpen && secrets.hasTelegramConfigured) {
            viewModel.syncTelegramInstructions()
        }
    }

    // Voice runtime permission launcher
    fun beginVoiceListening() {
        voicePartialText = ""
        isVoiceListening = true
        voiceController.startListening(
            language = prefs.language,
            onPartial = { voicePartialText = it },
            onResult = { finalText ->
                isVoiceListening = false
                voicePartialText = ""
                viewModel.postNotice("Voice: \"$finalText\"")
                viewModel.handleVoiceCommand(finalText)
            },
            onError = { err ->
                isVoiceListening = false
                voicePartialText = ""
                viewModel.postNotice(err)
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) beginVoiceListening()
        else viewModel.postNotice("Microphone permission is needed for hands-free voice controls.")
    }

    fun triggerVoice() {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) beginVoiceListening()
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // Zero-permission SAF JSON Export / Import
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.exportBackupJson(pendingBackupPassphrase)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.postNotice("Backup exported successfully!")
                } catch (e: Exception) {
                    viewModel.postNotice("Export failed: ${e.localizedMessage ?: "unknown error"}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("Could not read backup file.")
                    viewModel.importBackupJson(raw, pendingBackupPassphrase).fold(
                        onSuccess = { count -> viewModel.postNotice("Imported $count record(s) into AmKH!") },
                        onFailure = { err -> viewModel.postNotice(err.localizedMessage ?: "Import failed.") }
                    )
                } catch (e: Exception) {
                    viewModel.postNotice("Import failed: ${e.localizedMessage ?: "unknown error"}")
                }
            }
        }
    }

    val navItems = remember(s) {
        listOf(
            NavItem(AmkhTab.DASHBOARD, s.navDashboard, Icons.Rounded.Dashboard, "nav_dashboard"),
            NavItem(AmkhTab.AGENTS, s.navAgents, Icons.Rounded.AutoAwesome, "nav_agents"),
            NavItem(AmkhTab.EMAILS, s.navEmails, Icons.Rounded.MailOutline, "nav_emails"),
            NavItem(AmkhTab.BRIDGE, s.navBridge, Icons.Rounded.Hub, "nav_bridge"),
            NavItem(AmkhTab.SETTINGS, s.navSettings, Icons.Rounded.Settings, "nav_settings")
        )
    }

    val openedAgent = remember(openedChatAgentId, agents) {
        openedChatAgentId?.let { id -> agents.firstOrNull { it.id == id } }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && openedAgent == null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { item ->
                            NavigationBarItem(
                                selected = selectedTab == item.tab,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && openedAgent == null) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        navItems.forEach { item ->
                            NavigationRailItem(
                                selected = selectedTab == item.tab,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (openedAgent != null) {
                        val subAgents = remember(agents, openedAgent.id) {
                            agents.filter { it.parentAgentId == openedAgent.id }
                        }
                        val messages by viewModel.observeMessagesForAgent(openedAgent.id)
                            .collectAsStateWithLifecycle(initialValue = emptyList())

                        AgentChatScreen(
                            agent = openedAgent,
                            subAgents = subAgents,
                            messages = messages,
                            streamState = chatStreamState,
                            ttsEnabled = prefs.ttsEnabled,
                            onToggleTts = { viewModel.setTtsEnabled(!prefs.ttsEnabled) },
                            onBack = { viewModel.closeAgentChat() },
                            onSendMessage = { prompt, delegate ->
                                viewModel.sendAgentMessage(
                                    agent = openedAgent,
                                    prompt = prompt,
                                    delegateSubAgent = delegate,
                                    onCompleteReply = { reply ->
                                        if (prefs.ttsEnabled) {
                                            voiceController.speak(reply, prefs.language)
                                        }
                                    }
                                )
                            },
                            onStartVoice = { triggerVoice() },
                            onTranslate = { msg, lang -> viewModel.translateMessage(msg, lang) },
                            onDraftEmail = { msg -> viewModel.createDraftFromMessage(openedAgent.id, msg.content) },
                            onShareWhatsApp = { text, label ->
                                viewModel.sendTextToWhatsApp(context, prefs.whatsappDefaultNumber, text, label)
                            },
                            onSendTelegram = { text, label -> viewModel.sendTextToTelegram(text, label) },
                            onSpeakText = { text -> voiceController.speak(text, prefs.language) },
                            onClearChat = { viewModel.clearChat(openedAgent.id) }
                        )
                    } else {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                    scaleIn(initialScale = 0.98f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                                    .togetherWith(fadeOut(spring(stiffness = Spring.StiffnessMedium)))
                            },
                            label = "amkh_tab_transition"
                        ) { tab ->
                            when (tab) {
                                AmkhTab.DASHBOARD -> DashboardScreen(
                                    agents = agents,
                                    drafts = drafts,
                                    taskLogs = taskLogs,
                                    prefs = prefs,
                                    secrets = secrets,
                                    telegramStatusText = telegramSyncState.statusText,
                                    userDisplayName = userName,
                                    onOpenSearch = { viewModel.openSearch() },
                                    onStartVoice = { triggerVoice() },
                                    onNewAgent = {
                                        viewModel.selectTab(AmkhTab.AGENTS)
                                        viewModel.openCreateAgent()
                                    },
                                    onDraftEmail = {
                                        viewModel.selectTab(AmkhTab.EMAILS)
                                        viewModel.openEmailComposer()
                                    },
                                    onOpenEmails = { viewModel.selectTab(AmkhTab.EMAILS) },
                                    onOpenAgents = { viewModel.selectTab(AmkhTab.AGENTS) },
                                    onOpenBridge = { viewModel.selectTab(AmkhTab.BRIDGE) },
                                    onSyncTelegram = { viewModel.syncTelegramInstructions() },
                                    onExportBackup = {
                                        pendingBackupPassphrase = null
                                        exportLauncher.launch("amkh_backup_${System.currentTimeMillis()}.json")
                                    },
                                    onToggleWidget = { w, enabled -> viewModel.setWidgetEnabled(w, enabled) }
                                )

                                AmkhTab.AGENTS -> AgentsScreen(
                                    agents = agents,
                                    onOpenChat = { viewModel.openAgentChat(it.id) },
                                    onCreateAgent = { parentId -> viewModel.openCreateAgent(parentAgentId = parentId) },
                                    onEditAgent = { viewModel.openCreateAgent(editAgent = it) },
                                    onDeleteAgent = { viewModel.deleteAgent(it) }
                                )

                                AmkhTab.EMAILS -> EmailVaultScreen(
                                    drafts = drafts,
                                    onComposeNew = { viewModel.openEmailComposer() },
                                    onEditDraft = { viewModel.openEmailComposer(existing = it) },
                                    onRequestApproval = { viewModel.requestEmailApproval(it) },
                                    onDeleteDraft = { viewModel.deleteEmailDraft(it) }
                                )

                                AmkhTab.BRIDGE -> MessagingBridgeScreen(
                                    agents = agents,
                                    prefs = prefs,
                                    secrets = secrets,
                                    syncState = telegramSyncState,
                                    bridgeLogs = bridgeLogs,
                                    isProcessingWhatsApp = isProcessingWhatsApp,
                                    lastWhatsAppReply = lastWhatsAppReply,
                                    onSaveTelegramConfig = { token, chatId, user, agentId, autoReply, autoPoll ->
                                        viewModel.saveTelegramConfig(token, chatId, user, agentId, autoReply, autoPoll)
                                    },
                                    onVerifyTelegram = { viewModel.verifyTelegramBot(it) },
                                    onSyncTelegram = { viewModel.syncTelegramInstructions() },
                                    onSendTestTelegram = { viewModel.sendTextToTelegram(it, "AmKH Test") },
                                    onSaveWhatsAppConfig = { num, agentId -> viewModel.saveWhatsAppConfig(num, agentId) },
                                    onProcessIncomingWhatsApp = { sender, text, agentId ->
                                        viewModel.processIncomingWhatsAppInstruction(sender, text, agentId)
                                    },
                                    onLaunchWhatsApp = { phone, text, label ->
                                        viewModel.sendTextToWhatsApp(context, phone, text, label)
                                    },
                                    onClearLogs = { viewModel.clearBridgeLogs() }
                                )

                                AmkhTab.SETTINGS -> SettingsScreen(
                                    prefs = prefs,
                                    secrets = secrets,
                                    userEmail = userEmail,
                                    userName = userName,
                                    onSetThemeMode = { viewModel.setThemeMode(it) },
                                    onSetAccent = { viewModel.setAccentPalette(it) },
                                    onSetLanguage = { viewModel.setLanguage(it) },
                                    onSaveAiKeys = { oai, claude, url, cKey, model ->
                                        viewModel.saveAiKeys(oai, claude, url, cKey, model)
                                    },
                                    onExportBackup = { pass ->
                                        pendingBackupPassphrase = pass
                                        exportLauncher.launch("amkh_backup_${System.currentTimeMillis()}.json")
                                    },
                                    onImportBackup = { pass ->
                                        pendingBackupPassphrase = pass
                                        importLauncher.launch(arrayOf("application/json", "text/plain"))
                                    },
                                    onViewConsent = { showConsentReview = true },
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // First-time Consent gate if user auto-signed-in before accepting
    if (!prefs.hasAcceptedConsent || showConsentReview) {
        ConsentPromiseDialog(
            onAccept = {
                viewModel.setConsentAccepted(true)
                showConsentReview = false
            },
            onDismiss = if (prefs.hasAcceptedConsent) ({ showConsentReview = false }) else null
        )
    }

    if (showCreateAgent) {
        AgentEditorSheet(
            editingAgent = editingAgent,
            parentAgentId = createSubParentId,
            onDismiss = { viewModel.closeCreateAgent() },
            onSave = { id, name, role, prompt, provider, modelName, accentHex, parentId, pinned ->
                viewModel.saveAgent(id, name, role, prompt, provider, modelName, accentHex, parentId, pinned)
            }
        )
    }

    if (showEmailComposer) {
        EmailComposerSheet(
            agents = agents,
            existing = editingDraft,
            seedInstruction = draftSeed,
            isDrafting = isDraftingEmail,
            isScanning = isScanningEmail,
            onDismiss = { viewModel.closeEmailComposer() },
            onGenerateOrRevise = { agentId, instruction, current, onResult ->
                viewModel.generateOrReviseDraft(agentId, instruction, current, onResult)
            },
            onScanScam = { d, onUpdated -> viewModel.runScamScan(d, onUpdated) },
            onSave = { viewModel.saveEmailDraft(it) },
            onRequestApproval = { viewModel.requestEmailApproval(it) }
        )
    }

    pendingApproval?.let { draft ->
        EmailApprovalDialog(
            draft = draft,
            onConfirmSend = { viewModel.approveAndLaunchEmail(context, draft) },
            onDismiss = { viewModel.dismissEmailApproval() }
        )
    }

    if (showSearchSheet) {
        val shortcuts = listOf(
            SearchShortcutItem(s.newAgent, "Create an agent or sub-agent", Icons.Rounded.AutoAwesome) {
                viewModel.selectTab(AmkhTab.AGENTS)
                viewModel.openCreateAgent()
            },
            SearchShortcutItem(s.draftEmail, "AI email composer with permission gate", Icons.Rounded.MailOutline) {
                viewModel.selectTab(AmkhTab.EMAILS)
                viewModel.openEmailComposer()
            },
            SearchShortcutItem(s.bridgeStatus, "Telegram Bot API & WhatsApp Hub", Icons.Rounded.Hub) {
                viewModel.selectTab(AmkhTab.BRIDGE)
            },
            SearchShortcutItem("Switch to Hindi", "Instant हिंदी interface", Icons.Rounded.Settings) {
                viewModel.setLanguage(AppLanguage.HINDI)
            },
            SearchShortcutItem("Switch to Spanish", "Interfaz en Español", Icons.Rounded.Settings) {
                viewModel.setLanguage(AppLanguage.SPANISH)
            },
            SearchShortcutItem(s.aboutDevTitle, "Amir Khan · UIET Kurukshetra", Icons.Rounded.Settings) {
                viewModel.selectTab(AmkhTab.SETTINGS)
            }
        )
        GlobalSearchSheet(
            query = searchQuery,
            onQueryChange = { viewModel.updateSearchQuery(it) },
            agents = agents,
            drafts = drafts,
            shortcuts = shortcuts,
            onSelectAgent = { viewModel.openAgentChat(it.id) },
            onSelectDraft = {
                viewModel.selectTab(AmkhTab.EMAILS)
                viewModel.openEmailComposer(existing = it)
            },
            onDismiss = { viewModel.closeSearch() }
        )
    }

    if (isVoiceListening) {
        VoiceListeningOverlay(
            partialTranscript = voicePartialText,
            onStop = {
                voiceController.stopListening()
                isVoiceListening = false
            }
        )
    }
}
