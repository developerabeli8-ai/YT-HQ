package com.example.engine

import android.util.Log
import com.example.data.StudioRepository
import com.example.gateway.AiGatewayRequest
import com.example.gateway.AiProviderGateway
import com.example.model.AgentMessage
import com.example.model.AgentProfile
import com.example.model.AgentRunStatus
import com.example.model.MemoryCategory
import com.example.model.MessageType
import com.example.model.ProductionProject
import com.example.model.ProjectMemoryItem
import com.example.model.ProjectStatus
import com.example.model.TaskComplexity
import com.example.model.TaskStatus
import com.example.model.WorkflowTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class WorkflowDagEngine(
    private val repository: StudioRepository,
    private val gateway: AiProviderGateway
) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeProjectJobs = ConcurrentHashMap<String, Job>()
    private val activeTaskJobs = ConcurrentHashMap<String, Job>()

    fun isProjectRunning(projectId: String): Boolean = activeProjectJobs[projectId]?.isActive == true

    suspend fun initializeDagForProject(projectId: String): Result<Unit> {
        val execId = "exec_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val nodes = listOf(
            WorkflowTask(
                id = "trend_hunt",
                nodeKey = "trend_hunt",
                title = "Scan Breakout Niche Trends",
                agentId = "trend_hunter",
                dependsOn = emptyList(),
                status = TaskStatus.READY.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "audience_map",
                nodeKey = "audience_map",
                title = "Map Viewer Persona & Curiosity Gaps",
                agentId = "audience_researcher",
                dependsOn = emptyList(),
                status = TaskStatus.READY.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "trend_score",
                nodeKey = "trend_score",
                title = "Score Trend Velocity & Longevity",
                agentId = "trend_analyst",
                dependsOn = listOf("trend_hunt"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "creative_concepts",
                nodeKey = "creative_concepts",
                title = "Propose 3 Video Concepts",
                agentId = "creative_director",
                dependsOn = listOf("trend_score", "audience_map"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "competitor_audit",
                nodeKey = "competitor_audit",
                title = "Audit Originality & Saturation",
                agentId = "competitor_analyst",
                dependsOn = listOf("creative_concepts"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "orchestrator_idea_gate",
                nodeKey = "orchestrator_idea_gate",
                title = "Orchestrator Concept & Gate Review",
                agentId = "central_orchestrator",
                dependsOn = listOf("competitor_audit"),
                branchCondition = "GATE:IDEA_SELECTION",
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "script_draft",
                nodeKey = "script_draft",
                title = "Write Spoken-Word Script Draft",
                agentId = "scriptwriter",
                dependsOn = listOf("orchestrator_idea_gate"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "retention_audit",
                nodeKey = "retention_audit",
                title = "Audit Hook & Drop-Off Risks",
                agentId = "retention_specialist",
                dependsOn = listOf("script_draft"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "story_audit",
                nodeKey = "story_audit",
                title = "Audit Narrative Arc & Pacing",
                agentId = "story_architect",
                dependsOn = listOf("script_draft"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "script_revision",
                nodeKey = "script_revision",
                title = "Revise Script from Critiques",
                agentId = "scriptwriter",
                dependsOn = listOf("retention_audit", "story_audit"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "quality_audit",
                nodeKey = "quality_audit",
                title = "Inspect Accuracy & Policy Safety",
                agentId = "quality_inspector",
                dependsOn = listOf("script_revision"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "storyboard_gen",
                nodeKey = "storyboard_gen",
                title = "Build Scene-by-Scene Storyboard",
                agentId = "storyboard_agent",
                dependsOn = listOf("quality_audit"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "visual_direction",
                nodeKey = "visual_direction",
                title = "Define Visual System & Asset Prompts",
                agentId = "visual_director",
                dependsOn = listOf("storyboard_gen"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "voice_sheet",
                nodeKey = "voice_sheet",
                title = "Produce Voiceover & Mix Cues",
                agentId = "voice_producer",
                dependsOn = listOf("quality_audit"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "video_edl",
                nodeKey = "video_edl",
                title = "Compile Timeline EDL & SFX Sheet",
                agentId = "video_editor",
                dependsOn = listOf("visual_direction", "voice_sheet"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "thumbnail_design",
                nodeKey = "thumbnail_design",
                title = "Design 3 High-CTR Thumbnails",
                agentId = "thumbnail_designer",
                dependsOn = listOf("quality_audit"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "metadata_pack",
                nodeKey = "metadata_pack",
                title = "Generate Titles, Chapters & SEO Tags",
                agentId = "metadata_strategist",
                dependsOn = listOf("quality_audit"),
                status = TaskStatus.PENDING.name,
                executionId = execId
            ),
            WorkflowTask(
                id = "publish_prep",
                nodeKey = "publish_prep",
                title = "Prepare YouTube Release Package",
                agentId = "youtube_publisher",
                dependsOn = listOf("video_edl", "thumbnail_design", "metadata_pack"),
                branchCondition = "GATE:PUBLISH_AUTH",
                status = TaskStatus.PENDING.name,
                executionId = execId
            )
        )
        return repository.createTasksBatch(projectId, nodes)
    }

    fun startOrResumeWorkflow(projectId: String) {
        if (activeProjectJobs[projectId]?.isActive == true) return
        val job = engineScope.launch {
            runDagLoop(projectId)
        }
        activeProjectJobs[projectId] = job
    }

    fun pauseWorkflow(projectId: String) {
        activeProjectJobs[projectId]?.cancel()
        activeProjectJobs.remove(projectId)
        engineScope.launch {
            repository.updateProjectFields(
                projectId,
                mapOf("status" to ProjectStatus.PAUSED.name, "currentStage" to "Paused by User")
            )
        }
    }

    fun cancelWorkflow(projectId: String) {
        activeProjectJobs[projectId]?.cancel()
        activeProjectJobs.remove(projectId)
        engineScope.launch {
            val tasks = repository.getProjectTasks(projectId)
            for (t in tasks) {
                if (t.statusEnum() in setOf(TaskStatus.PENDING, TaskStatus.READY, TaskStatus.RUNNING, TaskStatus.WAITING_GATE)) {
                    repository.updateTask(
                        projectId, t.id, t.nodeKey, t.executionId,
                        mapOf("status" to TaskStatus.CANCELLED.name),
                        checkpointStatus = TaskStatus.CANCELLED.name
                    )
                }
            }
            repository.updateProjectFields(
                projectId,
                mapOf("status" to ProjectStatus.CANCELLED.name, "currentStage" to "Cancelled")
            )
        }
    }

    fun stopSingleTask(projectId: String, taskId: String) {
        activeTaskJobs["$projectId:$taskId"]?.cancel()
        engineScope.launch {
            val task = repository.getProjectTasks(projectId).firstOrNull { it.id == taskId } ?: return@launch
            repository.updateTask(
                projectId, taskId, task.nodeKey, task.executionId,
                mapOf(
                    "status" to TaskStatus.PAUSED.name,
                    "errorMessage" to "Stopped by operator."
                ),
                checkpointStatus = TaskStatus.PAUSED.name
            )
        }
    }

    fun restartTask(projectId: String, taskId: String) {
        engineScope.launch {
            val task = repository.getProjectTasks(projectId).firstOrNull { it.id == taskId } ?: return@launch
            val newExecId = "exec_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            repository.updateTask(
                projectId, taskId, task.nodeKey, newExecId,
                mapOf(
                    "status" to TaskStatus.READY.name,
                    "progress" to 0L,
                    "errorMessage" to "",
                    "executionId" to newExecId
                ),
                checkpointStatus = TaskStatus.READY.name
            )
            repository.updateProjectFields(
                projectId,
                mapOf("status" to ProjectStatus.RUNNING.name)
            )
            startOrResumeWorkflow(projectId)
        }
    }

    fun approveHumanGate(projectId: String, gateNodeKey: String) {
        engineScope.launch {
            val task = repository.getProjectTasks(projectId).firstOrNull { it.nodeKey == gateNodeKey } ?: return@launch
            repository.updateTask(
                projectId, task.id, task.nodeKey, task.executionId,
                mapOf(
                    "status" to TaskStatus.COMPLETED.name,
                    "progress" to 100L
                ),
                checkpointStatus = TaskStatus.COMPLETED.name,
                outputSnippet = task.outputPayload
            )
            val updates = mutableMapOf<String, Any>(
                "status" to ProjectStatus.RUNNING.name,
                "approvalGatePending" to "",
                "currentStage" to "Gate Approved: $gateNodeKey"
            )
            if (gateNodeKey == "publish_prep") {
                updates["publishAuthorized"] = true
            }
            repository.updateProjectFields(projectId, updates)
            repository.addAgentMessage(
                projectId,
                AgentMessage(
                    projectId = projectId,
                    taskId = task.id,
                    executionId = task.executionId,
                    fromAgentId = "user_operator",
                    toAgentId = "central_orchestrator",
                    messageType = MessageType.ORCHESTRATOR_DIRECTIVE.name,
                    summary = "User approved gate '$gateNodeKey'. Downstream workflow unlocked.",
                    roundNumber = 1L
                )
            )
            startOrResumeWorkflow(projectId)
        }
    }

    fun rejectGateAndRequestRevision(projectId: String, gateNodeKey: String, reason: String) {
        engineScope.launch {
            val tasks = repository.getProjectTasks(projectId)
            val targetNodeKey = if (gateNodeKey == "orchestrator_idea_gate") "creative_concepts" else "script_revision"
            val targetTask = tasks.firstOrNull { it.nodeKey == targetNodeKey } ?: return@launch
            val gateTask = tasks.firstOrNull { it.nodeKey == gateNodeKey }

            val newExecId = "exec_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            repository.updateTask(
                projectId, targetTask.id, targetTask.nodeKey, newExecId,
                mapOf(
                    "status" to TaskStatus.READY.name,
                    "progress" to 0L,
                    "inputPayload" to "USER REVISION REQUEST: $reason",
                    "executionId" to newExecId
                ),
                checkpointStatus = TaskStatus.READY.name
            )
            if (gateTask != null) {
                repository.updateTask(
                    projectId, gateTask.id, gateTask.nodeKey, gateTask.executionId,
                    mapOf("status" to TaskStatus.PENDING.name, "progress" to 0L),
                    checkpointStatus = TaskStatus.PENDING.name
                )
            }
            repository.updateProjectFields(
                projectId,
                mapOf(
                    "status" to ProjectStatus.RUNNING.name,
                    "approvalGatePending" to "",
                    "currentStage" to "Revising $targetNodeKey"
                )
            )
            repository.addAgentMessage(
                projectId,
                AgentMessage(
                    projectId = projectId,
                    taskId = targetTask.id,
                    executionId = newExecId,
                    fromAgentId = "user_operator",
                    toAgentId = targetTask.agentId,
                    messageType = MessageType.REVISION_REQUEST.name,
                    summary = "Operator requested revision before approving '$gateNodeKey'.",
                    reason = reason.take(1000),
                    roundNumber = 1L
                )
            )
            startOrResumeWorkflow(projectId)
        }
    }

    /**
     * Runs post-publication Growth Analyst -> Long-Term Learning Agent cycle using actual
     * provided YouTube Analytics telemetry. Learning lessons start unapproved until user reviews.
     */
    fun runPostPublishLearningCycle(
        projectId: String,
        views: Long,
        ctrPercent: Double,
        avgViewDurationMinutes: Double,
        impressions: Long,
        notes: String
    ) {
        engineScope.launch {
            val project = repository.getProject(projectId) ?: return@launch
            val agents = repository.getAgentsMap()
            val providers = repository.getProvidersMap()
            val execId = "learn_${UUID.randomUUID().toString().replace("-", "").take(8)}"

            val analyticsSummary = JSONObject().apply {
                put("views", views)
                put("impressions", impressions)
                put("ctrPercent", ctrPercent)
                put("avgViewDurationMinutes", avgViewDurationMinutes)
                put("operatorNotes", notes)
                put("channel", project.youtubeChannelName ?: "Unlinked")
            }.toString(2)

            repository.saveMemoryItem(
                projectId,
                ProjectMemoryItem(
                    projectId = projectId,
                    category = MemoryCategory.ANALYTICS.name,
                    title = "YouTube Analytics Snapshot",
                    content = analyticsSummary,
                    authorAgentId = "growth_analyst",
                    tags = listOf("analytics", "ctr", "retention"),
                    approved = true
                )
            )

            val growthAgent = agents["growth_analyst"] ?: return@launch
            val learningAgent = agents["learning_agent"] ?: return@launch

            val growthPrompt = """
                Analyze these actual YouTube Analytics metrics for "${project.title}" (niche: ${project.niche}):
                $analyticsSummary
                Do NOT claim guaranteed future virality. Identify concrete bottlenecks and diagnostic hypotheses.
            """.trimIndent()

            try {
                repository.recordAgentTelemetry(growthAgent.agentKey, AgentRunStatus.RUNNING, "Analyzing YouTube metrics", 0L, 0.0)
                val growthResp = gateway.execute(
                    AiGatewayRequest(growthAgent, growthPrompt, TaskComplexity.STANDARD, true, project.spendingLimitUsd - project.estimatedCostUsd),
                    providers
                )
                repository.recordAgentTelemetry(growthAgent.agentKey, AgentRunStatus.COMPLETED, "Analytics report ready", growthResp.totalTokens, growthResp.estimatedCostUsd)
                repository.saveMemoryItem(
                    projectId,
                    ProjectMemoryItem(
                        projectId = projectId,
                        category = MemoryCategory.ANALYTICS.name,
                        title = "Growth Analyst Diagnostic Report",
                        content = growthResp.text,
                        authorAgentId = growthAgent.agentKey,
                        tags = listOf("growth_analyst", "diagnosis"),
                        approved = true
                    )
                )

                val relevantMem = repository.retrieveRelevantMemory(
                    projectId,
                    setOf(MemoryCategory.SELECTED_IDEA, MemoryCategory.QUALITY_REPORT, MemoryCategory.ANALYTICS),
                    listOf(project.niche, "hook", "thumbnail"),
                    maxItems = 5
                ).joinToString("\n\n") { "[${it.category}] ${it.title}: ${it.content.take(900)}" }

                val learningPrompt = """
                    Based on the Growth Analyst diagnostic report and project history, propose 2-3 durable lessons and optional agent prompt refinements.
                    Growth Report:
                    ${growthResp.text}

                    Project Memory:
                    $relevantMem

                    Remember: Never claim guaranteed viral success, and set requiresUserApproval=true.
                """.trimIndent()

                repository.recordAgentTelemetry(learningAgent.agentKey, AgentRunStatus.RUNNING, "Synthesizing lessons", 0L, 0.0)
                val learnResp = gateway.execute(
                    AiGatewayRequest(learningAgent, learningPrompt, TaskComplexity.STANDARD, true, project.spendingLimitUsd - project.estimatedCostUsd),
                    providers
                )
                repository.recordAgentTelemetry(learningAgent.agentKey, AgentRunStatus.COMPLETED, "Proposed lessons awaiting approval", learnResp.totalTokens, learnResp.estimatedCostUsd)
                repository.saveMemoryItem(
                    projectId,
                    ProjectMemoryItem(
                        projectId = projectId,
                        category = MemoryCategory.LEARNED_LESSON.name,
                        title = "Proposed Studio Lessons (Pending User Approval)",
                        content = learnResp.text,
                        authorAgentId = learningAgent.agentKey,
                        tags = listOf("learning_agent", "prompt_proposal"),
                        approved = false // Must be explicitly approved by user!
                    )
                )

                repository.addAgentMessage(
                    projectId,
                    AgentMessage(
                        projectId = projectId,
                        taskId = "post_publish_learning",
                        executionId = execId,
                        fromAgentId = learningAgent.agentKey,
                        toAgentId = "user_operator",
                        messageType = MessageType.ACTION_RECOMMENDATION.name,
                        summary = "Learning Agent proposed improvements from YouTube Analytics. Review & approve in Shared Memory.",
                        roundNumber = 1L
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Post-publish learning failed", e)
                repository.recordAgentTelemetry(learningAgent.agentKey, AgentRunStatus.ERROR, e.message ?: "Error", 0L, 0.0)
            }
        }
    }

    private suspend fun runDagLoop(projectId: String) {
        try {
            repository.updateProjectFields(
                projectId,
                mapOf("status" to ProjectStatus.RUNNING.name, "currentStage" to "Orchestrating DAG")
            )

            while (true) {
                val project = repository.getProject(projectId) ?: break
                if (project.statusEnum() == ProjectStatus.PAUSED || project.statusEnum() == ProjectStatus.CANCELLED) {
                    break
                }

                // Check budget guardrail before launching new wave
                if (project.estimatedCostUsd >= project.spendingLimitUsd) {
                    repository.updateProjectFields(
                        projectId,
                        mapOf(
                            "status" to ProjectStatus.PAUSED.name,
                            "currentStage" to "Spending Limit Reached ($${String.format("%.2f", project.spendingLimitUsd)})"
                        )
                    )
                    repository.addAgentMessage(
                        projectId,
                        AgentMessage(
                            projectId = projectId,
                            taskId = "budget_guard",
                            executionId = "guard",
                            fromAgentId = "central_orchestrator",
                            toAgentId = "user_operator",
                            messageType = MessageType.CONFLICT_ESCALATION.name,
                            summary = "Paused workflow: estimated cost reached spending limit.",
                            roundNumber = 1L
                        )
                    )
                    break
                }

                val tasks = repository.getProjectTasks(projectId)
                if (tasks.isEmpty()) break

                val completedKeys = tasks.filter { it.statusEnum() == TaskStatus.COMPLETED }.map { it.nodeKey }.toSet()

                // Promote PENDING nodes whose dependencies are all COMPLETED
                for (task in tasks) {
                    if (task.statusEnum() == TaskStatus.PENDING && task.dependsOn.all { it in completedKeys }) {
                        repository.updateTask(
                            projectId, task.id, task.nodeKey, task.executionId,
                            mapOf("status" to TaskStatus.READY.name),
                            checkpointStatus = TaskStatus.READY.name
                        )
                    }
                }

                val refreshed = repository.getProjectTasks(projectId)
                if (refreshed.all { it.statusEnum() == TaskStatus.COMPLETED }) {
                    repository.updateProjectFields(
                        projectId,
                        mapOf("status" to ProjectStatus.COMPLETED.name, "currentStage" to "Production Complete")
                    )
                    break
                }

                val waitingGate = refreshed.firstOrNull { it.statusEnum() == TaskStatus.WAITING_GATE }
                if (waitingGate != null) {
                    val gateName = waitingGate.branchCondition?.removePrefix("GATE:") ?: waitingGate.nodeKey
                    repository.updateProjectFields(
                        projectId,
                        mapOf(
                            "status" to ProjectStatus.AWAITING_APPROVAL.name,
                            "approvalGatePending" to gateName,
                            "currentStage" to "Human Gate: $gateName"
                        )
                    )
                    break
                }

                val readyNodes = refreshed.filter { it.statusEnum() == TaskStatus.READY }
                if (readyNodes.isEmpty()) {
                    val hasFailed = refreshed.any { it.statusEnum() == TaskStatus.FAILED }
                    val hasPaused = refreshed.any { it.statusEnum() == TaskStatus.PAUSED }
                    if (hasFailed) {
                        repository.updateProjectFields(
                            projectId,
                            mapOf("status" to ProjectStatus.FAILED.name, "currentStage" to "Task Failure Detected")
                        )
                    } else if (hasPaused) {
                        repository.updateProjectFields(
                            projectId,
                            mapOf("status" to ProjectStatus.PAUSED.name, "currentStage" to "Agent/Task Paused")
                        )
                    }
                    break
                }

                val agentsMap = repository.getAgentsMap()
                val executableWave = readyNodes.filter { task ->
                    val agent = agentsMap[task.agentId]
                    agent == null || !agent.paused
                }

                if (executableWave.isEmpty()) {
                    repository.updateProjectFields(
                        projectId,
                        mapOf("status" to ProjectStatus.PAUSED.name, "currentStage" to "Assigned Agent(s) Paused")
                    )
                    break
                }

                // Execute all unblocked independent nodes in parallel!
                coroutineScope {
                    executableWave.map { task ->
                        async {
                            val jobKey = "$projectId:${task.id}"
                            activeTaskJobs[jobKey] = coroutineContext[Job]!!
                            try {
                                executeSingleNode(project, task, agentsMap)
                            } finally {
                                activeTaskJobs.remove(jobKey)
                            }
                        }
                    }.awaitAll()
                }
                delay(200L)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "DAG loop error for $projectId", e)
            repository.updateProjectFields(
                projectId,
                mapOf("status" to ProjectStatus.FAILED.name, "currentStage" to "Engine Error: ${e.message?.take(60)}")
            )
        } finally {
            activeProjectJobs.remove(projectId)
        }
    }

    private suspend fun executeSingleNode(
        project: ProductionProject,
        task: WorkflowTask,
        agentsMap: Map<String, AgentProfile>
    ) {
        val agent = agentsMap[task.agentId] ?: return
        val providers = repository.getProvidersMap()

        // Gate check before executing publish_prep or orchestrator_idea_gate if manual approval required
        if (task.nodeKey == "publish_prep" && !project.publishAuthorized) {
            repository.updateTask(
                project.id, task.id, task.nodeKey, task.executionId,
                mapOf(
                    "status" to TaskStatus.WAITING_GATE.name,
                    "progress" to 50L,
                    "outputPayload" to "YouTube Publishing Agent prepared upload readiness check. Awaiting explicit user publishing authorization."
                ),
                checkpointStatus = TaskStatus.WAITING_GATE.name
            )
            repository.addAgentMessage(
                project.id,
                AgentMessage(
                    projectId = project.id,
                    taskId = task.id,
                    executionId = task.executionId,
                    fromAgentId = agent.agentKey,
                    toAgentId = "user_operator",
                    messageType = MessageType.ACTION_RECOMMENDATION.name,
                    summary = "Release package ready. Explicit user authorization required before publishing.",
                    roundNumber = 1L
                )
            )
            return
        }

        // Retrieve focused shared memory for this node
        val relevantCategories = when (task.nodeKey) {
            "trend_hunt", "audience_map" -> setOf(MemoryCategory.LEARNED_LESSON, MemoryCategory.SUCCESS_STRATEGY)
            "trend_score" -> setOf(MemoryCategory.RESEARCH_FINDING, MemoryCategory.LEARNED_LESSON)
            "creative_concepts", "competitor_audit", "orchestrator_idea_gate" ->
                setOf(MemoryCategory.RESEARCH_FINDING, MemoryCategory.DECISION, MemoryCategory.FAILED_EXPERIMENT)
            "script_draft", "retention_audit", "story_audit", "script_revision", "quality_audit" ->
                setOf(MemoryCategory.SELECTED_IDEA, MemoryCategory.RESEARCH_FINDING, MemoryCategory.SCRIPT_REVISION, MemoryCategory.DECISION)
            else -> setOf(MemoryCategory.SELECTED_IDEA, MemoryCategory.SCRIPT_REVISION, MemoryCategory.STORYBOARD, MemoryCategory.PRODUCTION_ASSET, MemoryCategory.QUALITY_REPORT)
        }

        val retrievedMemory = repository.retrieveRelevantMemory(
            project.id,
            relevantCategories,
            listOf(project.niche, project.title, task.nodeKey)
        )
        val memoryContext = if (retrievedMemory.isEmpty()) {
            "No prior memory artifacts yet."
        } else {
            retrievedMemory.joinToString("\n\n") { "[${it.category}] ${it.title}:\n${it.content.take(1800)}" }
        }

        val prompt = buildString {
            appendLine("PROJECT: ${project.title}")
            appendLine("NICHE: ${project.niche}")
            appendLine("TOPIC BRIEF: ${project.topicPrompt}")
            appendLine("TARGET AUDIENCE: ${project.targetAudience}")
            appendLine("TASK NODE: ${task.nodeKey} (${task.title})")
            appendLine("EXECUTION ID: ${task.executionId}")
            if (task.inputPayload.isNotBlank() && task.inputPayload != "{}") {
                appendLine("DIRECT INPUT / REVISION FEEDBACK:\n${task.inputPayload}")
            }
            appendLine("\nRETRIEVED SHARED PROJECT MEMORY:\n$memoryContext")
            appendLine("\nREQUIRED OUTPUT SCHEMA:\n${agent.outputSchemaJson}")
        }

        repository.updateTask(
            project.id, task.id, task.nodeKey, task.executionId,
            mapOf(
                "status" to TaskStatus.RUNNING.name,
                "progress" to 25L,
                "inputPayload" to prompt.take(19000)
            ),
            checkpointStatus = TaskStatus.RUNNING.name
        )
        repository.recordAgentTelemetry(agent.agentKey, AgentRunStatus.RUNNING, "Executing ${task.title}", 0L, 0.0)

        val complexity = when (task.nodeKey) {
            "orchestrator_idea_gate", "quality_audit", "creative_concepts" -> TaskComplexity.CRITICAL_DECISION
            "trend_hunt", "trend_score", "voice_sheet", "metadata_pack" -> TaskComplexity.ROUTINE
            else -> TaskComplexity.STANDARD
        }

        try {
            val response = gateway.execute(
                AiGatewayRequest(
                    agent = agent,
                    prompt = prompt,
                    complexity = complexity,
                    requiresStructuredJson = true,
                    budgetRemainingUsd = (project.spendingLimitUsd - project.estimatedCostUsd).coerceAtLeast(0.05)
                ),
                providers
            )

            // Persist output into Shared Memory automatically according to node category
            val memCategory = mapNodeToMemoryCategory(task.nodeKey)
            repository.saveMemoryItem(
                project.id,
                ProjectMemoryItem(
                    projectId = project.id,
                    category = memCategory.name,
                    title = "${agent.displayName}: ${task.title}",
                    content = response.text,
                    authorAgentId = agent.agentKey,
                    tags = listOf(task.nodeKey, agent.agentKey, project.niche.take(24)),
                    revisionNumber = task.retryCount + 1L,
                    approved = true
                )
            )

            // Handle controlled debate & review message posting
            val msgType = when (task.nodeKey) {
                "competitor_audit" -> MessageType.FINDING_SHARE
                "retention_audit", "story_audit" -> {
                    val needsRev = response.text.contains("\"revisionRequired\": true", ignoreCase = true) ||
                        response.text.contains("\"revisionRequired\":true", ignoreCase = true)
                    if (needsRev) MessageType.REVISION_REQUEST else MessageType.TASK_RESULT
                }
                "orchestrator_idea_gate" -> MessageType.ORCHESTRATOR_DIRECTIVE
                else -> MessageType.TASK_RESULT
            }

            val recipient = when (task.nodeKey) {
                "trend_hunt" -> "trend_analyst"
                "competitor_audit" -> "central_orchestrator"
                "retention_audit", "story_audit" -> "scriptwriter"
                else -> "central_orchestrator"
            }

            repository.addAgentMessage(
                project.id,
                AgentMessage(
                    projectId = project.id,
                    taskId = task.id,
                    executionId = task.executionId,
                    fromAgentId = agent.agentKey,
                    toAgentId = recipient,
                    messageType = msgType.name,
                    summary = "${agent.displayName} completed '${task.title}' via ${response.modelUsed} (${response.totalTokens} tokens).",
                    reason = if (msgType == MessageType.REVISION_REQUEST) "Critique notes logged for scriptwriter revision." else null,
                    roundNumber = 1L
                )
            )

            // Human approval gate pause if orchestrator_idea_gate and autonomous mode is off
            val finalTaskStatus = if (task.nodeKey == "orchestrator_idea_gate" && !project.autonomousEnabled) {
                TaskStatus.WAITING_GATE.name
            } else {
                TaskStatus.COMPLETED.name
            }

            repository.updateTask(
                project.id, task.id, task.nodeKey, task.executionId,
                mapOf(
                    "status" to finalTaskStatus,
                    "progress" to if (finalTaskStatus == TaskStatus.COMPLETED.name) 100L else 85L,
                    "outputPayload" to response.text.take(39000),
                    "providerUsed" to response.providerUsed.name,
                    "modelUsed" to response.modelUsed,
                    "tokensUsed" to response.totalTokens,
                    "estimatedCostUsd" to response.estimatedCostUsd
                ),
                checkpointStatus = finalTaskStatus,
                outputSnippet = response.text
            )

            // Update project cumulative token & cost telemetry
            val latestProject = repository.getProject(project.id)
            if (latestProject != null) {
                repository.updateProjectFields(
                    project.id,
                    mapOf(
                        "totalTokens" to (latestProject.totalTokens + response.totalTokens),
                        "estimatedCostUsd" to (latestProject.estimatedCostUsd + response.estimatedCostUsd),
                        "currentStage" to task.title
                    )
                )
            }

            repository.recordAgentTelemetry(
                agent.agentKey,
                AgentRunStatus.COMPLETED,
                "Finished ${task.title} (${response.latencyMs}ms)",
                response.totalTokens,
                response.estimatedCostUsd
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val nextRetry = task.retryCount + 1L
            repository.updateTask(
                project.id, task.id, task.nodeKey, task.executionId,
                mapOf(
                    "status" to TaskStatus.FAILED.name,
                    "retryCount" to nextRetry.coerceAtMost(10L),
                    "errorMessage" to (e.message ?: "Execution failed").take(950)
                ),
                checkpointStatus = TaskStatus.FAILED.name
            )
            repository.recordAgentTelemetry(
                agent.agentKey,
                AgentRunStatus.ERROR,
                e.message?.take(120) ?: "Failed",
                0L,
                0.0
            )
            repository.addAgentMessage(
                project.id,
                AgentMessage(
                    projectId = project.id,
                    taskId = task.id,
                    executionId = task.executionId,
                    fromAgentId = agent.agentKey,
                    toAgentId = "central_orchestrator",
                    messageType = MessageType.CONFLICT_ESCALATION.name,
                    summary = "Task '${task.title}' failed after retries.",
                    reason = e.message?.take(500),
                    roundNumber = 1L
                )
            )
        }
    }

    private fun mapNodeToMemoryCategory(nodeKey: String): MemoryCategory = when (nodeKey) {
        "trend_hunt", "trend_score", "audience_map", "competitor_audit" -> MemoryCategory.RESEARCH_FINDING
        "creative_concepts" -> MemoryCategory.SELECTED_IDEA
        "orchestrator_idea_gate" -> MemoryCategory.DECISION
        "script_draft", "script_revision" -> MemoryCategory.SCRIPT_REVISION
        "retention_audit", "story_audit", "quality_audit" -> MemoryCategory.QUALITY_REPORT
        "storyboard_gen" -> MemoryCategory.STORYBOARD
        "visual_direction", "voice_sheet", "video_edl", "thumbnail_design", "metadata_pack" -> MemoryCategory.PRODUCTION_ASSET
        "publish_prep" -> MemoryCategory.PUBLISHING_RECORD
        else -> MemoryCategory.RESEARCH_FINDING
    }

    companion object {
        private const val TAG = "WorkflowDagEngine"
    }
}
