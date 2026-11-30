package com.example.data

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.local.ExecutionCheckpointDao
import com.example.local.ExecutionCheckpointEntity
import com.example.model.AgentMessage
import com.example.model.AgentProfile
import com.example.model.AgentRunStatus
import com.example.model.DefaultAgentCatalog
import com.example.model.MemoryCategory
import com.example.model.ProductionProject
import com.example.model.ProjectMemoryItem
import com.example.model.ProjectStatus
import com.example.model.ProviderConfig
import com.example.model.TaskStatus
import com.example.model.WorkflowTask
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StudioRepository(
    private val db: FirebaseFirestore,
    private val checkpointDao: ExecutionCheckpointDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.handleListenError(uid: String, path: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- Real-time Streams ---

    fun observeProjects(userId: String): Flow<List<ProductionProject>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/projects"
        emitAll(
            userDoc(userId).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProductionProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleListenError(userId, path)
        )
    }

    fun observeAgents(userId: String): Flow<List<AgentProfile>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/agents"
        val orderIndex = DefaultAgentCatalog.allAgentKeysInOrder.withIndex().associate { it.value to it.index }
        emitAll(
            userDoc(userId).collection("agents")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AgentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { orderIndex[it.agentKey] ?: 99 }
                }
                .handleListenError(userId, path)
        )
    }

    fun observeProviders(userId: String): Flow<List<ProviderConfig>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/providers"
        emitAll(
            userDoc(userId).collection("providers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProviderConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleListenError(userId, path)
        )
    }

    fun observeProjectTasks(userId: String, projectId: String): Flow<List<WorkflowTask>> = flow {
        require(userId.isNotBlank() && projectId.isNotBlank())
        val path = "users/$userId/projects/$projectId/tasks"
        emitAll(
            userDoc(userId).collection("projects").document(projectId).collection("tasks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WorkflowTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleListenError(userId, path)
        )
    }

    fun observeProjectMessages(userId: String, projectId: String): Flow<List<AgentMessage>> = flow {
        require(userId.isNotBlank() && projectId.isNotBlank())
        val path = "users/$userId/projects/$projectId/messages"
        emitAll(
            userDoc(userId).collection("projects").document(projectId).collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AgentMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleListenError(userId, path)
        )
    }

    fun observeProjectMemory(userId: String, projectId: String): Flow<List<ProjectMemoryItem>> = flow {
        require(userId.isNotBlank() && projectId.isNotBlank())
        val path = "users/$userId/projects/$projectId/memory"
        emitAll(
            userDoc(userId).collection("projects").document(projectId).collection("memory")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProjectMemoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleListenError(userId, path)
        )
    }

    // --- Seeding Defaults ---

    suspend fun ensureDefaultCatalogSeeded(userId: String): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId)
        val agentsRef = userDoc(uid).collection("agents")
        val existingAgents = agentsRef.get().await()
        val existingKeys = existingAgents.documents.map { it.id }.toSet()

        val defaultAgents = DefaultAgentCatalog.createDefaultAgents(uid)
        for (agent in defaultAgents) {
            if (agent.agentKey !in existingKeys) {
                agentsRef.document(agent.agentKey).set(agent.toCreateMap(uid)).await()
            }
        }

        val providersRef = userDoc(uid).collection("providers")
        val existingProviders = providersRef.get().await().documents.map { it.id }.toSet()
        for (provider in DefaultAgentCatalog.createDefaultProviders(uid)) {
            if (provider.providerType !in existingProviders) {
                providersRef.document(provider.providerType).set(provider.toCreateMap(uid)).await()
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/agents")
        Result.failure(e)
    }

    // --- Projects ---

    suspend fun createProjectWithDag(
        title: String,
        niche: String,
        topicPrompt: String,
        targetAudience: String,
        spendingLimitUsd: Double,
        autonomousEnabled: Boolean,
        youtubeChannelName: String?
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            val cleanNiche = niche.trim().take(100)
            val cleanPrompt = topicPrompt.trim().take(2000)
            require(cleanTitle.isNotEmpty()) { "Project title cannot be empty" }
            require(cleanNiche.isNotEmpty()) { "Niche cannot be empty" }
            require(cleanPrompt.isNotEmpty()) { "Topic prompt cannot be empty" }

            val projectId = "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "users/$uid/projects/$projectId"
            val project = ProductionProject(
                id = projectId,
                userId = uid,
                title = cleanTitle,
                niche = cleanNiche,
                topicPrompt = cleanPrompt,
                targetAudience = targetAudience.trim().take(400),
                status = ProjectStatus.PLANNING.name,
                currentStage = "DAG Planned",
                spendingLimitUsd = spendingLimitUsd.coerceIn(0.5, 1000.0),
                autonomousEnabled = autonomousEnabled,
                youtubeChannelName = youtubeChannelName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                publishAuthorized = false
            )
            userDoc(uid).collection("projects").document(projectId)
                .set(project.toCreateMap(uid))
                .await()

            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun getProject(projectId: String): ProductionProject? = try {
        val uid = requireUserId()
        userDoc(uid).collection("projects").document(projectId).get().await()
            .toObject(ProductionProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/${auth.currentUser?.uid}/projects/$projectId")
        null
    }

    suspend fun updateProjectFields(projectId: String, updates: Map<String, Any>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/projects/$projectId"
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).collection("projects").document(projectId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/$uid/projects/$projectId"
        return try {
            val verifiedUid = requireUserId()
            val projRef = userDoc(verifiedUid).collection("projects").document(projectId)
            // Delete subcollections cleanly first
            for (sub in listOf("tasks", "messages", "memory")) {
                val docs = projRef.collection(sub).get().await()
                for (doc in docs.documents) {
                    doc.reference.delete().await()
                }
            }
            projRef.delete().await()
            checkpointDao.clearProjectCheckpoints(verifiedUid, projectId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Workflow Tasks & Checkpoints ---

    suspend fun createTasksBatch(projectId: String, tasks: List<WorkflowTask>): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/tasks"
        return try {
            val uid = requireUserId()
            val colRef = userDoc(uid).collection("projects").document(projectId).collection("tasks")
            for (task in tasks) {
                val taskId = task.id.ifBlank { task.nodeKey }
                colRef.document(taskId).set(task.toCreateMap(uid, projectId)).await()
                checkpointDao.upsertCheckpoint(
                    ExecutionCheckpointEntity(
                        taskId = taskId,
                        projectId = projectId,
                        userId = uid,
                        nodeKey = task.nodeKey,
                        executionId = task.executionId,
                        status = task.status,
                        idempotencyKey = "${projectId}_${task.nodeKey}_${task.executionId}",
                        lastOutputSnippet = task.outputPayload.take(300)
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun getProjectTasks(projectId: String): List<WorkflowTask> = try {
        val uid = requireUserId()
        userDoc(uid).collection("projects").document(projectId).collection("tasks")
            .get().await()
            .toObjects(WorkflowTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users/${auth.currentUser?.uid}/projects/$projectId/tasks")
        emptyList()
    }

    suspend fun updateTask(
        projectId: String,
        taskId: String,
        nodeKey: String,
        executionId: String,
        updates: Map<String, Any>,
        checkpointStatus: String? = null,
        outputSnippet: String = ""
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).collection("projects").document(projectId)
                .collection("tasks").document(taskId)
                .update(payload)
                .await()

            if (checkpointStatus != null) {
                checkpointDao.upsertCheckpoint(
                    ExecutionCheckpointEntity(
                        taskId = taskId,
                        projectId = projectId,
                        userId = uid,
                        nodeKey = nodeKey,
                        executionId = executionId,
                        status = checkpointStatus,
                        idempotencyKey = "${projectId}_${nodeKey}_${executionId}",
                        lastOutputSnippet = outputSnippet.take(300)
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recoverInterruptedLocalTasks(userId: String): Int {
        return try {
            val uid = requireUserId()
            if (uid != userId) return 0
            val stuck = checkpointDao.findInterruptedRunningTasks(uid)
            var recovered = 0
            for (item in stuck) {
                val taskRef = userDoc(uid).collection("projects").document(item.projectId)
                    .collection("tasks").document(item.taskId)
                val snap = taskRef.get().await()
                if (snap.exists() && snap.getString("status") == TaskStatus.RUNNING.name) {
                    taskRef.update(
                        mapOf(
                            "status" to TaskStatus.READY.name,
                            "errorMessage" to "Recovered from interrupted execution; ready to resume.",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    checkpointDao.upsertCheckpoint(item.copy(status = TaskStatus.READY.name))
                    recovered++
                } else {
                    checkpointDao.upsertCheckpoint(
                        item.copy(status = snap.getString("status") ?: TaskStatus.COMPLETED.name)
                    )
                }
            }
            recovered
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/projects")
            0
        }
    }

    // --- Agent Messages ---

    suspend fun addAgentMessage(projectId: String, message: AgentMessage): Result<Unit> {
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/messages/$msgId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("projects").document(projectId)
                .collection("messages").document(msgId)
                .set(message.toCreateMap(uid, projectId))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Shared Memory & Retrieval ---

    suspend fun saveMemoryItem(projectId: String, item: ProjectMemoryItem): Result<String> {
        val memId = item.id.ifBlank { "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/memory/$memId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("projects").document(projectId)
                .collection("memory").document(memId)
                .set(item.toCreateMap(uid, projectId))
                .await()
            Result.success(memId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemoryApproval(projectId: String, memoryId: String, approved: Boolean): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/memory/$memoryId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("projects").document(projectId)
                .collection("memory").document(memoryId)
                .update(mapOf("approved" to approved, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Retrieval-augmented context loader: pulls only memory items matching relevant categories
     * and keyword relevance for the current agent task so prompts stay focused and token-efficient.
     */
    suspend fun retrieveRelevantMemory(
        projectId: String,
        categories: Set<MemoryCategory>,
        keywords: List<String>,
        maxItems: Int = 6
    ): List<ProjectMemoryItem> = try {
        val uid = requireUserId()
        val all = userDoc(uid).collection("projects").document(projectId)
            .collection("memory")
            .get().await()
            .toObjects(ProjectMemoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

        val lowerTerms = keywords.map { it.lowercase() }.filter { it.length >= 3 }
        all.filter { item ->
            item.categoryEnum() in categories || (item.categoryEnum() == MemoryCategory.LEARNED_LESSON && item.approved)
        }.sortedByDescending { item ->
            val categoryBoost = if (item.categoryEnum() in categories) 10 else 4
            val keywordHits = lowerTerms.count { term ->
                item.title.lowercase().contains(term) ||
                    item.content.lowercase().contains(term) ||
                    item.tags.any { it.lowercase().contains(term) }
            }
            val approvalBoost = if (item.approved) 2 else 0
            categoryBoost + keywordHits * 3 + approvalBoost + item.revisionNumber.toInt()
        }.take(maxItems)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users/${auth.currentUser?.uid}/projects/$projectId/memory")
        emptyList()
    }

    // --- Agent & Provider Configurations ---

    suspend fun getAgentsMap(): Map<String, AgentProfile> = try {
        val uid = requireUserId()
        userDoc(uid).collection("agents").get().await()
            .toObjects(AgentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .associateBy { it.agentKey }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users/${auth.currentUser?.uid}/agents")
        emptyMap()
    }

    suspend fun updateAgentConfig(agentKey: String, updates: Map<String, Any>): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/agents/$agentKey"
        return try {
            val uid = requireUserId()
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).collection("agents").document(agentKey).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAgentTelemetry(
        agentKey: String,
        status: AgentRunStatus,
        lastMessage: String,
        tokensDelta: Long,
        costDelta: Double
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/agents/$agentKey"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("agents").document(agentKey)
            val snap = ref.get().await()
            val currentTokens = snap.getLong("totalTokensUsed") ?: 0L
            val currentCost = snap.getDouble("totalEstimatedCostUsd") ?: 0.0
            ref.update(
                mapOf(
                    "lastStatus" to status.name,
                    "lastMessage" to lastMessage.take(500),
                    "totalTokensUsed" to (currentTokens + tokensDelta.coerceAtLeast(0L)),
                    "totalEstimatedCostUsd" to (currentCost + costDelta.coerceAtLeast(0.0)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun getProvidersMap(): Map<com.example.model.ProviderType, ProviderConfig> = try {
        val uid = requireUserId()
        userDoc(uid).collection("providers").get().await()
            .toObjects(ProviderConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .associateBy { it.providerEnum() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users/${auth.currentUser?.uid}/providers")
        emptyMap()
    }

    suspend fun updateProviderConfig(providerType: String, updates: Map<String, Any>): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/providers/$providerType"
        return try {
            val uid = requireUserId()
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).collection("providers").document(providerType).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
