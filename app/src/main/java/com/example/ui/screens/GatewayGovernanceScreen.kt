package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.ProductionProject
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.ui.UiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioOutline

@Composable
fun GatewayGovernanceScreen(
    providersState: UiState<List<ProviderConfig>>,
    keyPresence: Map<ProviderType, String>,
    providerTestStatus: Map<ProviderType, String>,
    activeProject: ProductionProject?,
    userEmail: String?,
    onSaveProvider: (ProviderType, String, String, String, Long, Long, Boolean, String) -> Unit,
    onClearProviderKey: (ProviderType) -> Unit,
    onTestProvider: (ProviderConfig) -> Unit,
    onUpdateGovernance: (String, Double, Boolean, Boolean, String, String) -> Unit,
    onSignOut: () -> Unit
) {
    val providers = (providersState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("AI Gateway & Governance", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "API keys are encrypted on-device with Android Keystore AES-256-GCM and never written to Firestore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // User Governance Controls for active project
        if (activeProject != null) {
            item {
                ProjectGovernanceCard(
                    project = activeProject,
                    onSave = { limit, auto, pubAuth, chan, sched ->
                        onUpdateGovernance(activeProject.id, limit, auto, pubAuth, chan, sched)
                    }
                )
            }
        }

        item {
            Text("AI Provider Integrations", style = MaterialTheme.typography.titleLarge)
        }

        items(providers, key = { it.providerType }) { provider ->
            val pType = provider.providerEnum()
            ProviderGatewayCard(
                provider = provider,
                keyStatus = keyPresence[pType] ?: "Not configured",
                testResult = providerTestStatus[pType],
                onSave = { endpoint, defModel, fbModel, timeout, retries, enabled, apiKey ->
                    onSaveProvider(pType, endpoint, defModel, fbModel, timeout, retries, enabled, apiKey)
                },
                onClearKey = { onClearProviderKey(pType) },
                onTest = { onTestProvider(provider) }
            )
        }

        // Account & Security Footer
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Operator Session", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = userEmail ?: "Signed in with Google",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectGovernanceCard(
    project: ProductionProject,
    onSave: (limit: Double, auto: Boolean, pubAuth: Boolean, channel: String, schedule: String) -> Unit
) {
    var limitText by remember(project.id, project.spendingLimitUsd) { mutableStateOf(project.spendingLimitUsd.toString()) }
    var channelText by remember(project.id, project.youtubeChannelName) { mutableStateOf(project.youtubeChannelName.orEmpty()) }
    var scheduleText by remember(project.id, project.scheduledPublishIso) { mutableStateOf(project.scheduledPublishIso.orEmpty()) }
    var autoConcept by remember(project.id, project.autonomousEnabled) { mutableStateOf(project.autonomousEnabled) }
    var publishAuth by remember(project.id, project.publishAuthorized) { mutableStateOf(project.publishAuthorized) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, StudioOutline),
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
                Icon(Icons.Default.Security, contentDescription = null, tint = StudioEmerald)
                Text("Operator Control: ${project.title}", style = MaterialTheme.typography.titleMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("Spending Limit ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = channelText,
                    onValueChange = { channelText = it },
                    label = { Text("Connected Channel") },
                    placeholder = { Text("@channel") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = scheduleText,
                onValueChange = { scheduleText = it },
                label = { Text("Production / Publish Schedule (ISO)") },
                placeholder = { Text("e.g. 2026-12-05T16:00:00Z") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Autonomous Concept Gate", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = autoConcept, onCheckedChange = { autoConcept = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Authorize YouTube Publishing", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Publishing Agent remains gated until enabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioAmber
                    )
                }
                Switch(checked = publishAuth, onCheckedChange = { publishAuth = it })
            }
            Button(
                onClick = {
                    onSave(
                        limitText.toDoubleOrNull() ?: project.spendingLimitUsd,
                        autoConcept,
                        publishAuth,
                        channelText,
                        scheduleText
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().testTag("save_governance_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Save Project Governance")
            }
        }
    }
}

@Composable
private fun ProviderGatewayCard(
    provider: ProviderConfig,
    keyStatus: String,
    testResult: String?,
    onSave: (endpoint: String, defaultModel: String, fallbackModel: String, timeout: Long, retries: Long, enabled: Boolean, apiKey: String) -> Unit,
    onClearKey: () -> Unit,
    onTest: () -> Unit
) {
    val pType = provider.providerEnum()
    var endpoint by remember(provider.providerType, provider.endpointUrl) { mutableStateOf(provider.endpointUrl) }
    var defModel by remember(provider.providerType, provider.defaultModel) { mutableStateOf(provider.defaultModel) }
    var fbModel by remember(provider.providerType, provider.fallbackModel) { mutableStateOf(provider.fallbackModel) }
    var timeoutText by remember(provider.providerType, provider.timeoutSeconds) { mutableStateOf(provider.timeoutSeconds.toString()) }
    var retryText by remember(provider.providerType, provider.retryLimit) { mutableStateOf(provider.retryLimit.toString()) }
    var enabled by remember(provider.providerType, provider.enabled) { mutableStateOf(provider.enabled) }
    var apiKeyInput by remember(provider.providerType) { mutableStateOf("") }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider_card_${pType.name}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(pType.label, style = MaterialTheme.typography.titleMedium)
                    Text(keyStatus, style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            if (pType != ProviderType.GEMINI) {
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                StatusPill("Firebase AI Logic + App Check Default", StudioEmerald)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = defModel,
                    onValueChange = { defModel = it },
                    label = { Text("Default Model") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = fbModel,
                    onValueChange = { fbModel = it },
                    label = { Text("Fallback Model") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    label = { Text("Retry Limit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = {
                    Text(
                        if (pType == ProviderType.GEMINI) "Optional Custom Gemini Key (blank = App Check)"
                        else "Encrypted API Key (leave blank to keep)"
                    )
                },
                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (testResult != null) {
                Text(
                    text = testResult,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (testResult.startsWith("Failed")) StudioCrimson else StudioEmerald
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onSave(
                            endpoint,
                            defModel.ifBlank { provider.defaultModel },
                            fbModel,
                            timeoutText.toLongOrNull() ?: 60L,
                            retryText.toLongOrNull() ?: 2L,
                            enabled,
                            apiKeyInput
                        )
                        apiKeyInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCrimson),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
                OutlinedButton(
                    onClick = onTest,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Test")
                }
                if (keyStatus.startsWith("Custom") || !keyStatus.startsWith("Not")) {
                    OutlinedButton(onClick = onClearKey) {
                        Text("Clear Key")
                    }
                }
            }
        }
    }
}
