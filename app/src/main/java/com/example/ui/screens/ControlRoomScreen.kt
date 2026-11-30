package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AgentProfile
import com.example.model.ProductionProject
import com.example.model.ProjectStatus
import com.example.model.TaskStatus
import com.example.model.WorkflowTask
import com.example.ui.UiState
import com.example.ui.components.AgentEditorDialog
import com.example.ui.components.KpiMetricTile
import com.example.ui.components.NewProjectDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.TaskInspectorDialog
import com.example.ui.components.statusColorFor
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioViolet

@Composable
fun ControlRoomScreen(
    projectsState: UiState<List<ProductionProject>>,
    selectedProjectId: String?,
    tasksState: UiState<List<WorkflowTask>>,
    agentsState: UiState<List<AgentProfile>>,
    onSelectProject: (String) -> Unit,
    onCreateProject: (String, String, String, String, Double, Boolean, String, Boolean) -> Unit,
    onStartOrResumeProject: (String) -> Unit,
    onPauseProject: (String) -> Unit,
    onCancelProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onStopTask: (String, String) -> Unit,
    onRestartTask: (String, String) -> Unit,
    onApproveGate: (String, String) -> Unit,
    onRequestRevision: (String, String, String) -> Unit,
    onToggleAgentPause: (AgentProfile) -> Unit,
    onUpdateAgentRouting: (String, com.example.model.ProviderType, String, String, Double, Long, Long, Long, String) -> Unit
) {
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var inspectedTask by remember { mutableStateOf<WorkflowTask?>(null) }
    var editingAgent by remember { mutableStateOf<AgentProfile?>(null) }
    var revisionReason by remember { mutableStateOf("") }

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val activeProject = projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val agents = (agentsState as? UiState.Success)?.data.orEmpty()
    val taskByAgent = remember(tasks) {
        tasks.groupBy { it.agentId }.mapValues { (_, list) ->
            list.firstOrNull { it.status == "RUNNING" || it.status == "WAITING_GATE" || it.status == "FAILED" }
                ?: list.lastOrNull()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.height(164.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero),
                        contentDescription = "YT Agent Studio Command Room Banner",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        StudioObsidian.copy(alpha = 0.94f),
                                        StudioObsidian.copy(alpha = 0.68f),
                                        StudioObsidian.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill("AGENT CONTROL ROOM", StudioCyan)
                            Button(
                                onClick = { showNewProjectDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioCrimson),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("new_production_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("New Production")
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = activeProject?.title ?: "No Active Production",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeProject?.let { "${it.niche} • ${it.currentStage}" }
                                    ?: "Launch a 19-agent autonomous YouTube DAG workflow",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Project Selector Strip
        if (projects.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    projects.forEach { proj ->
                        FilterChip(
                            selected = proj.id == activeProject?.id,
                            onClick = { onSelectProject(proj.id) },
                            label = {
                                Text(
                                    "${proj.title.take(24)} (${proj.statusEnum().label})",
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }
        }

        // Loading / Error States
        if (projectsState is UiState.Loading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = StudioCyan)
                }
            }
        } else if (projectsState is UiState.Error) {
            item {
                Surface(
                    color = StudioCrimson.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, StudioCrimson)
                ) {
                    Text(
                        text = projectsState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioCrimson,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Active Project Telemetry & Controls
        if (activeProject != null) {
            item {
                val activeCount = tasks.count { it.statusEnum() == TaskStatus.RUNNING }
                val completedCount = tasks.count { it.statusEnum() == TaskStatus.COMPLETED }
                val gateCount = tasks.count { it.statusEnum() == TaskStatus.WAITING_GATE }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiMetricTile(
                            label = "DAG Progress",
                            value = "$completedCount/${tasks.size}",
                            accent = StudioEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricTile(
                            label = "Active Nodes",
                            value = "$activeCount",
                            accent = StudioCyan,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricTile(
                            label = "Tokens",
                            value = formatCompactTokens(activeProject.totalTokens),
                            accent = StudioViolet,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricTile(
                            label = "Cost / Cap",
                            value = "$${String.format("%.2f", activeProject.estimatedCostUsd)}/${String.format("%.0f", activeProject.spendingLimitUsd)}",
                            accent = if (gateCount > 0) StudioAmber else StudioCrimson,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Orchestrator Workflow Action Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (activeProject.statusEnum() != ProjectStatus.RUNNING &&
                            activeProject.statusEnum() != ProjectStatus.CANCELLED &&
                            activeProject.statusEnum() != ProjectStatus.COMPLETED
                        ) {
                            Button(
                                onClick = { onStartOrResumeProject(activeProject.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.Black),
                                modifier = Modifier.testTag("resume_workflow_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Run / Resume")
                            }
                        }
                        if (activeProject.statusEnum() == ProjectStatus.RUNNING) {
                            OutlinedButton(
                                onClick = { onPauseProject(activeProject.id) },
                                modifier = Modifier.testTag("pause_workflow_button")
                            ) {
                                Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Pause DAG")
                            }
                        }
                        if (activeProject.statusEnum() != ProjectStatus.CANCELLED) {
                            OutlinedButton(
                                onClick = { onCancelProject(activeProject.id) },
                                modifier = Modifier.testTag("cancel_workflow_button")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Cancel")
                            }
                        }
                        IconButton(
                            onClick = { onDeleteProject(activeProject.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = StudioCrimson)
                        }
                    }
                }
            }

            // Human Approval Gate Banner
            val gateTasks = tasks.filter { it.statusEnum() == TaskStatus.WAITING_GATE }
            items(gateTasks, key = { "gate_${it.id}" }) { gateTask ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = StudioAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, StudioAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = StudioAmber)
                            Text(
                                text = "Human Approval Gate: ${gateTask.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioAmber
                            )
                        }
                        Text(
                            text = gateTask.outputPayload.take(360).ifBlank { "Orchestrator requires operator authorization before advancing." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = revisionReason,
                            onValueChange = { revisionReason = it },
                            label = { Text("Revision note (if requesting changes)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApproveGate(activeProject.id, gateTask.nodeKey) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.Black),
                                modifier = Modifier.testTag("approve_gate_${gateTask.nodeKey}")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Approve & Continue")
                            }
                            OutlinedButton(
                                onClick = {
                                    onRequestRevision(activeProject.id, gateTask.nodeKey, revisionReason)
                                    revisionReason = ""
                                }
                            ) {
                                Text("Request Revision")
                            }
                        }
                    }
                }
            }

            // Workflow DAG Pipeline Section
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AccountTree, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(20.dp))
                    Text("Workflow Dependency Graph (${tasks.size} Nodes)", style = MaterialTheme.typography.titleLarge)
                }
            }

            if (tasks.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        tasks.forEach { task ->
                            val statusColor = statusColorFor(task.status)
                            Surface(
                                modifier = Modifier
                                    .width(215.dp)
                                    .clickable { inspectedTask = task }
                                    .testTag("dag_node_${task.nodeKey}"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(task.status, statusColor)
                                        Text(
                                            text = "${task.progress}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor
                                        )
                                    }
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Agent: ${task.agentId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (task.dependsOn.isNotEmpty()) {
                                        Text(
                                            text = "Deps: ${task.dependsOn.joinToString(", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (task.progress / 100f).coerceIn(0f, 1f) },
                                        color = statusColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${task.tokensUsed} tok",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Tap to inspect",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Empty state
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountTree,
                            contentDescription = null,
                            tint = StudioCyan,
                            modifier = Modifier.size(40.dp)
                        )
                        Text("Create Your First Production DAG", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Start a new YouTube production project to dispatch the Central Orchestrator and 18 specialist agents across discovery, script debate, packaging, and QA.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showNewProjectDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioCrimson)
                        ) {
                            Text("Create Production Project")
                        }
                    }
                }
            }
        }

        // All 19 Live Agents Control Room
        item {
            Text(
                text = "Live Agents (${agents.size}/19)",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(agents, key = { it.agentKey }) { agent ->
            val currentTask = taskByAgent[agent.agentKey]
            val effectiveStatus = when {
                agent.paused -> "PAUSED"
                currentTask != null -> currentTask.status
                else -> agent.lastStatus
            }
            val statusColor = statusColorFor(effectiveStatus)

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_control_card_${agent.agentKey}")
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
                            Text(
                                text = agent.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${agent.departmentEnum().label} • ${agent.providerType} / ${agent.modelName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(effectiveStatus, statusColor)
                    }

                    if (currentTask != null) {
                        Text(
                            text = "Task: ${currentTask.title} (${currentTask.progress}%) • Retries: ${currentTask.retryCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LinearProgressIndicator(
                            progress = { (currentTask.progress / 100f).coerceIn(0f, 1f) },
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                        )
                        if (!currentTask.errorMessage.isNullOrBlank()) {
                            Text(
                                text = "Error: ${currentTask.errorMessage}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioCrimson,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = "Last: ${agent.lastMessage}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatCompactTokens(agent.totalTokensUsed)} tok • $${String.format("%.4f", agent.totalEstimatedCostUsd)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = { onToggleAgentPause(agent) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (agent.paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = if (agent.paused) "Resume agent" else "Pause agent",
                                    tint = if (agent.paused) StudioEmerald else StudioAmber
                                )
                            }
                            if (currentTask != null && activeProject != null) {
                                if (currentTask.status == "RUNNING") {
                                    IconButton(
                                        onClick = { onStopTask(activeProject.id, currentTask.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Stop, contentDescription = "Stop task", tint = StudioCrimson)
                                    }
                                }
                                if (currentTask.status == "FAILED" || currentTask.status == "PAUSED") {
                                    IconButton(
                                        onClick = { onRestartTask(activeProject.id, currentTask.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Restart task", tint = StudioCyan)
                                    }
                                }
                                IconButton(
                                    onClick = { inspectedTask = currentTask },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = "Inspect input and output", tint = StudioCyan)
                                }
                            }
                            IconButton(
                                onClick = { editingAgent = agent },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Change model or prompt", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onCreate = { title, niche, prompt, audience, cap, auto, channel, startNow ->
                onCreateProject(title, niche, prompt, audience, cap, auto, channel, startNow)
                showNewProjectDialog = false
            }
        )
    }

    val taskToInspect = inspectedTask
    if (taskToInspect != null && activeProject != null) {
        TaskInspectorDialog(
            task = taskToInspect,
            onDismiss = { inspectedTask = null },
            onRestartTask = { tid -> onRestartTask(activeProject.id, tid) },
            onStopTask = { tid -> onStopTask(activeProject.id, tid) }
        )
    }

    val agentToEdit = editingAgent
    if (agentToEdit != null) {
        AgentEditorDialog(
            agent = agentToEdit,
            onDismiss = { editingAgent = null },
            onSave = { prov, mod, fb, temp, maxTok, timeout, retries, instr ->
                onUpdateAgentRouting(agentToEdit.agentKey, prov, mod, fb, temp, maxTok, timeout, retries, instr)
            }
        )
    }
}

private fun formatCompactTokens(tokens: Long): String = when {
    tokens >= 1_000_000 -> "${String.format("%.1f", tokens / 1_000_000.0)}M"
    tokens >= 1_000 -> "${String.format("%.1f", tokens / 1_000.0)}k"
    else -> tokens.toString()
}
