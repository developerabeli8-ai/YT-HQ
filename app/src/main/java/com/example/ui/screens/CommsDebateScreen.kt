package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AgentMessage
import com.example.model.MessageType
import com.example.ui.UiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioViolet

@Composable
fun CommsDebateScreen(
    messagesState: UiState<List<AgentMessage>>,
    activeProjectTitle: String?
) {
    var selectedType by remember { mutableStateOf<MessageType?>(null) }
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(messages, selectedType) {
        if (selectedType == null) messages else messages.filter { it.typeEnum() == selectedType }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Agent Comms & Debate Log", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = activeProjectTitle?.let { "Project: $it • Scoped by Task & Execution ID" }
                        ?: "Select or launch a production project to observe structured agent collaboration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedType == null,
                    onClick = { selectedType = null },
                    label = { Text("All (${messages.size})") }
                )
                MessageType.entries.forEach { type ->
                    val count = messages.count { it.typeEnum() == type }
                    if (count > 0) {
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = if (selectedType == type) null else type },
                            label = { Text("${type.label} ($count)") }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier.padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Forum, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(36.dp))
                            Text("No agent messages yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Every finding, critique, revision request, and escalation appears here tied to its Project, Task, and Execution ID.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { msg ->
            val accent = when (msg.typeEnum()) {
                MessageType.REVISION_REQUEST, MessageType.REJECTION -> StudioAmber
                MessageType.CONFLICT_ESCALATION -> StudioCrimson
                MessageType.ORCHESTRATOR_DIRECTIVE -> StudioViolet
                MessageType.FINDING_SHARE, MessageType.ACTION_RECOMMENDATION -> StudioCyan
                else -> StudioEmerald
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_message_${msg.id}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(msg.typeEnum().label, accent)
                        Text(
                            text = "Round ${msg.roundNumber} • exec:${msg.executionId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = msg.fromAgentId,
                            style = MaterialTheme.typography.titleSmall,
                            color = StudioCyan
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "to",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = msg.toAgentId,
                            style = MaterialTheme.typography.titleSmall,
                            color = StudioEmerald
                        )
                    }
                    Text(
                        text = msg.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!msg.reason.isNullOrBlank()) {
                        Surface(
                            color = accent.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "Reason: ${msg.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = accent,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    Text(
                        text = "task:${msg.taskId} • project:${msg.projectId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
