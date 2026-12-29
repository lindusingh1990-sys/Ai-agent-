package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AgentEntity
import com.example.data.local.BrainProvider
import com.example.data.local.DashboardWidget
import com.example.data.local.EmailDraftEntity
import com.example.data.local.EmailStatus
import com.example.data.local.TaskLogEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.SecretCredentials
import com.example.ui.components.BrainBadge
import com.example.ui.components.DuckBotAvatar
import com.example.ui.components.DuckBotMood
import com.example.ui.components.GlassCard
import com.example.ui.components.TaskActivityBarChart
import com.example.ui.components.springBounceClickable
import com.example.ui.i18n.LocalAmkhStrings
import com.example.ui.theme.LocalAmkhColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    agents: List<AgentEntity>,
    drafts: List<EmailDraftEntity>,
    taskLogs: List<TaskLogEntity>,
    prefs: AppPreferences,
    secrets: SecretCredentials,
    telegramStatusText: String,
    userDisplayName: String,
    onOpenSearch: () -> Unit,
    onStartVoice: () -> Unit,
    onNewAgent: () -> Unit,
    onDraftEmail: () -> Unit,
    onOpenEmails: () -> Unit,
    onOpenAgents: () -> Unit,
    onOpenBridge: () -> Unit,
    onSyncTelegram: () -> Unit,
    onExportBackup: () -> Unit,
    onToggleWidget: (DashboardWidget, Boolean) -> Unit
) {
    val s = LocalAmkhStrings.current
    val extra = LocalAmkhColors.current
    var showCustomize by remember { mutableStateOf(false) }

    val mainAgentsCount = remember(agents) { agents.count { it.parentAgentId == null } }
    val subAgentsCount = remember(agents) { agents.count { it.parentAgentId != null } }
    val pendingDrafts = remember(drafts) { drafts.filter { it.emailStatus() != EmailStatus.HANDED_OFF } }

    val (dayCounts, dayLabels) = remember(taskLogs) {
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        val counts = mutableListOf<Int>()
        val labels = mutableListOf<String>()
        for (daysAgo in 6 downTo 0) {
            val dayStart = Calendar.getInstance().apply {
                timeInMillis = cal.timeInMillis
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayEnd = dayStart.timeInMillis + 86_400_000L
            counts.add(taskLogs.count { it.timestamp in dayStart.timeInMillis until dayEnd })
            labels.add(fmt.format(Date(dayStart.timeInMillis)).take(2))
        }
        counts to labels
    }

    val brainBreakdown = remember(agents, taskLogs) {
        val total = taskLogs.size.coerceAtLeast(1)
        BrainProvider.entries.map { provider ->
            val used = taskLogs.count { it.brainUsed == provider.name }
            val configuredAgents = agents.count { it.brainProvider == provider.name }
            Triple(provider, used.toFloat() / total.toFloat(), used to configuredAgents)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Brand Bar + Search + Voice
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AmKH",
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (userDisplayName.isNotBlank()) "Hi, $userDisplayName" else s.greeting,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { showCustomize = true },
                            modifier = Modifier.testTag("customize_dashboard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DashboardCustomize,
                                contentDescription = s.customizeDashboard,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onStartVoice,
                            modifier = Modifier.testTag("dashboard_voice_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = s.voiceHint,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Global Search Pill
                    Surface(
                        onClick = onOpenSearch,
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extra.cardBorder.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("dashboard_search_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = s.searchHint,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            BrainBadge(label = "Gemini Ready", tint = extra.success)
                        }
                    }
                }
            }

            // Hero Duck-Bot Status Widget
            if (DashboardWidget.HERO_BOT in prefs.enabledWidgets) {
                item {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                                            MaterialTheme.colorScheme.surface
                                        )
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                DuckBotAvatar(
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    size = 76.dp,
                                    mood = if (pendingDrafts.isNotEmpty()) DuckBotMood.ALERT else DuckBotMood.HAPPY
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = s.greeting,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = s.heroSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = extra.safetyAmber.copy(alpha = 0.16f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.Shield, null, tint = extra.safetyAmber, modifier = Modifier.size(13.dp))
                                                Text("Scam Guard On", style = MaterialTheme.typography.labelSmall, color = extra.safetyAmber)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Actions
            if (DashboardWidget.QUICK_ACTIONS in prefs.enabledWidgets) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = s.quickActions,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickActionPill(s.newAgent, Icons.Rounded.Add, MaterialTheme.colorScheme.primary, "qa_new_agent", onNewAgent)
                            QuickActionPill(s.draftEmail, Icons.Rounded.MailOutline, extra.accentSecondary, "qa_draft_email", onDraftEmail)
                            QuickActionPill(s.voiceTask, Icons.Rounded.Mic, extra.success, "qa_voice", onStartVoice)
                            QuickActionPill(s.telegramSync, Icons.Rounded.Sync, extra.telegram, "qa_tg_sync", onSyncTelegram)
                            QuickActionPill(s.exportBackup, Icons.Rounded.CloudUpload, MaterialTheme.colorScheme.primary, "qa_export", onExportBackup)
                        }
                    }
                }
            }

            // Live Stats Overview
            if (DashboardWidget.STATS_OVERVIEW in prefs.enabledWidgets) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniCard(
                            label = s.activeAgents,
                            value = "$mainAgentsCount",
                            icon = Icons.Rounded.SmartToy,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenAgents
                        )
                        StatMiniCard(
                            label = s.subAgents,
                            value = "$subAgentsCount",
                            icon = Icons.Rounded.AutoAwesome,
                            tint = extra.accentSecondary,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenAgents
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniCard(
                            label = s.tasksDone,
                            value = "${taskLogs.size}",
                            icon = Icons.Rounded.Send,
                            tint = extra.success,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenAgents
                        )
                        StatMiniCard(
                            label = s.pendingEmails,
                            value = "${pendingDrafts.size}",
                            icon = Icons.Rounded.MailOutline,
                            tint = if (pendingDrafts.isNotEmpty()) extra.safetyAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenEmails
                        )
                    }
                }
            }

            // Pending Email Approval Alert Banner
            if (DashboardWidget.PENDING_EMAILS in prefs.enabledWidgets) {
                item {
                    AnimatedVisibility(
                        visible = pendingDrafts.isNotEmpty(),
                        enter = fadeIn(spring()) + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        GlassCard(
                            accentBorder = extra.safetyAmber.copy(alpha = 0.7f),
                            onClick = onOpenEmails,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = extra.safetyAmber, modifier = Modifier.size(28.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${pendingDrafts.size} email draft(s) awaiting your approval",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "AmKH never sends without your permission. Tap to review.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7-Day Task Activity Chart
            if (DashboardWidget.TASK_CHART in prefs.enabledWidgets) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.taskActivity, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${taskLogs.size} total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        TaskActivityBarChart(
                            dayCounts = dayCounts,
                            dayLabels = dayLabels,
                            accent = MaterialTheme.colorScheme.primary,
                            secondary = extra.accentSecondary
                        )
                    }
                }
            }

            // AI Brain Split Widget
            if (DashboardWidget.BRAIN_SPLIT in prefs.enabledWidgets) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(s.brainUsage, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            brainBreakdown.forEach { (provider, ratio, counts) ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(provider.displayName, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = "${counts.second} agents · ${counts.first} runs",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { ratio.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = when (provider) {
                                            BrainProvider.GEMINI -> MaterialTheme.colorScheme.primary
                                            BrainProvider.OPENAI -> extra.success
                                            BrainProvider.CLAUDE -> extra.accentSecondary
                                            BrainProvider.CUSTOM -> MaterialTheme.colorScheme.error
                                        },
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Messaging Bridges Status Widget
            if (DashboardWidget.BRIDGE_STATUS in prefs.enabledWidgets) {
                item {
                    GlassCard(onClick = onOpenBridge, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.bridgeStatus, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Manage",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = extra.telegram.copy(alpha = 0.14f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Telegram", style = MaterialTheme.typography.labelLarge, color = extra.telegram)
                                    Text(
                                        text = if (secrets.hasTelegramConfigured) {
                                            prefs.telegramBotUsername.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "Configured"
                                        } else "Tap to connect",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = extra.whatsApp.copy(alpha = 0.14f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("WhatsApp", style = MaterialTheme.typography.labelLarge, color = extra.whatsApp)
                                    Text(
                                        text = "Intent Hub Ready",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = telegramStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showCustomize) {
        ModalBottomSheet(
            onDismissRequest = { showCustomize = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(s.customizeDashboard, style = MaterialTheme.typography.headlineSmall)
                DashboardWidget.entries.forEach { widget ->
                    val enabled = widget in prefs.enabledWidgets
                    val label = when (widget) {
                        DashboardWidget.HERO_BOT -> "Duck-Bot Companion Hero"
                        DashboardWidget.QUICK_ACTIONS -> s.quickActions
                        DashboardWidget.STATS_OVERVIEW -> "Live Agent & Task Counters"
                        DashboardWidget.PENDING_EMAILS -> "Pending Email Approval Banner"
                        DashboardWidget.TASK_CHART -> s.taskActivity
                        DashboardWidget.BRAIN_SPLIT -> s.brainUsage
                        DashboardWidget.BRIDGE_STATUS -> s.bridgeStatus
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleWidget(widget, !enabled) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = enabled, onCheckedChange = { onToggleWidget(widget, it) })
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.42f)),
        modifier = Modifier
            .height(48.dp)
            .springBounceClickable(onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
