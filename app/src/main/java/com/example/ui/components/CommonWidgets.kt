package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AgentEntity
import com.example.data.local.EmailDraftEntity
import com.example.ui.i18n.LocalAmkhStrings
import com.example.ui.theme.LocalAmkhColors
import com.example.ui.theme.parseHexColor

fun Modifier.springBounceClickable(onClick: () -> Unit): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "press_scale"
    )
    this
        .scale(scale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val extra = LocalAmkhColors.current
    val shape = RoundedCornerShape(22.dp)
    val borderColor = accentBorder ?: extra.cardBorder.copy(alpha = if (extra.isDark) 0.72f else 0.9f)
    val bgColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extra.isDark) 0.94f else 1f)

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = bgColor,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = bgColor,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun BrainBadge(label: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TaskActivityBarChart(
    dayCounts: List<Int>,
    dayLabels: List<String>,
    accent: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    val maxVal = (dayCounts.maxOrNull() ?: 1).coerceAtLeast(1)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val count = dayCounts.size.coerceAtLeast(1)
            val gap = size.width * 0.04f
            val barWidth = (size.width - gap * (count + 1)) / count
            val baseline = size.height - 8f

            // Subtle baseline
            drawLine(
                color = accent.copy(alpha = 0.22f),
                start = Offset(0f, baseline),
                end = Offset(size.width, baseline),
                strokeWidth = 2f,
                cap = StrokeCap.Round
            )

            dayCounts.forEachIndexed { idx, value ->
                val ratio = value.toFloat() / maxVal.toFloat()
                val barHeight = ((size.height - 20f) * ratio).coerceAtLeast(if (value > 0) 14f else 6f)
                val x = gap + idx * (barWidth + gap)
                val y = baseline - barHeight

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (idx == count - 1) listOf(secondary, accent)
                        else listOf(accent, accent.copy(alpha = 0.45f)),
                        startY = y,
                        endY = baseline
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            dayLabels.forEach { lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ConsentPromiseDialog(
    onAccept: () -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    val s = LocalAmkhStrings.current
    val extra = LocalAmkhColors.current
    AlertDialog(
        onDismissRequest = { onDismiss?.invoke() },
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(extra.safetyAmber.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = "Safety Promise",
                    tint = extra.safetyAmber,
                    modifier = Modifier.size(30.dp)
                )
            }
        },
        title = {
            Text(
                text = s.consentTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = s.consentBody,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = "Developer: Amir Khan · UIET Kurukshetra\nContact: lindusingh1990@gmail.com",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                modifier = Modifier.testTag("consent_accept_button")
            ) {
                Text(s.consentAccept)
            }
        },
        dismissButton = if (onDismiss != null) {
            {
                TextButton(onClick = onDismiss) {
                    Text(s.cancel)
                }
            }
        } else null
    )
}

@Composable
fun VoiceListeningOverlay(
    partialTranscript: String,
    onStop: () -> Unit
) {
    val s = LocalAmkhStrings.current
    AlertDialog(
        onDismissRequest = onStop,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DuckBotAvatar(
                    accentColor = MaterialTheme.colorScheme.primary,
                    size = 44.dp,
                    mood = DuckBotMood.LISTENING
                )
                Text(s.voiceHint, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = partialTranscript.ifBlank { "Listening… Try \"open emails\", \"sync telegram\", or \"draft email to professor\"." },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Hands-free control active",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onStop, modifier = Modifier.testTag("voice_stop_button")) {
                Text("Done")
            }
        }
    )
}

data class SearchShortcutItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onSelect: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchSheet(
    query: String,
    onQueryChange: (String) -> Unit,
    agents: List<AgentEntity>,
    drafts: List<EmailDraftEntity>,
    shortcuts: List<SearchShortcutItem>,
    onSelectAgent: (AgentEntity) -> Unit,
    onSelectDraft: (EmailDraftEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAmkhStrings.current
    val q = query.trim().lowercase()
    val filteredAgents = remember(q, agents) {
        if (q.isEmpty()) agents.take(5)
        else agents.filter {
            it.name.lowercase().contains(q) || it.role.lowercase().contains(q)
        }
    }
    val filteredDrafts = remember(q, drafts) {
        if (q.isEmpty()) drafts.take(3)
        else drafts.filter {
            it.subject.lowercase().contains(q) || it.recipient.lowercase().contains(q) || it.body.lowercase().contains(q)
        }
    }
    val filteredShortcuts = remember(q, shortcuts) {
        if (q.isEmpty()) shortcuts
        else shortcuts.filter {
            it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("global_search_input"),
                placeholder = { Text(s.searchHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredAgents.isNotEmpty()) {
                    item {
                        Text(
                            text = s.navAgents,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(filteredAgents, key = { "agent_${it.id}" }) { agent ->
                        val tint = parseHexColor(agent.accentHex, MaterialTheme.colorScheme.primary)
                        Surface(
                            onClick = { onSelectAgent(agent); onDismiss() },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DuckBotAvatar(accentColor = tint, size = 34.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (agent.parentAgentId != null) "${agent.name} (Sub-Agent)" else agent.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = agent.role,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                if (filteredDrafts.isNotEmpty()) {
                    item {
                        Text(
                            text = s.navEmails,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(filteredDrafts, key = { "draft_${it.id}" }) { draft ->
                        Surface(
                            onClick = { onSelectDraft(draft); onDismiss() },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Rounded.MailOutline, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(draft.subject.ifBlank { "(No Subject)" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(draft.recipient.ifBlank { "No recipient" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                if (filteredShortcuts.isNotEmpty()) {
                    item {
                        Text(
                            text = s.quickActions,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(filteredShortcuts, key = { "shortcut_${it.title}" }) { sc ->
                        Surface(
                            onClick = { sc.onSelect(); onDismiss() },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(sc.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(sc.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
