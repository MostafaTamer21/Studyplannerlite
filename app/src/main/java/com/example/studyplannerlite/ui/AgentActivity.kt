package com.example.studyplannerlite.ui

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studyplannerlite.BuildConfig
import com.example.studyplannerlite.R
import com.example.studyplannerlite.agent.AgentExecutionResult
import com.example.studyplannerlite.agent.AgentExecutor
import com.example.studyplannerlite.agent.AgentFailureReason
import com.example.studyplannerlite.agent.ChatHistoryStore
import com.example.studyplannerlite.agent.ChatMessage
import com.example.studyplannerlite.agent.GeminiAgentClient
import com.example.studyplannerlite.data.AppDatabase
import com.example.studyplannerlite.data.Task
import com.example.studyplannerlite.data.TaskDao
import com.example.studyplannerlite.settings.SettingsManager
import com.example.studyplannerlite.util.DateUtils
import com.example.studyplannerlite.util.ShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AgentActivity : AppCompatActivity() {

    private lateinit var taskDao: TaskDao
    private lateinit var executor: AgentExecutor
    private lateinit var historyStore: ChatHistoryStore
    private lateinit var agentClient: GeminiAgentClient
    private lateinit var chatScroll: ScrollView
    private lateinit var chatContainer: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var messageEditText: EditText
    private lateinit var sendButton: Button

    private val messages = mutableListOf<ChatMessage>()
    private var isSending = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_agent)

        taskDao = AppDatabase.getInstance(this).taskDao()
        val settingsManager = SettingsManager(
            getSharedPreferences(SettingsManager.PREFS_NAME, Context.MODE_PRIVATE)
        )
        executor = AgentExecutor(taskDao, settingsManager)
        historyStore = ChatHistoryStore(
            getSharedPreferences(ChatHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        )
        agentClient = GeminiAgentClient(
            apiKey = BuildConfig.GEMINI_API_KEY,
            model = BuildConfig.GEMINI_MODEL.ifBlank { GeminiAgentClient.DEFAULT_MODEL }
        )

        chatScroll = findViewById(R.id.chatScroll)
        chatContainer = findViewById(R.id.chatContainer)
        statusText = findViewById(R.id.statusText)
        messageEditText = findViewById(R.id.messageEditText)
        sendButton = findViewById(R.id.sendButton)
        val backButton = findViewById<Button>(R.id.backButton)
        val clearChatButton = findViewById<Button>(R.id.clearChatButton)

        messages.addAll(historyStore.load())
        if (messages.isEmpty()) {
            messages.add(
                ChatMessage(
                    role = ChatMessage.ROLE_ASSISTANT,
                    text = getString(R.string.assistant_welcome)
                )
            )
            historyStore.save(messages)
        }
        messages.forEach(::renderMessage)

        backButton.setOnClickListener { finish() }
        clearChatButton.setOnClickListener { clearChat() }
        sendButton.setOnClickListener { sendMessage() }
        messageEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else {
                false
            }
        }
    }

    private fun sendMessage() {
        if (isSending) return

        val text = messageEditText.text.toString().trim()
        if (text.isEmpty()) return

        if (BuildConfig.GEMINI_API_KEY.isBlank()) {
            addMessage(
                ChatMessage(
                    role = ChatMessage.ROLE_ASSISTANT,
                    text = getString(R.string.agent_missing_key)
                )
            )
            return
        }

        isSending = true
        sendButton.isEnabled = false
        messageEditText.setText("")
        addMessage(ChatMessage(role = ChatMessage.ROLE_USER, text = text))
        statusText.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val tasks = withContext(Dispatchers.IO) {
                    taskDao.getAllTasks()
                }
                val history = messages.dropLast(1)
                val response = withContext(Dispatchers.IO) {
                    agentClient.sendMessage(text, tasks, history)
                }
                val result = executor.execute(response.action)
                val finalMessage = when (result) {
                    is AgentExecutionResult.Failure -> resultMessage(result)
                    else -> response.reply.ifBlank { resultMessage(result) }
                }

                addMessage(
                    ChatMessage(
                        role = ChatMessage.ROLE_ASSISTANT,
                        text = finalMessage
                    )
                )

                if (result is AgentExecutionResult.ShareRequested) {
                    ShareHelper.shareTask(this@AgentActivity, result.task)
                }
            } catch (error: Exception) {
                addMessage(
                    ChatMessage(
                        role = ChatMessage.ROLE_ASSISTANT,
                        text = getString(
                            R.string.agent_error,
                            error.message ?: getString(R.string.agent_unknown_error)
                        )
                    )
                )
            } finally {
                statusText.visibility = View.GONE
                sendButton.isEnabled = true
                isSending = false
            }
        }
    }

    private fun clearChat() {
        messages.clear()
        chatContainer.removeAllViews()
        historyStore.clear()

        val welcome = ChatMessage(
            role = ChatMessage.ROLE_ASSISTANT,
            text = getString(R.string.assistant_welcome)
        )
        messages.add(welcome)
        historyStore.save(messages)
        renderMessage(welcome)
    }

    private fun addMessage(message: ChatMessage) {
        messages.add(message)
        historyStore.save(messages)
        renderMessage(message)
    }

    private fun renderMessage(message: ChatMessage) {
        val textView = TextView(this).apply {
            text = if (message.role == ChatMessage.ROLE_USER) {
                getString(R.string.agent_you, message.text)
            } else {
                getString(R.string.agent_assistant, message.text)
            }
            textSize = 16f
            setTextIsSelectable(true)
            setPadding(0, dp(8), 0, dp(8))
        }
        chatContainer.addView(textView)
        chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun resultMessage(result: AgentExecutionResult): String =
        when (result) {
            is AgentExecutionResult.TaskAdded ->
                getString(R.string.agent_task_added, result.title)

            is AgentExecutionResult.TaskUpdated ->
                getString(R.string.agent_task_updated, result.title)

            is AgentExecutionResult.TaskDeleted ->
                getString(R.string.agent_task_deleted, result.title)

            is AgentExecutionResult.TaskMarked -> getString(
                if (result.isDone) {
                    R.string.agent_task_marked_done
                } else {
                    R.string.agent_task_marked_pending
                },
                result.title
            )

            is AgentExecutionResult.SortChanged ->
                getString(R.string.agent_sort_changed, sortLabel(result.order))

            is AgentExecutionResult.ShareRequested ->
                getString(R.string.agent_share_requested, result.task.title)

            is AgentExecutionResult.TaskList -> formatTaskList(result.tasks)

            is AgentExecutionResult.Failure -> failureMessage(result.reason)

            AgentExecutionResult.NoAction ->
                getString(R.string.agent_unknown_action)
        }

    private fun failureMessage(reason: AgentFailureReason): String =
        when (reason) {
            AgentFailureReason.TASK_NOT_FOUND -> getString(R.string.agent_task_not_found)
            AgentFailureReason.TITLE_REQUIRED -> getString(R.string.agent_title_required)
            AgentFailureReason.INVALID_ACTION -> getString(R.string.agent_invalid_action)
            AgentFailureReason.UNKNOWN -> getString(R.string.agent_unknown_action)
        }

    private fun formatTaskList(tasks: List<Task>): String {
        if (tasks.isEmpty()) return getString(R.string.agent_no_tasks)

        return tasks.joinToString("\n") { task ->
            getString(
                R.string.agent_task_list_item,
                task.id,
                task.title,
                DateUtils.formatDate(task.deadline),
                getString(
                    if (task.isDone) R.string.status_done else R.string.status_pending
                )
            )
        }
    }

    private fun sortLabel(order: String): String =
        getString(
            if (order == SettingsManager.SORT_TITLE) {
                R.string.sort_by_title
            } else {
                R.string.sort_by_deadline
            }
        )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
