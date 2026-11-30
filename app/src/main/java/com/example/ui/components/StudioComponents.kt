package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AgentProfile
import com.example.model.ProviderType
import com.example.model.WorkflowTask
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioViolet

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

fun statusColorFor(status: String): Color = when (status.uppercase()) {
    "RUNNING", "READY" -> StudioCyan
    "COMPLETED", "DONE" -> StudioEmerald
    "WAITING_GATE", "AWAITING_APPROVAL", "REVISION_REQUESTED" -> StudioAmber
    "FAILED", "ERROR", "CANCELLED" -> StudioCrimson
    "PAUSED" -> StudioViolet
    else -> StudioTextMuted
}

@Composable
fun KpiMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, StudioOutline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        niche: String,
        topicPrompt: String,
        targetAudience: String,
        spendingLimitUsd: Double,
        autonomousEnabled: Boolean,
        youtubeChannelName: String,
        startImmediately: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var niche by remember { mutableStateOf("") }
    var topicPrompt by remember { mutableStateOf("") }
    var targetAudience by remember { mutableStateOf("") }
    var spendingLimitText by remember { mutableStateOf("5.00") }
    var channelName by remember { mutableStateOf("") }
    var autonomousEnabled by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("New Production Workflow", style = MaterialTheme.typography.headlineMedium)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Video Project Title") },
                    placeholder = { Text("e.g. How Photonic Chips Beat Silicon") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_title_input")
                )
                OutlinedTextField(
                    value = niche,
                    onValueChange = { niche = it },
                    label = { Text("Channel Niche") },
                    placeholder = { Text("e.g. Deep Tech & Engineering") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_niche_input")
                )
                OutlinedTextField(
                    value = topicPrompt,
                    onValueChange = { topicPrompt = it },
                    label = { Text("Production Brief / Angle") },
                    placeholder = { Text("Describe the core question, constraints, and desired takeaway...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_brief_input")
                )
                OutlinedTextField(
                    value = targetAudience,
                    onValueChange = { targetAudience = it },
                    label = { Text("Target Audience") },
                    placeholder = { Text("e.g. Software engineers & hardware enthusiasts") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = spendingLimitText,
                        onValueChange = { spendingLimitText = it },
                        label = { Text("Budget Cap ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = channelName,
                        onValueChange = { channelName = it },
                        label = { Text("YouTube Channel") },
                        placeholder = { Text("Optional") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Approve Concept Gate", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Publish gate still requires explicit user sign-off.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autonomousEnabled,
                        onCheckedChange = { autonomousEnabled = it }
                    )
                }
            }
        },
        confirmButton = {
            val isValid = title.isNotBlank() && niche.isNotBlank() && topicPrompt.isNotBlank()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = isValid,
                    onClick = {
                        val cap = spendingLimitText.toDoubleOrNull()?.coerceIn(0.5, 1000.0) ?: 5.0
                        onCreate(title, niche, topicPrompt, targetAudience, cap, autonomousEnabled, channelName, false)
                    }
                ) {
                    Text("Save Plan")
                }
                Button(
                    enabled = isValid,
                    onClick = {
                        val cap = spendingLimitText.toDoubleOrNull()?.coerceIn(0.5, 1000.0) ?: 5.0
                        onCreate(title, niche, topicPrompt, targetAudience, cap, autonomousEnabled, channelName, true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCrimson),
                    modifier = Modifier.testTag("launch_workflow_button")
                ) {
                    Text("Launch DAG")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun TaskInspectorDialog(
    task: WorkflowTask,
    onDismiss: () -> Unit,
    onRestartTask: (String) -> Unit,
    onStopTask: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(task.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${task.agentId} • exec:${task.executionId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioCyan
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close inspector")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(task.status, statusColorFor(task.status))
                    StatusPill("${task.providerUsed}/${task.modelUsed}", StudioViolet)
                }
                Text(
                    "Tokens: ${task.tokensUsed} | Est Cost: $${String.format("%.4f", task.estimatedCostUsd)} | Retries: ${task.retryCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!task.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = StudioCrimson.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, StudioCrimson.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "Error: ${task.errorMessage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioCrimson,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Text("Task Input Context", style = MaterialTheme.typography.titleSmall)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, StudioOutline)
                ) {
                    Text(
                        text = task.inputPayload.ifBlank { "(No input captured yet)" },
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text("Agent Output Payload", style = MaterialTheme.typography.titleSmall)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, StudioOutline)
                ) {
                    Text(
                        text = task.outputPayload.ifBlank { "(Pending execution)" },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (task.status == "RUNNING") {
                    OutlinedButton(onClick = { onStopTask(task.id); onDismiss() }) {
                        Text("Stop Task")
                    }
                }
                Button(
                    onClick = { onRestartTask(task.id); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = Color.Black)
                ) {
                    Text("Restart Task")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun AgentEditorDialog(
    agent: AgentProfile,
    onDismiss: () -> Unit,
    onSave: (
        providerType: ProviderType,
        modelName: String,
        fallbackModelName: String,
        temperature: Double,
        maxOutputTokens: Long,
        timeoutSeconds: Long,
        retryLimit: Long,
        systemInstruction: String
    ) -> Unit
) {
    var provider by remember(agent.agentKey) { mutableStateOf(agent.providerEnum()) }
    var modelName by remember(agent.agentKey) { mutableStateOf(agent.modelName) }
    var fallbackModel by remember(agent.agentKey) { mutableStateOf(agent.fallbackModelName) }
    var temperature by remember(agent.agentKey) { mutableDoubleStateOf(agent.temperature) }
    var maxTokensText by remember(agent.agentKey) { mutableStateOf(agent.maxOutputTokens.toString()) }
    var timeoutText by remember(agent.agentKey) { mutableStateOf(agent.timeoutSeconds.toString()) }
    var retryText by remember(agent.agentKey) { mutableStateOf(agent.retryLimit.toString()) }
    var instruction by remember(agent.agentKey) { mutableStateOf(agent.systemInstruction) }

    val quickGeminiModels = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(agent.displayName, style = MaterialTheme.typography.titleLarge)
                Text(
                    agent.departmentEnum().label,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioCyan
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("AI Provider", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProviderType.entries.forEach { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = {
                                provider = p
                                if (p == ProviderType.GEMINI && !modelName.startsWith("gemini-")) {
                                    modelName = "gemini-3.8-flash"
                                    fallbackModel = "gemini-3.5-flash-lite"
                                } else if (p == ProviderType.OPENROUTER && modelName.startsWith("gemini-")) {
                                    modelName = "google/gemini-2.5-flash"
                                }
                            },
                            label = { Text(p.label) }
                        )
                    }
                }
                if (provider == ProviderType.GEMINI) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickGeminiModels.forEach { preset ->
                            FilterChip(
                                selected = modelName == preset,
                                onClick = { modelName = preset },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Primary Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fallbackModel,
                    onValueChange = { fallbackModel = it },
                    label = { Text("Fallback Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Temperature: ${String.format("%.2f", temperature)}",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = temperature.toFloat(),
                    onValueChange = { temperature = it.toDouble() },
                    valueRange = 0f..1.5f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxTokensText,
                        onValueChange = { maxTokensText = it },
                        label = { Text("Max Tokens") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = timeoutText,
                        onValueChange = { timeoutText = it },
                        label = { Text("Timeout (s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = retryText,
                        onValueChange = { retryText = it },
                        label = { Text("Retries") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = instruction,
                    onValueChange = { instruction = it },
                    label = { Text("System Instruction") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Tools: ${agent.allowedTools.joinToString(", ")}", style = MaterialTheme.typography.labelSmall)
                Text("Input Schema: ${agent.inputSchemaJson}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Output Schema: ${agent.outputSchemaJson}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        provider,
                        modelName.ifBlank { "gemini-3.8-flash" },
                        fallbackModel.ifBlank { "gemini-3.5-flash-lite" },
                        temperature,
                        maxTokensText.toLongOrNull() ?: 4096L,
                        timeoutText.toLongOrNull() ?: 60L,
                        retryText.toLongOrNull() ?: 2L,
                        instruction.ifBlank { agent.systemInstruction }
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = StudioCrimson)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Save Config")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PostPublishAnalyticsDialog(
    onDismiss: () -> Unit,
    onSubmit: (views: Long, ctr: Double, avdMinutes: Double, impressions: Long, notes: String) -> Unit
) {
    var viewsText by remember { mutableStateOf("14200") }
    var impressionsText by remember { mutableStateOf("185000") }
    var ctrText by remember { mutableStateOf("5.8") }
    var avdText by remember { mutableStateOf("4.9") }
    var notes by remember { mutableStateOf("Strong initial browse traffic; dip around 01:45 transition.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Run Growth & Learning Analysis", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Enter real YouTube Analytics metrics for the Growth Analyst & Learning Agent. Proposed lessons require your approval before entering active memory.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = viewsText,
                        onValueChange = { viewsText = it },
                        label = { Text("Views") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = impressionsText,
                        onValueChange = { impressionsText = it },
                        label = { Text("Impressions") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ctrText,
                        onValueChange = { ctrText = it },
                        label = { Text("CTR (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = avdText,
                        onValueChange = { avdText = it },
                        label = { Text("Avg Watch (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Retention Curve / Audience Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        viewsText.toLongOrNull() ?: 0L,
                        ctrText.toDoubleOrNull() ?: 0.0,
                        avdText.toDoubleOrNull() ?: 0.0,
                        impressionsText.toLongOrNull() ?: 0L,
                        notes
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.Black)
            ) {
                Text("Analyze & Propose Lessons")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
