package com.example.studyplannerlite.agent

import com.example.studyplannerlite.data.Task

sealed class AgentExecutionResult {

    data class TaskAdded(val title: String) : AgentExecutionResult()

    data class TaskUpdated(val title: String) : AgentExecutionResult()

    data class TaskDeleted(val title: String) : AgentExecutionResult()

    data class TaskMarked(val title: String, val isDone: Boolean) : AgentExecutionResult()

    data class SortChanged(val order: String) : AgentExecutionResult()

    data class ShareRequested(val task: Task) : AgentExecutionResult()

    data class TaskList(val tasks: List<Task>) : AgentExecutionResult()

    data class Failure(val reason: AgentFailureReason) : AgentExecutionResult()

    object NoAction : AgentExecutionResult()
}

enum class AgentFailureReason {
    TASK_NOT_FOUND,
    TITLE_REQUIRED,
    INVALID_ACTION,
    UNKNOWN
}
