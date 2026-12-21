package com.example.studyplannerlite.agent

import android.content.SharedPreferences
import com.example.studyplannerlite.data.Task
import com.example.studyplannerlite.data.TaskDao
import com.example.studyplannerlite.settings.SettingsManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mock
import org.mockito.Mockito
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations

class AgentExecutorTest {

    @Mock
    lateinit var taskDao: TaskDao

    @Mock
    lateinit var preferences: SharedPreferences

    @Mock
    lateinit var editor: SharedPreferences.Editor

    private lateinit var settingsManager: SettingsManager
    private lateinit var executor: AgentExecutor
    private lateinit var mocks: AutoCloseable

    private val existingTask = Task(
        id = 7,
        title = "Old title",
        description = "Old description",
        deadline = 100L,
        isDone = false
    )

    @Before
    fun setUp() {
        mocks = MockitoAnnotations.openMocks(this)
        Mockito.`when`(preferences.edit()).thenReturn(editor)
        Mockito.`when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        settingsManager = SettingsManager(preferences)
        executor = AgentExecutor(taskDao, settingsManager) { 1_800_000_000_000L }
    }

    @After
    fun tearDown() {
        mocks.close()
    }

    @Test
    fun addTaskInsertsTask() = runBlocking {
        val result = executor.execute(
            AgentAction.AddTask("Math", "Chapter 4", 200L)
        )

        verify(taskDao).insert(
            Task(
                title = "Math",
                description = "Chapter 4",
                deadline = 200L
            )
        )
        assertTrue(result is AgentExecutionResult.TaskAdded)
    }

    @Test
    fun addTaskRejectsBlankTitle() = runBlocking {
        val result = executor.execute(
            AgentAction.AddTask("", "", 200L)
        )

        assertEquals(
            AgentExecutionResult.Failure(AgentFailureReason.TITLE_REQUIRED),
            result
        )
    }

    @Test
    fun updateTaskUpdatesExistingTask() = runBlocking {
        Mockito.`when`(taskDao.getTaskById(7)).thenReturn(existingTask)

        val result = executor.execute(
            AgentAction.UpdateTask(7, "New title", null, 200L)
        )

        verify(taskDao).update(existingTask.copy(title = "New title", deadline = 200L))
        assertTrue(result is AgentExecutionResult.TaskUpdated)
    }

    @Test
    fun markDoneUpdatesCompletion() = runBlocking {
        Mockito.`when`(taskDao.getTaskById(7)).thenReturn(existingTask)

        val result = executor.execute(AgentAction.MarkDone(7, true))

        verify(taskDao).update(existingTask.copy(isDone = true))
        assertTrue(result is AgentExecutionResult.TaskMarked)
        assertTrue((result as AgentExecutionResult.TaskMarked).isDone)
    }

    @Test
    fun deleteTaskDeletesExistingTask() = runBlocking {
        Mockito.`when`(taskDao.getTaskById(7)).thenReturn(existingTask)

        val result = executor.execute(AgentAction.DeleteTask(7))

        verify(taskDao).delete(existingTask)
        assertTrue(result is AgentExecutionResult.TaskDeleted)
    }

    @Test
    fun missingTaskReturnsFailure() = runBlocking {
        Mockito.`when`(taskDao.getTaskById(99)).thenReturn(null)

        val result = executor.execute(AgentAction.DeleteTask(99))

        assertEquals(
            AgentExecutionResult.Failure(AgentFailureReason.TASK_NOT_FOUND),
            result
        )
    }

    @Test
    fun setSortOrderPersistsTitleOrder() = runBlocking {
        val result = executor.execute(AgentAction.SetSortOrder("title"))

        verify(editor).putString("sort_order", SettingsManager.SORT_TITLE)
        verify(editor).apply()
        assertTrue(result is AgentExecutionResult.SortChanged)
    }

    @Test
    fun shareTaskReturnsSelectedTask() = runBlocking {
        Mockito.`when`(taskDao.getTaskById(7)).thenReturn(existingTask)

        val result = executor.execute(AgentAction.ShareTask(7))

        assertTrue(result is AgentExecutionResult.ShareRequested)
        assertEquals(existingTask, (result as AgentExecutionResult.ShareRequested).task)
    }
}
