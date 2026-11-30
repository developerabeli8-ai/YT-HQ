package com.example.model

enum class ProviderType(val label: String) {
    GEMINI("Google Gemini"),
    OPENROUTER("OpenRouter"),
    OMNIROUTE("OmniRoute");

    companion object {
        fun fromRaw(raw: String): ProviderType =
            entries.firstOrNull { it.name == raw } ?: GEMINI
    }
}

enum class AgentDepartment(val label: String) {
    COMMAND("Command & Orchestration"),
    DISCOVERY("Discovery & Intelligence"),
    CREATIVE("Creative & Narrative"),
    PRODUCTION("Visual & Media Production"),
    PACKAGING("Packaging & Quality Assurance"),
    DISTRIBUTION("Distribution & Learning");

    companion object {
        fun fromRaw(raw: String): AgentDepartment =
            entries.firstOrNull { it.name == raw || it.label == raw } ?: COMMAND
    }
}

enum class ProjectStatus(val label: String) {
    PLANNING("Planning"),
    RUNNING("Running"),
    PAUSED("Paused"),
    AWAITING_APPROVAL("Awaiting Approval"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: PLANNING
    }
}

enum class TaskStatus(val label: String) {
    PENDING("Pending"),
    READY("Ready"),
    RUNNING("Running"),
    WAITING_GATE("Approval Gate"),
    REVISION_REQUESTED("Revision Requested"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    PAUSED("Paused"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class MessageType(val label: String) {
    TASK_RESULT("Task Result"),
    CLARIFICATION_REQUEST("Clarification"),
    REVISION_REQUEST("Revision Request"),
    REJECTION("Rejection"),
    FINDING_SHARE("Finding Share"),
    ACTION_RECOMMENDATION("Recommendation"),
    CONFLICT_ESCALATION("Escalation"),
    ORCHESTRATOR_DIRECTIVE("Directive");

    companion object {
        fun fromRaw(raw: String): MessageType =
            entries.firstOrNull { it.name == raw } ?: TASK_RESULT
    }
}

enum class MemoryCategory(val label: String) {
    RESEARCH_FINDING("Research Findings"),
    SELECTED_IDEA("Selected Ideas"),
    SCRIPT_REVISION("Scripts & Revisions"),
    STORYBOARD("Storyboards"),
    PRODUCTION_ASSET("Production Assets"),
    QUALITY_REPORT("Quality Reports"),
    PUBLISHING_RECORD("Publishing Records"),
    ANALYTICS("Analytics"),
    DECISION("Decisions"),
    SUCCESS_STRATEGY("Winning Strategies"),
    FAILED_EXPERIMENT("Failed Experiments"),
    LEARNED_LESSON("Learned Lessons");

    companion object {
        fun fromRaw(raw: String): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: RESEARCH_FINDING
    }
}

enum class AgentRunStatus(val label: String) {
    IDLE("Idle"),
    RUNNING("Active"),
    PAUSED("Paused"),
    ERROR("Error"),
    COMPLETED("Done");

    companion object {
        fun fromRaw(raw: String): AgentRunStatus =
            entries.firstOrNull { it.name == raw } ?: IDLE
    }
}

enum class TaskComplexity {
    ROUTINE,
    STANDARD,
    CRITICAL_DECISION
}
