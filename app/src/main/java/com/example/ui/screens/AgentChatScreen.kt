package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AgentEntity
import com.example.data.local.AppLanguage
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MessageSender
import com.example.ui.components.BrainBadge
import com.example.ui.components.DuckBotAvatar
import com.example.ui.components.DuckBotMood
import com.example.ui.i18n.LocalAmkhStrings
import com.example.ui.theme.LocalAmkhColors
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.ChatStreamState

@Composable
fun AgentChatScreen(
    agent: AgentEntity,
    subAgents: List<AgentEntity>,
    messages: List<ChatMessageEntity>,
    streamState: ChatStreamState,
    ttsEnabled: Boolean,
    onToggleTts: () -> Unit,
    onBack: () -> Unit,
    onSendMessage: (prompt: String, delegateSubAgent: AgentEntity?) -> Unit,
    onStartVoice: () -> Unit,
    onTranslate: (ChatMessageEntity, AppLanguage) -> Unit,
    onDraftEmail: (ChatMessageEntity) -> Unit,
    onShareWhatsApp: (String, String) -> Unit,
    onSendTelegram: (String, String) -> Unit,
    onSpeakText: (String) -> Unit,
    onClearChat: () -> Unit
) {
    BackHandler(onBack = onBack)

    val s = LocalAmkhStrings.current
    val extra = LocalAmkhColors.current
    val accent = parseHexColor(agent.accentHex, MaterialTheme.colorScheme.primary)
    var inputText by remember { mutableStateOf("") }
    var selectedDelegate by remember { mutableStateOf<AgentEntity?>(null) }
    val listState = rememberLazyListState()

    val isActiveStreaming = streamState.isStreaming && streamState.activeAgentId == agent.id

    LaunchedEffect(messages.size, streamState.streamingText.length) {
        if (messages.isNotEmpty() || isActiveStreaming) {
            listState.animateScrollToItem((messages.size + (if (isActiveStreaming) 1 else 0) - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(0.5.dp, extra.cardBorder.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                DuckBotAvatar(
                    accentColor = selectedDelegate?.let { parseHexColor(it.accentHex, accent) } ?: accent,
                    size = 42.dp,
                    mood = if (isActiveStreaming) DuckBotMood.THINKING else DuckBotMood.IDLE
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = agent.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BrainBadge(
                            label = (selectedDelegate ?: agent).provider().name,
                            tint = accent
                        )
                        if (isActiveStreaming) {
                            Text(
                                text = "Thinking…",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                }
                IconButton(onClick = onToggleTts) {
                    Icon(
                        imageVector = if (ttsEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        contentDescription = "Toggle voice readout",
                        tint = if (ttsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onClearChat) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear chat")
                }
            }
        }

        // Sub-Agent Delegation Bar
        if (subAgents.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedDelegate == null,
                    onClick = { selectedDelegate = null },
                    label = { Text(agent.name) }
                )
                subAgents.forEach { sub ->
                    FilterChip(
                        selected = selectedDelegate?.id == sub.id,
                        onClick = { selectedDelegate = if (selectedDelegate?.id == sub.id) null else sub },
                        label = { Text("@${sub.name}") }
                    )
                }
            }
        }

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 760.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    accent = accent,
                    onTranslate = { lang -> onTranslate(msg, lang) },
                    onDraftEmail = { onDraftEmail(msg) },
                    onShareWhatsApp = { onShareWhatsApp(msg.content, msg.authorName) },
                    onSendTelegram = { onSendTelegram(msg.content, msg.authorName) },
                    onSpeak = { onSpeakText(msg.translatedContent ?: msg.content) }
                )
            }

            if (isActiveStreaming) {
                item(key = "streaming_bubble") {
                    Surface(
                        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = streamState.activeAuthor.ifBlank { agent.name },
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                            Text(
                                text = streamState.streamingText.ifBlank { "Thinking with ${(selectedDelegate ?: agent).provider().displayName}…" },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (streamState.error != null && streamState.activeAgentId == agent.id) {
                item(key = "stream_error") {
                    AnimatedVisibility(visible = true, enter = fadeIn()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = streamState.error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            border = BorderStroke(0.5.dp, extra.cardBorder.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onStartVoice, modifier = Modifier.testTag("chat_voice_button")) {
                    Icon(Icons.Rounded.Mic, contentDescription = s.voiceHint, tint = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            if (selectedDelegate != null) "Ask @${selectedDelegate!!.name}…" else s.askAnything,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input"),
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp)
                )
                IconButton(
                    onClick = {
                        val text = inputText.trim()
                        if (text.isNotEmpty()) {
                            onSendMessage(text, selectedDelegate)
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank() && !isActiveStreaming,
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (inputText.isNotBlank() && !isActiveStreaming) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = if (inputText.isNotBlank() && !isActiveStreaming) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessageEntity,
    accent: androidx.compose.ui.graphics.Color,
    onTranslate: (AppLanguage) -> Unit,
    onDraftEmail: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onSendTelegram: () -> Unit,
    onSpeak: () -> Unit
) {
    val s = LocalAmkhStrings.current
    val extra = LocalAmkhColors.current
    val sender = message.senderType()
    val isUserSide = sender == MessageSender.USER || sender == MessageSender.TELEGRAM || sender == MessageSender.WHATSAPP
    var showTranslateMenu by remember { mutableStateOf(false) }

    val bubbleColor = when (sender) {
        MessageSender.USER -> MaterialTheme.colorScheme.primaryContainer
        MessageSender.TELEGRAM -> extra.telegram.copy(alpha = 0.2f)
        MessageSender.WHATSAPP -> extra.whatsApp.copy(alpha = 0.2f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when (sender) {
        MessageSender.TELEGRAM -> extra.telegram.copy(alpha = 0.55f)
        MessageSender.WHATSAPP -> extra.whatsApp.copy(alpha = 0.55f)
        MessageSender.SUB_AGENT -> extra.accentSecondary.copy(alpha = 0.55f)
        MessageSender.USER -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        else -> extra.cardBorder.copy(alpha = 0.7f)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUserSide) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = if (isUserSide) {
                RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
            } else {
                RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
            },
            color = bubbleColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = message.authorName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (sender == MessageSender.SUB_AGENT) extra.accentSecondary else accent
                )
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!message.translatedContent.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Column(modifier = Modifier.padding(9.dp)) {
                            Text(
                                text = "Translated (${message.translatedLang?.uppercase().orEmpty()})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = message.translatedContent,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (!isUserSide) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            TextButton(onClick = { showTranslateMenu = true }) {
                                Icon(Icons.Rounded.Translate, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.translate, style = MaterialTheme.typography.labelSmall)
                            }
                            DropdownMenu(expanded = showTranslateMenu, onDismissRequest = { showTranslateMenu = false }) {
                                AppLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = { Text(lang.nativeName) },
                                        onClick = {
                                            showTranslateMenu = false
                                            onTranslate(lang)
                                        }
                                    )
                                }
                            }
                        }
                        TextButton(onClick = onDraftEmail) {
                            Icon(Icons.Rounded.MailOutline, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mail", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = onShareWhatsApp) {
                            Icon(Icons.Rounded.Share, null, tint = extra.whatsApp, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WA", style = MaterialTheme.typography.labelSmall, color = extra.whatsApp)
                        }
                        TextButton(onClick = onSendTelegram) {
                            Icon(Icons.AutoMirrored.Rounded.Send, null, tint = extra.telegram, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("TG", style = MaterialTheme.typography.labelSmall, color = extra.telegram)
                        }
                        IconButton(onClick = onSpeak) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Read aloud", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
