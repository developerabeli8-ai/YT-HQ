package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class ProductionProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val niche: String = "",
    val topicPrompt: String = "",
    val targetAudience: String = "",
    val status: String = ProjectStatus.PLANNING.name,
    val currentStage: String = "Initialized",
    val approvalGatePending: String? = null,
    val totalTokens: Long = 0L,
    val estimatedCostUsd: Double = 0.0,
    val spendingLimitUsd: Double = 5.0,
    val autonomousEnabled: Boolean = false,
    val youtubeChannelName: String? = null,
    val publishAuthorized: Boolean = false,
    val scheduledPublishIso: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun statusEnum(): ProjectStatus = ProjectStatus.fromRaw(status)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mapOf(
            "userId" to uid,
            "title" to title.take(160),
            "niche" to niche.take(100),
            "topicPrompt" to topicPrompt.take(2000),
            "targetAudience" to targetAudience.take(400),
            "status" to status,
            "currentStage" to currentStage.take(120),
            "approvalGatePending" to approvalGatePending?.take(60),
            "totalTokens" to totalTokens,
            "estimatedCostUsd" to estimatedCostUsd,
            "spendingLimitUsd" to spendingLimitUsd.coerceIn(0.1, 10000.0),
            "autonomousEnabled" to autonomousEnabled,
            "youtubeChannelName" to youtubeChannelName?.take(120),
            "publishAuthorized" to publishAuthorized,
            "scheduledPublishIso" to scheduledPublishIso?.take(60),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class WorkflowTask(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val userId: String = "",
    val nodeKey: String = "",
    val title: String = "",
    val agentId: String = "",
    val dependsOn: List<String> = emptyList(),
    val branchCondition: String? = null,
    val status: String = TaskStatus.PENDING.name,
    val progress: Long = 0L,
    val inputPayload: String = "",
    val outputPayload: String = "",
    val providerUsed: String = ProviderType.GEMINI.name,
    val modelUsed: String = "gemini-3.8-flash",
    val tokensUsed: Long = 0L,
    val estimatedCostUsd: Double = 0.0,
    val retryCount: Long = 0L,
    val errorMessage: String? = null,
    val executionId: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun statusEnum(): TaskStatus = TaskStatus.fromRaw(status)

    fun toCreateMap(uid: String, projId: String): Map<String, Any> {
        val raw = mapOf(
            "projectId" to projId,
            "userId" to uid,
            "nodeKey" to nodeKey.take(80),
            "title" to title.take(160),
            "agentId" to agentId.take(60),
            "dependsOn" to dependsOn.take(10),
            "branchCondition" to branchCondition?.take(120),
            "status" to status,
            "progress" to progress.coerceIn(0L, 100L),
            "inputPayload" to inputPayload.take(20000),
            "outputPayload" to outputPayload.take(40000),
            "providerUsed" to providerUsed.take(60),
            "modelUsed" to modelUsed.take(120),
            "tokensUsed" to tokensUsed.coerceAtLeast(0L),
            "estimatedCostUsd" to estimatedCostUsd.coerceAtLeast(0.0),
            "retryCount" to retryCount.coerceIn(0L, 10L),
            "errorMessage" to errorMessage?.take(1000),
            "executionId" to executionId.take(80),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AgentMessage(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val userId: String = "",
    val taskId: String = "",
    val executionId: String = "",
    val fromAgentId: String = "",
    val toAgentId: String = "",
    val messageType: String = MessageType.TASK_RESULT.name,
    val summary: String = "",
    val reason: String? = null,
    val roundNumber: Long = 1L,
    val createdAt: Timestamp? = null
) {
    fun typeEnum(): MessageType = MessageType.fromRaw(messageType)

    fun toCreateMap(uid: String, projId: String): Map<String, Any> {
        val raw = mapOf(
            "projectId" to projId,
            "userId" to uid,
            "taskId" to taskId.take(128),
            "executionId" to executionId.take(80),
            "fromAgentId" to fromAgentId.take(60),
            "toAgentId" to toAgentId.take(60),
            "messageType" to messageType,
            "summary" to summary.take(4000).ifBlank { "Completed step." },
            "reason" to reason?.take(1000),
            "roundNumber" to roundNumber.coerceIn(0L, 10L),
            "createdAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class ProjectMemoryItem(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val userId: String = "",
    val category: String = MemoryCategory.RESEARCH_FINDING.name,
    val title: String = "",
    val content: String = "",
    val authorAgentId: String = "",
    val tags: List<String> = emptyList(),
    val revisionNumber: Long = 1L,
    val approved: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): MemoryCategory = MemoryCategory.fromRaw(category)

    fun toCreateMap(uid: String, projId: String): Map<String, Any> = mapOf(
        "projectId" to projId,
        "userId" to uid,
        "category" to category,
        "title" to title.take(180).ifBlank { "Artifact" },
        "content" to content.take(40000).ifBlank { "-" },
        "authorAgentId" to authorAgentId.take(60),
        "tags" to tags.take(10),
        "revisionNumber" to revisionNumber.coerceAtLeast(0L),
        "approved" to approved,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AgentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val agentKey: String = "",
    val displayName: String = "",
    val department: String = AgentDepartment.COMMAND.name,
    val roleSummary: String = "",
    val systemInstruction: String = "",
    val providerType: String = ProviderType.GEMINI.name,
    val modelName: String = "gemini-3.8-flash",
    val fallbackModelName: String = "gemini-3.5-flash-lite",
    val temperature: Double = 0.5,
    val maxOutputTokens: Long = 4096L,
    val timeoutSeconds: Long = 60L,
    val retryLimit: Long = 2L,
    val inputSchemaJson: String = "{}",
    val outputSchemaJson: String = "{}",
    val allowedTools: List<String> = emptyList(),
    val paused: Boolean = false,
    val totalTokensUsed: Long = 0L,
    val totalEstimatedCostUsd: Double = 0.0,
    val lastStatus: String = AgentRunStatus.IDLE.name,
    val lastMessage: String = "Standby",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun providerEnum(): ProviderType = ProviderType.fromRaw(providerType)
    fun departmentEnum(): AgentDepartment = AgentDepartment.fromRaw(department)
    fun statusEnum(): AgentRunStatus = AgentRunStatus.fromRaw(lastStatus)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "agentKey" to agentKey.take(60),
        "displayName" to displayName.take(80),
        "department" to department.take(60),
        "roleSummary" to roleSummary.take(400),
        "systemInstruction" to systemInstruction.take(8000),
        "providerType" to providerType,
        "modelName" to modelName.take(120),
        "fallbackModelName" to fallbackModelName.take(120),
        "temperature" to temperature.coerceIn(0.0, 2.0),
        "maxOutputTokens" to maxOutputTokens.coerceIn(128L, 65536L),
        "timeoutSeconds" to timeoutSeconds.coerceIn(10L, 180L),
        "retryLimit" to retryLimit.coerceIn(0L, 5L),
        "inputSchemaJson" to inputSchemaJson.take(4000),
        "outputSchemaJson" to outputSchemaJson.take(4000),
        "allowedTools" to allowedTools.take(15),
        "paused" to paused,
        "totalTokensUsed" to totalTokensUsed.coerceAtLeast(0L),
        "totalEstimatedCostUsd" to totalEstimatedCostUsd.coerceAtLeast(0.0),
        "lastStatus" to lastStatus,
        "lastMessage" to lastMessage.take(500),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ProviderConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val providerType: String = ProviderType.GEMINI.name,
    val endpointUrl: String = "",
    val defaultModel: String = "gemini-3.8-flash",
    val fallbackModel: String = "gemini-3.5-flash-lite",
    val timeoutSeconds: Long = 60L,
    val retryLimit: Long = 2L,
    val enabled: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun providerEnum(): ProviderType = ProviderType.fromRaw(providerType)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "providerType" to providerType,
        "endpointUrl" to endpointUrl.take(500),
        "defaultModel" to defaultModel.take(120),
        "fallbackModel" to fallbackModel.take(120),
        "timeoutSeconds" to timeoutSeconds.coerceIn(10L, 180L),
        "retryLimit" to retryLimit.coerceIn(0L, 5L),
        "enabled" to enabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
