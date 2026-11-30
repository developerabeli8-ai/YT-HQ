package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AgentDepartment
import com.example.model.AgentProfile
import com.example.model.ProviderType
import com.example.ui.UiState
import com.example.ui.components.AgentEditorDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColorFor
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioViolet

@Composable
fun AgentsDirectoryScreen(
    agentsState: UiState<List<AgentProfile>>,
    onToggleAgentPause: (AgentProfile) -> Unit,
    onUpdateAgentRouting: (String, ProviderType, String, String, Double, Long, Long, Long, String) -> Unit
) {
    var selectedDept by remember { mutableStateOf<AgentDepartment?>(null) }
    var editingAgent by remember { mutableStateOf<AgentProfile?>(null) }

    val agents = (agentsState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(agents, selectedDept) {
        if (selectedDept == null) agents else agents.filter { it.departmentEnum() == selectedDept }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("19-Agent Department Roster", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Tap any specialist worker to configure system instructions, AI provider, model, fallback, temperature, token caps, and schemas.",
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
                    selected = selectedDept == null,
                    onClick = { selectedDept = null },
                    label = { Text("All (${agents.size})") }
                )
                AgentDepartment.entries.forEach { dept ->
                    FilterChip(
                        selected = selectedDept == dept,
                        onClick = { selectedDept = if (selectedDept == dept) null else dept },
                        label = { Text(dept.label) }
                    )
                }
            }
        }

        items(filtered, key = { it.agentKey }) { agent ->
            Surface(
                onClick = { editingAgent = agent },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_roster_card_${agent.agentKey}")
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(agent.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = agent.departmentEnum().label,
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioCyan
                            )
                        }
                        Switch(
                            checked = !agent.paused,
                            onCheckedChange = { onToggleAgentPause(agent) }
                        )
                    }
                    Text(
                        text = agent.roleSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill("${agent.providerType}: ${agent.modelName}", StudioViolet)
                        StatusPill("T=${String.format("%.2f", agent.temperature)}", StudioCyan)
                        StatusPill(
                            if (agent.paused) "PAUSED" else agent.lastStatus,
                            statusColorFor(if (agent.paused) "PAUSED" else agent.lastStatus)
                        )
                    }
                    Text(
                        text = "Tools: ${agent.allowedTools.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    val target = editingAgent
    if (target != null) {
        AgentEditorDialog(
            agent = target,
            onDismiss = { editingAgent = null },
            onSave = { prov, mod, fb, temp, maxTok, timeout, retries, instr ->
                onUpdateAgentRouting(target.agentKey, prov, mod, fb, temp, maxTok, timeout, retries, instr)
            }
        )
    }
}
