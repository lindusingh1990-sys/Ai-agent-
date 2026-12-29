package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AgentEntity
import com.example.data.local.EmailDraftEntity
import com.example.data.local.EmailStatus
import com.example.ui.components.GlassCard
import com.example.ui.i18n.LocalAmkhStrings
import com.example.ui.theme.LocalAmkhColors
import java.util.UUID

@Composable
fun EmailVaultScreen(
    drafts: List<EmailDraftEntity>,
    onComposeNew: () -> Unit,
    onEditDraft: (EmailDraftEntity) -> Unit,
    onRequestApproval: (EmailDraftEntity) -> Unit,
    onDeleteDraft: (String) -> Unit
) {
    val s = LocalAmkhStrings.current
    val extra = LocalAmkhColors.current
    var filter by remember { mutableStateOf<EmailStatus?>(null) }

    val filtered = remember(drafts, filter) {
        if (filter == null) drafts else drafts.filter { it.emailStatus() == filter }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onComposeNew,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_new_email_draft")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = s.draftEmail)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.navEmails, style = MaterialTheme.typography.headlineMedium)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = extra.safetyAmber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, extra.safetyAmber.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Shield, null, tint = extra.safetyAmber)
                                Text(
                                    text = "Permission Gate Active: Agents can draft & edit emails, but never send without your approval.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All (${drafts.size})") })
                            FilterChip(
                                selected = filter == EmailStatus.PENDING_APPROVAL,
                                onClick = { filter = EmailStatus.PENDING_APPROVAL },
                                label = { Text("Needs Approval") }
                            )
                            FilterChip(
                                selected = filter == EmailStatus.HANDED_OFF,
                                onClick = { filter = EmailStatus.HANDED_OFF },
                                label = { Text("Sent / Gmail") }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.MailOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                                Text("No email drafts yet", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Ask an agent to draft or modify an email in seconds.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = onComposeNew, shape = RoundedCornerShape(14.dp)) {
                                    Text(s.draftEmail)
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { draft ->
                        val statusColor = when (draft.emailStatus()) {
                            EmailStatus.HANDED_OFF -> extra.success
                            EmailStatus.PENDING_APPROVAL -> extra.safetyAmber
                            EmailStatus.DRAFT -> MaterialTheme.colorScheme.primary
                        }
                        GlassCard(
                            accentBorder = statusColor.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = statusColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = when (draft.emailStatus()) {
                                            EmailStatus.HANDED_OFF -> "Handed Off"
                                            EmailStatus.PENDING_APPROVAL -> "Needs Approval"
                                            EmailStatus.DRAFT -> "Draft"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (draft.safetyChecked) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = extra.success, modifier = Modifier.size(15.dp))
                                        Text("Checked", style = MaterialTheme.typography.labelSmall, color = extra.success)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = draft.subject.ifBlank { "(No Subject)" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "To: ${draft.recipient.ifBlank { "Add recipient before sending" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = draft.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!draft.safetyNote.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Safety: ${draft.safetyNote}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extra.safetyAmber
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = { onRequestApproval(draft) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("approve_send_${draft.id}"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Send, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (draft.emailStatus() == EmailStatus.HANDED_OFF) "Open Again" else s.approveAndSend)
                                }
                                IconButton(onClick = { onEditDraft(draft) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit or revise draft")
                                }
                                IconButton(onClick = { onDeleteDraft(draft.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmailComposerSheet(
    agents: List<AgentEntity>,
    existing: EmailDraftEntity?,
    seedInstruction: String,
    isDrafting: Boolean,
    isScanning: Boolean,
    onDismiss: () -> Unit,
    onGenerateOrRevise: (agentId: String, instruction: String, current: EmailDraftEntity?, onResult: (EmailDraftEntity) -> Unit) -> Unit,
    onScanScam: (EmailDraftEntity, onUpdated: (EmailDraftEntity) -> Unit) -> Unit,
    onSave: (EmailDraftEntity) -> Unit,
    onRequestApproval: (EmailDraftEntity) -> Unit
) {
    val s = LocalAmkhStrings.current
    val extra = LocalAmkhColors.current
    var recipient by remember(existing) { mutableStateOf(existing?.recipient.orEmpty()) }
    var subject by remember(existing) { mutableStateOf(existing?.subject.orEmpty()) }
    var body by remember(existing) { mutableStateOf(existing?.body.orEmpty()) }
    var safetyNote by remember(existing) { mutableStateOf(existing?.safetyNote.orEmpty()) }
    var safetyChecked by remember(existing) { mutableStateOf(existing?.safetyChecked ?: false) }
    var instruction by remember(seedInstruction) { mutableStateOf(seedInstruction) }
    val draftId = remember(existing) { existing?.id ?: UUID.randomUUID().toString() }
    val agentId = existing?.agentId ?: agents.firstOrNull()?.id ?: "agent-mail-buddy"

    fun currentDraft() = EmailDraftEntity(
        id = draftId,
        agentId = agentId,
        recipient = recipient.trim(),
        subject = subject.trim(),
        body = body,
        status = existing?.status ?: EmailStatus.PENDING_APPROVAL.name,
        safetyNote = safetyNote.takeIf { it.isNotBlank() },
        safetyChecked = safetyChecked,
        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis()
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (existing != null) "Edit or Revise Draft" else "AI Email Composer",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = instruction,
                onValueChange = { instruction = it },
                label = { Text("Ask AI to draft or modify (e.g. 'make it polite in Hindi')") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("email_ai_instruction_input"),
                maxLines = 2
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        onGenerateOrRevise(agentId, instruction, currentDraft()) { updated ->
                            recipient = updated.recipient
                            subject = updated.subject
                            body = updated.body
                            safetyNote = updated.safetyNote.orEmpty()
                            safetyChecked = updated.safetyChecked
                        }
                    },
                    enabled = !isDrafting && instruction.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isDrafting) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AI Write / Modify")
                    }
                }
                OutlinedButton(
                    onClick = {
                        onScanScam(currentDraft()) { scanned ->
                            safetyNote = scanned.safetyNote.orEmpty()
                            safetyChecked = scanned.safetyChecked
                        }
                    },
                    enabled = !isScanning && (subject.isNotBlank() || body.isNotBlank())
                ) {
                    if (isScanning) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else {
                        Icon(Icons.Rounded.Shield, null, tint = extra.safetyAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan")
                    }
                }
            }

            OutlinedTextField(
                value = recipient,
                onValueChange = { recipient = it },
                label = { Text("Recipient Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Subject") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Email Body") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            if (safetyNote.isNotBlank()) {
                Text(
                    text = "ScamShield: $safetyNote",
                    style = MaterialTheme.typography.labelSmall,
                    color = extra.safetyAmber
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        onSave(currentDraft())
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.save)
                }
                Button(
                    onClick = {
                        val d = currentDraft()
                        onSave(d)
                        onDismiss()
                        onRequestApproval(d)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Review & Send")
                }
            }
        }
    }
}

@Composable
fun EmailApprovalDialog(
    draft: EmailDraftEntity,
    onConfirmSend: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAmkhStrings.current
    val extra = LocalAmkhColors.current
    var confirmedSafe by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = extra.safetyAmber, modifier = Modifier.size(34.dp))
        },
        title = { Text(s.approvalTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.approvalWarning, style = MaterialTheme.typography.bodyMedium, color = extra.safetyAmber)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("To: ${draft.recipient.ifBlank { "(Enter in Gmail)" }}", style = MaterialTheme.typography.labelLarge)
                        Text("Subject: ${draft.subject.ifBlank { "(No Subject)" }}", style = MaterialTheme.typography.labelLarge)
                        Text(draft.body.take(260), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = confirmedSafe,
                        onCheckedChange = { confirmedSafe = it },
                        modifier = Modifier.testTag("email_safety_checkbox")
                    )
                    Text("I checked recipient & content — safe to open Gmail.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmSend,
                enabled = confirmedSafe,
                colors = ButtonDefaults.buttonColors(containerColor = extra.success, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.testTag("confirm_approve_send_button")
            ) {
                Text(s.approveAndSend)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel)
            }
        }
    )
}
