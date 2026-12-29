package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AgentEntity
import com.example.data.local.BridgeChannel
import com.example.data.local.BridgeDirection
import com.example.data.local.BridgeMessageEntity
import com.example.data.messaging.IntentHandoffs
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.SecretCredentials
import com.example.ui.components.GlassCard
import com.example.ui.i18n.LocalAmkhStrings
import com.example.ui.theme.LocalAmkhColors
import com.example.viewmodel.TelegramSyncState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MessagingBridgeScreen(
    agents: List<AgentEntity>,
    prefs: AppPreferences,
    secrets: SecretCredentials,
    syncState: TelegramSyncState,
    bridgeLogs: List<BridgeMessageEntity>,
    isProcessingWhatsApp: Boolean,
    lastWhatsAppReply: String?,
    onSaveTelegramConfig: (
        botToken: String,
        chatId: String,
        botUsername: String,
        defaultAgentId: String,
        autoReply: Boolean,
        autoPollOnOpen: Boolean
    ) -> Unit,
    onVerifyTelegram: (String) -> Unit,
    onSyncTelegram: () -> Unit,
    onSendTestTelegram: (String) -> Unit,
    onSaveWhatsAppConfig: (defaultNumber: String, defaultAgentId: String) -> Unit,
    onProcessIncomingWhatsApp: (sender: String, instruction: String, agentId: String) -> Unit,
    onLaunchWhatsApp: (phone: String?, text: String, label: String) -> Unit,
    onClearLogs: () -> Unit
) {
    val s = LocalAmkhStrings.current
    val extra = LocalAmkhColors.current
    val context = LocalContext.current

    var activeSection by remember { mutableStateOf(BridgeChannel.TELEGRAM) }

    // Telegram form state
    var tgToken by remember(secrets.telegramBotToken) { mutableStateOf(secrets.telegramBotToken) }
    var tgChatId by remember(secrets.telegramChatId) { mutableStateOf(secrets.telegramChatId) }
    var tgAgentId by remember(prefs.telegramDefaultAgentId) { mutableStateOf(prefs.telegramDefaultAgentId) }
    var tgAutoReply by remember(prefs.telegramAutoReply) { mutableStateOf(prefs.telegramAutoReply) }
    var tgAutoPoll by remember(prefs.telegramAutoPollOnOpen) { mutableStateOf(prefs.telegramAutoPollOnOpen) }
    var showToken by remember { mutableStateOf(false) }
    var tgTestMessage by remember { mutableStateOf("Quack from AmKH! Remote bridge is live.") }

    // WhatsApp form state
    var waNumber by remember(prefs.whatsappDefaultNumber) { mutableStateOf(prefs.whatsappDefaultNumber) }
    var waAgentId by remember(prefs.whatsappDefaultAgentId) { mutableStateOf(prefs.whatsappDefaultAgentId) }
    var waSenderLabel by remember { mutableStateOf("My WhatsApp") }
    var waIncomingInstruction by remember { mutableStateOf("") }
    var waQuickOutgoing by remember { mutableStateOf("") }

    val timeFmt = remember { SimpleDateFormat("HH:mm · dd MMM", Locale.getDefault()) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.bridgeStatus, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = s.bridgeSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        BridgeSwitchTab(
                            label = "Telegram Bot",
                            tint = extra.telegram,
                            selected = activeSection == BridgeChannel.TELEGRAM,
                            modifier = Modifier.weight(1f).testTag("bridge_tab_telegram"),
                            onClick = { activeSection = BridgeChannel.TELEGRAM }
                        )
                        BridgeSwitchTab(
                            label = "WhatsApp Hub",
                            tint = extra.whatsApp,
                            selected = activeSection == BridgeChannel.WHATSAPP,
                            modifier = Modifier.weight(1f).testTag("bridge_tab_whatsapp"),
                            onClick = { activeSection = BridgeChannel.WHATSAPP }
                        )
                    }
                }
            }

            if (activeSection == BridgeChannel.TELEGRAM) {
                item {
                    GlassCard(accentBorder = extra.telegram.copy(alpha = 0.5f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(extra.telegram.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, null, tint = extra.telegram, modifier = Modifier.size(18.dp))
                                }
                                Column {
                                    Text("Telegram Bot API", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = prefs.telegramBotUsername.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "Not verified yet",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extra.telegram
                                    )
                                }
                            }
                            if (prefs.telegramBotUsername.isNotBlank()) {
                                IconButton(
                                    onClick = { IntentHandoffs.launchTelegramBot(context, prefs.telegramBotUsername) }
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open bot in Telegram", tint = extra.telegram)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Security, null, tint = extra.success, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Bot Token is encrypted locally in Android Keystore — never uploaded anywhere except Telegram's official API.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = tgToken,
                            onValueChange = { tgToken = it },
                            label = { Text("Bot Token (from @BotFather)") },
                            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showToken = !showToken }) {
                                    Icon(
                                        if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle token visibility"
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tg_token_input")
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = tgChatId,
                            onValueChange = { tgChatId = it },
                            label = { Text("Default Chat ID (auto-filled after first pull)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tg_chat_id_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Default Remote Agent", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            agents.forEach { a ->
                                FilterChip(
                                    selected = tgAgentId == a.id,
                                    onClick = { tgAgentId = a.id },
                                    label = { Text(if (a.parentAgentId != null) "@${a.name}" else a.name) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-reply back to Telegram", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = tgAutoReply, onCheckedChange = { tgAutoReply = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-check when opening Bridges", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = tgAutoPoll, onCheckedChange = { tgAutoPoll = it })
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    onSaveTelegramConfig(
                                        tgToken,
                                        tgChatId,
                                        prefs.telegramBotUsername,
                                        tgAgentId,
                                        tgAutoReply,
                                        tgAutoPoll
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("tg_save_button")
                            ) {
                                Icon(Icons.Rounded.Save, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.save)
                            }
                            Button(
                                onClick = {
                                    onSaveTelegramConfig(
                                        tgToken,
                                        tgChatId,
                                        prefs.telegramBotUsername,
                                        tgAgentId,
                                        tgAutoReply,
                                        tgAutoPoll
                                    )
                                    onVerifyTelegram(tgToken)
                                },
                                enabled = !syncState.isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = extra.telegram, contentColor = Color.White),
                                modifier = Modifier.weight(1f).testTag("tg_verify_button")
                            ) {
                                if (syncState.isBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                else Text(s.verifyBot)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onSaveTelegramConfig(
                                    tgToken,
                                    tgChatId,
                                    prefs.telegramBotUsername,
                                    tgAgentId,
                                    tgAutoReply,
                                    tgAutoPoll
                                )
                                onSyncTelegram()
                            },
                            enabled = !syncState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("tg_pull_commands_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(s.pullInstructions)
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = syncState.statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (syncState.error != null) MaterialTheme.colorScheme.error else extra.success
                        )
                        AnimatedVisibility(visible = syncState.error != null) {
                            Text(
                                text = syncState.error.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                // Test Send & Command Syntax Guide
                item {
                    GlassCard {
                        Text("Send Test Ping to Telegram", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = tgTestMessage,
                                onValueChange = { tgTestMessage = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text("Message") }
                            )
                            Button(onClick = { onSendTestTelegram(tgTestMessage) }) {
                                Text("Send")
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Remote Command Syntax", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            CommandCheatRow("/agents", "List all your AmKH agents & sub-agents")
                            CommandCheatRow("/status", "Check agent count & pending email approvals")
                            CommandCheatRow("/email <topic>", "Draft an email (never sent without permission)")
                            CommandCheatRow("@MailBuddy <task>", "Route command to a specific agent or sub-agent")
                            CommandCheatRow("Any plain text", "Runs directly on your default remote agent")
                        }
                    }
                }
            } else {
                // WhatsApp Command Hub
                item {
                    GlassCard(accentBorder = extra.whatsApp.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(extra.whatsApp.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Chat, null, tint = extra.whatsApp, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text(s.waHubTitle, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "Direct intent handoff + remote instruction runner",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extra.whatsApp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = waNumber,
                            onValueChange = { waNumber = it },
                            label = { Text("Default WhatsApp Number (optional, e.g. +919876543210)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wa_number_input")
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Default WhatsApp Agent", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            agents.forEach { a ->
                                FilterChip(
                                    selected = waAgentId == a.id,
                                    onClick = { waAgentId = a.id },
                                    label = { Text(if (a.parentAgentId != null) "@${a.name}" else a.name) }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onSaveWhatsAppConfig(waNumber, waAgentId) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Save, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save WhatsApp Preferences")
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(s.pasteIncomingWa, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = waSenderLabel,
                            onValueChange = { waSenderLabel = it },
                            label = { Text("Sender Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = waIncomingInstruction,
                            onValueChange = { waIncomingInstruction = it },
                            label = { Text("Instruction (supports @AgentName, /email, /agents)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wa_instruction_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onProcessIncomingWhatsApp(waSenderLabel, waIncomingInstruction, waAgentId)
                            },
                            enabled = !isProcessingWhatsApp && waIncomingInstruction.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = extra.whatsApp, contentColor = Color(0xFF062312)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wa_run_agent_button")
                        ) {
                            if (isProcessingWhatsApp) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF062312))
                            else {
                                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.runRemoteTask, fontWeight = FontWeight.Bold)
                            }
                        }

                        AnimatedVisibility(visible = !lastWhatsAppReply.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = extra.whatsApp.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, extra.whatsApp.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = extra.whatsApp, modifier = Modifier.size(16.dp))
                                        Text("Reply Ready", style = MaterialTheme.typography.labelLarge, color = extra.whatsApp)
                                    }
                                    Text(lastWhatsAppReply.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                                    Button(
                                        onClick = { onLaunchWhatsApp(waNumber, lastWhatsAppReply.orEmpty(), "AmKH") },
                                        colors = ButtonDefaults.buttonColors(containerColor = extra.whatsApp, contentColor = Color(0xFF062312)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Send Reply via WhatsApp")
                                    }
                                }
                            }
                        }
                    }
                }

                // Direct Outbound WhatsApp Share
                item {
                    GlassCard {
                        Text("Quick Outbound WhatsApp Message", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = waQuickOutgoing,
                            onValueChange = { waQuickOutgoing = it },
                            label = { Text("Compose message to hand off") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onLaunchWhatsApp(waNumber, waQuickOutgoing, "AmKH Manual") },
                            enabled = waQuickOutgoing.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open in WhatsApp")
                        }
                    }
                }
            }

            // Shared Remote Bridge Activity Log
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${s.activityLog} (${bridgeLogs.size})", style = MaterialTheme.typography.titleLarge)
                    if (bridgeLogs.isNotEmpty()) {
                        IconButton(onClick = onClearLogs) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear bridge log")
                        }
                    }
                }
            }

            if (bridgeLogs.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No remote messages yet. Verify your Telegram bot or run a WhatsApp instruction above!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(bridgeLogs, key = { it.id }) { log ->
                    val tint = if (log.channelType() == BridgeChannel.TELEGRAM) extra.telegram else extra.whatsApp
                    val dirLabel = if (log.directionType() == BridgeDirection.INBOUND) "IN" else "OUT"
                    GlassCard(accentBorder = tint.copy(alpha = 0.3f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = tint.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${log.channel} · $dirLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tint,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "→ ${log.targetAgentName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = timeFmt.format(Date(log.timestamp)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(log.content, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${log.externalSender} · ${log.status}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BridgeSwitchTab(
    label: String,
    tint: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) tint.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CommandCheatRow(cmd: String, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        ) {
            Text(
                text = cmd,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
