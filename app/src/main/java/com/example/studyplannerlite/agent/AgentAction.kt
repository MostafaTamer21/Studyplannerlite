package com.example.studyplannerlite.agent

sealed class AgentAction {

    data class AddTask(
        val title: String,
        val description: String,
        val deadline: Long
    ) : AgentAction()

    data class UpdateTask(
        val taskId: Int,
        val title: String?,
        val description: String?,
        val deadline: Long?
    ) : AgentAction()

    data class DeleteTask(val taskId: Int) : AgentAction()

    data class MarkDone(val taskId: Int, val isDone: Boolean) : AgentAction()

    data class SetSortOrder(val order: String) : AgentAction()

    data class ShareTask(val taskId: Int) : AgentAction()

    object ListTasks : AgentAction()

    object None : AgentAction()
}
