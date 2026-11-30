package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudioRepository
import com.example.engine.WorkflowDagEngine
import com.example.gateway.AiProviderGateway
import com.example.model.AgentMessage
import com.example.model.AgentProfile
import com.example.model.ProductionProject
import com.example.model.ProjectMemoryItem
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.WorkflowTask
import com.example.security.EncryptedCredentialVault
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class StudioViewModel(
    private val repository: StudioRepository,
    private val engine: WorkflowDagEngine,
    private val gateway: AiProviderGateway,
    private val vault: EncryptedCredentialVault,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _providerTestStatus = MutableStateFlow<Map<ProviderType, String>>(emptyMap())
    val providerTestStatus: StateFlow<Map<ProviderType, String>> = _providerTestStatus.asStateFlow()

    private val _keyPresence = MutableStateFlow(refreshKeyPresence())
    val keyPresence: StateFlow<Map<ProviderType, String>> = _keyPresence.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultCatalogSeeded(currentUserId)
            val recovered = repository.recoverInterruptedLocalTasks(currentUserId)
            if (recovered > 0) {
                _bannerMessage.value = "Recovered $recovered interrupted workflow task(s) cleanly from local checkpoints."
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val projectsState: StateFlow<UiState<List<ProductionProject>>> =
        repository.observeProjects(currentUserId)
            .map { projects ->
                if (_selectedProjectId.value == null && projects.isNotEmpty()) {
                    _selectedProjectId.value = projects.first().id
                }
                projects
            }
            .toUiStateFlow("projects")

    val agentsState: StateFlow<UiState<List<AgentProfile>>> =
        repository.observeAgents(currentUserId).toUiStateFlow("agents")

    val providersState: StateFlow<UiState<List<ProviderConfig>>> =
        repository.observeProviders(currentUserId).toUiStateFlow("providers")

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeTasksState: StateFlow<UiState<List<WorkflowTask>>> =
        _selectedProjectId.flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProjectTasks(currentUserId, pid)
        }.toUiStateFlow("workflow tasks")

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<UiState<List<AgentMessage>>> =
        _selectedProjectId.flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProjectMessages(currentUserId, pid)
        }.toUiStateFlow("agent messages")

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMemoryState: StateFlow<UiState<List<ProjectMemoryItem>>> =
        _selectedProjectId.flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProjectMemory(currentUserId, pid)
        }.toUiStateFlow("shared memory")

    fun selectProject(projectId: String) {
        _selectedProjectId.value = projectId
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun createAndLaunchProject(
        title: String,
        niche: String,
        topicPrompt: String,
        targetAudience: String,
        spendingLimitUsd: Double,
        autonomousEnabled: Boolean,
        youtubeChannelName: String,
        startImmediately: Boolean
    ) {
        viewModelScope.launch {
            val result = repository.createProjectWithDag(
                title = title,
                niche = niche,
                topicPrompt = topicPrompt,
                targetAudience = targetAudience,
                spendingLimitUsd = spendingLimitUsd,
                autonomousEnabled = autonomousEnabled,
                youtubeChannelName = youtubeChannelName
            )
            result.onSuccess { pid ->
                engine.initializeDagForProject(pid)
                _selectedProjectId.value = pid
                if (startImmediately) {
                    engine.startOrResumeWorkflow(pid)
                    _bannerMessage.value = "Workflow DAG launched for \"$title\"."
                } else {
                    _bannerMessage.value = "Project \"$title\" planned and saved."
                }
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to create project."
            }
        }
    }

    fun startOrResumeProject(projectId: String) {
        engine.startOrResumeWorkflow(projectId)
        _bannerMessage.value = "Orchestrator resumed workflow execution."
    }

    fun pauseProject(projectId: String) {
        engine.pauseWorkflow(projectId)
        _bannerMessage.value = "Workflow paused."
    }

    fun cancelProject(projectId: String) {
        engine.cancelWorkflow(projectId)
        _bannerMessage.value = "Workflow cancelled."
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            engine.pauseWorkflow(projectId)
            repository.deleteProject(projectId).onSuccess {
                if (_selectedProjectId.value == projectId) {
                    _selectedProjectId.value = null
                }
                _bannerMessage.value = "Project deleted."
            }.onFailure {
                _bannerMessage.value = it.message ?: "Delete failed."
            }
        }
    }

    fun stopTask(projectId: String, taskId: String) {
        engine.stopSingleTask(projectId, taskId)
        _bannerMessage.value = "Task stopped cleanly."
    }

    fun restartTask(projectId: String, taskId: String) {
        engine.restartTask(projectId, taskId)
        _bannerMessage.value = "Task queued for restart."
    }

    fun approveHumanGate(projectId: String, gateNodeKey: String) {
        engine.approveHumanGate(projectId, gateNodeKey)
        _bannerMessage.value = "Gate approved. Downstream agents resumed."
    }

    fun requestGateRevision(projectId: String, gateNodeKey: String, reason: String) {
        engine.rejectGateAndRequestRevision(projectId, gateNodeKey, reason.ifBlank { "Refine angle and sharpen hook." })
        _bannerMessage.value = "Revision requested; specialist agent re-queued."
    }

    fun toggleAgentPause(agent: AgentProfile) {
        viewModelScope.launch {
            val nextPaused = !agent.paused
            repository.updateAgentConfig(
                agent.agentKey,
                mapOf(
                    "paused" to nextPaused,
                    "lastStatus" to if (nextPaused) "PAUSED" else "IDLE",
                    "lastMessage" to if (nextPaused) "Paused by operator" else "Resumed by operator"
                )
            )
        }
    }

    fun updateAgentRouting(
        agentKey: String,
        providerType: ProviderType,
        modelName: String,
        fallbackModelName: String,
        temperature: Double,
        maxOutputTokens: Long,
        timeoutSeconds: Long,
        retryLimit: Long,
        systemInstruction: String
    ) {
        viewModelScope.launch {
            repository.updateAgentConfig(
                agentKey,
                mapOf(
                    "providerType" to providerType.name,
                    "modelName" to modelName.trim().take(120),
                    "fallbackModelName" to fallbackModelName.trim().take(120),
                    "temperature" to temperature.coerceIn(0.0, 2.0),
                    "maxOutputTokens" to maxOutputTokens.coerceIn(128L, 65536L),
                    "timeoutSeconds" to timeoutSeconds.coerceIn(10L, 180L),
                    "retryLimit" to retryLimit.coerceIn(0L, 5L),
                    "systemInstruction" to systemInstruction.trim().take(8000)
                )
            ).onSuccess {
                _bannerMessage.value = "Updated configuration for $agentKey."
            }.onFailure {
                _bannerMessage.value = it.message ?: "Failed to update agent."
            }
        }
    }

    fun approveMemoryLesson(projectId: String, memoryId: String, approved: Boolean) {
        viewModelScope.launch {
            repository.updateMemoryApproval(projectId, memoryId, approved).onSuccess {
                _bannerMessage.value = if (approved) {
                    "Lesson approved and active in persistent memory."
                } else {
                    "Proposal archived as unapproved."
                }
            }
        }
    }

    fun submitPostPublishAnalytics(
        projectId: String,
        views: Long,
        ctrPercent: Double,
        avgViewDurationMinutes: Double,
        impressions: Long,
        notes: String
    ) {
        engine.runPostPublishLearningCycle(
            projectId = projectId,
            views = views,
            ctrPercent = ctrPercent,
            avgViewDurationMinutes = avgViewDurationMinutes,
            impressions = impressions,
            notes = notes
        )
        _bannerMessage.value = "Growth Analyst & Learning Agent dispatched on analytics telemetry."
    }

    fun updateProjectGovernance(
        projectId: String,
        spendingLimitUsd: Double,
        autonomousEnabled: Boolean,
        publishAuthorized: Boolean,
        youtubeChannelName: String,
        scheduledPublishIso: String
    ) {
        viewModelScope.launch {
            val updates = mutableMapOf<String, Any>(
                "spendingLimitUsd" to spendingLimitUsd.coerceIn(0.5, 1000.0),
                "autonomousEnabled" to autonomousEnabled,
                "publishAuthorized" to publishAuthorized
            )
            if (youtubeChannelName.isNotBlank()) updates["youtubeChannelName"] = youtubeChannelName.trim().take(120)
            if (scheduledPublishIso.isNotBlank()) updates["scheduledPublishIso"] = scheduledPublishIso.trim().take(60)
            repository.updateProjectFields(projectId, updates).onSuccess {
                _bannerMessage.value = "Governance settings saved."
            }
        }
    }

    fun saveProviderConfig(
        providerType: ProviderType,
        endpointUrl: String,
        defaultModel: String,
        fallbackModel: String,
        timeoutSeconds: Long,
        retryLimit: Long,
        enabled: Boolean,
        newApiKeyInput: String
    ) {
        viewModelScope.launch {
            if (newApiKeyInput.isNotBlank()) {
                vault.saveApiKey(vault.slotForProvider(providerType), newApiKeyInput)
                _keyPresence.value = refreshKeyPresence()
            }
            repository.updateProviderConfig(
                providerType.name,
                mapOf(
                    "endpointUrl" to endpointUrl.trim().take(500),
                    "defaultModel" to defaultModel.trim().take(120),
                    "fallbackModel" to fallbackModel.trim().take(120),
                    "timeoutSeconds" to timeoutSeconds.coerceIn(10L, 180L),
                    "retryLimit" to retryLimit.coerceIn(0L, 5L),
                    "enabled" to enabled
                )
            ).onSuccess {
                _bannerMessage.value = "${providerType.label} gateway saved (credentials encrypted locally)."
            }.onFailure {
                _bannerMessage.value = it.message ?: "Failed to save provider."
            }
        }
    }

    fun clearProviderKey(providerType: ProviderType) {
        vault.clearKey(vault.slotForProvider(providerType))
        _keyPresence.value = refreshKeyPresence()
        _bannerMessage.value = "Cleared local encrypted key for ${providerType.label}."
    }

    fun testProviderConnection(config: ProviderConfig) {
        viewModelScope.launch {
            val pType = config.providerEnum()
            _providerTestStatus.value = _providerTestStatus.value + (pType to "Testing...")
            val result = gateway.testConnection(config)
            val msg = result.getOrElse { "Failed: ${it.message?.take(90)}" }
            _providerTestStatus.value = _providerTestStatus.value + (pType to msg)
        }
    }

    private fun refreshKeyPresence(): Map<ProviderType, String> = mapOf(
        ProviderType.GEMINI to if (vault.hasKey(vault.slotForProvider(ProviderType.GEMINI))) {
            "Custom key (${vault.getMaskedPreview(vault.slotForProvider(ProviderType.GEMINI))})"
        } else {
            "Firebase AI Logic (App Check Active)"
        },
        ProviderType.OPENROUTER to vault.getMaskedPreview(vault.slotForProvider(ProviderType.OPENROUTER)),
        ProviderType.OMNIROUTE to vault.getMaskedPreview(vault.slotForProvider(ProviderType.OMNIROUTE))
    )

    companion object {
        private const val TAG = "StudioViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
