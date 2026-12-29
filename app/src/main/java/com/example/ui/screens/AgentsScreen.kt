package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GroupWork
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AgentEntity
import com.example.data.local.BrainProvider
import com.example.ui.components.BrainBadge
import com.example.ui.components.DuckBotAvatar
import com.example.ui.components.GlassCard
import com.example.ui.i18n.LocalAmkhStrings
import com.example.ui.theme.parseHexColor

private val AgentAccentOptions = listOf("#38BDF8", "#FBBF24", "#34D399", "#FB7185", "#A78BFA", "#29A9EB")

@Composable
fun AgentsScreen(
    agents: List<AgentEntity>,
    onOpenChat: (AgentEntity) -> Unit,
    onCreateAgent: (parentAgentId: String?) -> Unit,
    onEditAgent: (AgentEntity) -> Unit,
    onDeleteAgent: (String) -> Unit
) {
    val s = LocalAmkhStrings.current
    var query by remember { mutableStateOf("") }
    val expandedParents = remember { mutableStateMapOf<String, Boolean>() }

    val parentAgents = remember(agents, query) {
        val parents = agents.filter { it.parentAgentId == null }
        if (query.isBlank()) parents
        else parents.filter { p ->
            val q = query.trim().lowercase()
            p.name.lowercase().contains(q) ||
                p.role.lowercase().contains(q) ||
                agents.any { it.parentAgentId == p.id && it.name.lowercase().contains(q) }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onCreateAgent(null) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_create_agent")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = s.createAgentTitle)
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
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "${s.navAgents} & ${s.subAgents}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("agents_search_input"),
                            placeholder = { Text("Filter agents or sub-agents…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp)
                        )
                    }
                }

                if (parentAgents.isEmpty()) {
                    item {
                        EmptyAgentsCard(onCreate = { onCreateAgent(null) })
                    }
                } else {
                    items(parentAgents, key = { it.id }) { parent ->
                        val subList = agents.filter { it.parentAgentId == parent.id }
                        val isExpanded = expandedParents[parent.id] ?: true
                        val tint = parseHexColor(parent.accentHex, MaterialTheme.colorScheme.primary)

                        GlassCard(
                            accentBorder = tint.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenChat(parent) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DuckBotAvatar(accentColor = tint, size = 56.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = parent.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = parent.role,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        BrainBadge(label = parent.provider().name, tint = tint)
                                        if (subList.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Text(
                                                    text = "${subList.size} sub",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onOpenChat(parent) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("open_chat_${parent.id}"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.ChatBubbleOutline, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Chat")
                                }
                                OutlinedButton(
                                    onClick = { onCreateAgent(parent.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Icon(Icons.Rounded.GroupWork, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Sub")
                                }
                                IconButton(onClick = { onEditAgent(parent) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit agent")
                                }
                                IconButton(onClick = { onDeleteAgent(parent.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = s.delete,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            if (subList.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { expandedParents[parent.id] = !isExpanded }
                                        .padding(top = 8.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${s.subAgents} (${subList.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(top = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        subList.forEach { sub ->
                                            val subTint = parseHexColor(sub.accentHex, tint)
                                            Surface(
                                                onClick = { onOpenChat(sub) },
                                                shape = RoundedCornerShape(16.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                border = BorderStroke(1.dp, subTint.copy(alpha = 0.35f))
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    DuckBotAvatar(accentColor = subTint, size = 38.dp)
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(sub.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                        Text(
                                                            text = "${sub.role} · ${sub.provider().name}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    IconButton(onClick = { onEditAgent(sub) }) {
                                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit sub-agent", modifier = Modifier.size(18.dp))
                                                    }
                                                    IconButton(onClick = { onDeleteAgent(sub.id) }) {
                                                        Icon(
                                                            Icons.Rounded.DeleteOutline,
                                                            contentDescription = "Delete sub-agent",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyAgentsCard(onCreate: () -> Unit) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_duck_empty_1798575749875) else null
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AsyncImage(
                model = R.drawable.img_duck_empty_1798575749875,
                contentDescription = "No agents yet",
                placeholder = previewPainter,
                error = previewPainter,
                modifier = Modifier
                    .size(140.dp)
                    .clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop
            )
            Text("No matching agents yet", style = MaterialTheme.typography.titleLarge)
            Text(
                "Create unlimited duck-bot agents and helper sub-agents.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onCreate, shape = RoundedCornerShape(14.dp)) {
                Text("Create First Agent")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentEditorSheet(
    editingAgent: AgentEntity?,
    parentAgentId: String?,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        role: String,
        systemPrompt: String,
        provider: BrainProvider,
        modelName: String,
        accentHex: String,
        parentAgentId: String?,
        pinned: Boolean
    ) -> Unit
) {
    val s = LocalAmkhStrings.current
    var name by remember(editingAgent) { mutableStateOf(editingAgent?.name.orEmpty()) }
    var role by remember(editingAgent) { mutableStateOf(editingAgent?.role.orEmpty()) }
    var prompt by remember(editingAgent) {
        mutableStateOf(
            editingAgent?.systemPrompt ?: "You are a helpful glowing duck-robot assistant inside AmKH. Be friendly, concise, and keep the user safe from scams."
        )
    }
    var provider by remember(editingAgent) { mutableStateOf(editingAgent?.provider() ?: BrainProvider.GEMINI) }
    var modelName by remember(editingAgent) { mutableStateOf(editingAgent?.modelName ?: BrainProvider.GEMINI.defaultModel) }
    var accentHex by remember(editingAgent) { mutableStateOf(editingAgent?.accentHex ?: AgentAccentOptions.first()) }
    var pinned by remember(editingAgent) { mutableStateOf(editingAgent?.pinned ?: false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DuckBotAvatar(accentColor = parseHexColor(accentHex), size = 48.dp)
                Text(
                    text = when {
                        editingAgent != null -> "Edit ${editingAgent.name}"
                        parentAgentId != null -> s.addSubAgent
                        else -> s.createAgentTitle
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Agent Name") },
                placeholder = { Text("e.g. StudyDuck, MailPro, ScamGuard") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_name_input")
            )
            OutlinedTextField(
                value = role,
                onValueChange = { role = it },
                label = { Text("Role / Specialty") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Instructions / System Prompt") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Text("AI Brain", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BrainProvider.entries.forEach { bp ->
                    FilterChip(
                        selected = provider == bp,
                        onClick = {
                            provider = bp
                            modelName = bp.defaultModel
                        },
                        label = { Text(bp.displayName) }
                    )
                }
            }

            if (provider != BrainProvider.GEMINI) {
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text("Duck-Bot Glow Color", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AgentAccentOptions.forEach { hex ->
                    val c = parseHexColor(hex)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(c)
                            .clickable { accentHex = hex }
                            .then(
                                if (accentHex == hex) Modifier.background(Color.Transparent)
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (accentHex == hex) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pin to top of crew", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = pinned, onCheckedChange = { pinned = it })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(s.cancel)
                }
                Button(
                    onClick = {
                        onSave(
                            editingAgent?.id,
                            name,
                            role,
                            prompt,
                            provider,
                            modelName,
                            accentHex,
                            editingAgent?.parentAgentId ?: parentAgentId,
                            pinned
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_agent_button")
                ) {
                    Text(s.save)
                }
            }
        }
    }
}
