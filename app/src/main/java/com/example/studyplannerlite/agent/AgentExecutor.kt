package com.example.studyplannerlite.agent

import com.example.studyplannerlite.data.Task
import com.example.studyplannerlite.data.TaskDao
import com.example.studyplannerlite.settings.SettingsManager

class AgentExecutor(
    private val taskDao: TaskDao,
    private val settingsManager: SettingsManager,
    private val now: () -> Long = { System.currentTimeMillis() }
) {

    suspend fun execute(action: AgentAction): AgentExecutionResult =
        when (action) {
            is AgentAction.AddTask -> addTask(action)
            is AgentAction.UpdateTask -> updateTask(action)
            is AgentAction.DeleteTask -> deleteTask(action)
            is AgentAction.MarkDone -> markDone(action)
            is AgentAction.SetSortOrder -> setSortOrder(action)
            is AgentAction.ShareTask -> shareTask(action)
            is AgentAction.ListTasks -> AgentExecutionResult.TaskList(taskDao.getAllTasks())
            is AgentAction.None -> AgentExecutionResult.NoAction
        }

    private suspend fun addTask(action: AgentAction.AddTask): AgentExecutionResult {
        val title = action.title.trim()
        if (title.isEmpty()) {
            return AgentExecutionResult.Failure(AgentFailureReason.TITLE_REQUIRED)
        }

        val deadline = if (action.deadline > 0L) {
            action.deadline
        } else {
            AgentDateParser.startOfToday(now())
        }

        taskDao.insert(
            Task(
                title = title,
                description = action.description.trim(),
                deadline = deadline
            )
        )
        return AgentExecutionResult.TaskAdded(title)
    }

    private suspend fun updateTask(action: AgentAction.UpdateTask): AgentExecutionResult {
        if (action.taskId <= 0) {
            return AgentExecutionResult.Failure(AgentFailureReason.INVALID_ACTION)
        }
        if (action.title != null && action.title.isEmpty()) {
            return AgentExecutionResult.Failure(AgentFailureReason.TITLE_REQUIRED)
        }

        val task = taskDao.getTaskById(action.taskId)
            ?: return AgentExecutionResult.Failure(AgentFailureReason.TASK_NOT_FOUND)

        val updated = task.copy(
            title = action.title ?: task.title,
            description = action.description ?: task.description,
            deadline = action.deadline ?: task.deadline
        )
        taskDao.update(updated)
        return AgentExecutionResult.TaskUpdated(updated.title)
    }

    private suspend fun deleteTask(action: AgentAction.DeleteTask): AgentExecutionResult {
        if (action.taskId <= 0) {
            return AgentExecutionResult.Failure(AgentFailureReason.INVALID_ACTION)
        }

        val task = taskDao.getTaskById(action.taskId)
            ?: return AgentExecutionResult.Failure(AgentFailureReason.TASK_NOT_FOUND)

        taskDao.delete(task)
        return AgentExecutionResult.TaskDeleted(task.title)
    }

    private suspend fun markDone(action: AgentAction.MarkDone): AgentExecutionResult {
        if (action.taskId <= 0) {
            return AgentExecutionResult.Failure(AgentFailureReason.INVALID_ACTION)
        }

        val task = taskDao.getTaskById(action.taskId)
            ?: return AgentExecutionResult.Failure(AgentFailureReason.TASK_NOT_FOUND)

        val updated = task.copy(isDone = action.isDone)
        taskDao.update(updated)
        return AgentExecutionResult.TaskMarked(updated.title, updated.isDone)
    }

    private fun setSortOrder(action: AgentAction.SetSortOrder): AgentExecutionResult {
        val order = if (action.order == SettingsManager.SORT_TITLE) {
            SettingsManager.SORT_TITLE
        } else {
            SettingsManager.SORT_DEADLINE
        }
        settingsManager.setSortOrder(order)
        return AgentExecutionResult.SortChanged(order)
    }

    private suspend fun shareTask(action: AgentAction.ShareTask): AgentExecutionResult {
        if (action.taskId <= 0) {
            return AgentExecutionResult.Failure(AgentFailureReason.INVALID_ACTION)
        }

        val task = taskDao.getTaskById(action.taskId)
            ?: return AgentExecutionResult.Failure(AgentFailureReason.TASK_NOT_FOUND)

        return AgentExecutionResult.ShareRequested(task)
    }
}
