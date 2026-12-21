package com.example.studyplannerlite.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studyplannerlite.R
import com.example.studyplannerlite.data.AppDatabase
import com.example.studyplannerlite.data.Task
import com.example.studyplannerlite.data.TaskDao
import com.example.studyplannerlite.settings.SettingsManager
import com.example.studyplannerlite.util.ShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class TaskListActivity : AppCompatActivity() {

    private lateinit var taskDao: TaskDao
    private lateinit var settingsManager: SettingsManager
    private lateinit var adapter: TaskAdapter
    private lateinit var taskListView: ListView
    private lateinit var emptyText: TextView
    private var currentTasks: List<Task> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_task_list)

        taskDao = AppDatabase.getInstance(this).taskDao()
        settingsManager = SettingsManager(
            getSharedPreferences(SettingsManager.PREFS_NAME, Context.MODE_PRIVATE)
        )

        taskListView = findViewById(R.id.taskListView)
        emptyText = findViewById(R.id.emptyText)
        val addTaskButton = findViewById<Button>(R.id.addTaskButton)
        val assistantButton = findViewById<Button>(R.id.assistantButton)
        val settingsButton = findViewById<Button>(R.id.settingsButton)
        val flutterDashboardButton = findViewById<Button>(R.id.flutterDashboardButton)

        adapter = TaskAdapter(
            context = this,
            onDeleteClick = ::deleteTask,
            onShareClick = { task -> ShareHelper.shareTask(this, task) },
            onDoneChange = ::updateDone
        )
        taskListView.adapter = adapter
        taskListView.setOnItemClickListener { _, _, position, _ ->
            openTask(adapter.getItem(position))
        }

        addTaskButton.setOnClickListener {
            openTaskEditor(AddEditTaskActivity.NEW_TASK_ID)
        }
        assistantButton.setOnClickListener {
            startActivity(Intent(this, AgentActivity::class.java))
        }
        settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        flutterDashboardButton.setOnClickListener {
            openFlutterDashboard()
        }
    }

    override fun onResume() {
        super.onResume()
        loadTasks()
    }

    private fun loadTasks() {
        lifecycleScope.launch {
            val tasks = withContext(Dispatchers.IO) {
                taskDao.getAllTasks()
            }
            val sortedTasks = if (settingsManager.getSortOrder() == SettingsManager.SORT_TITLE) {
                tasks.sortedBy { it.title.lowercase() }
            } else {
                tasks.sortedBy { it.deadline }
            }
            currentTasks = sortedTasks
            adapter.updateTasks(sortedTasks)
            emptyText.visibility = if (sortedTasks.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun openTask(task: Task) {
        openTaskEditor(task.id)
    }

    private fun openTaskEditor(taskId: Int) {
        startActivity(
            Intent(this, AddEditTaskActivity::class.java)
                .putExtra(AddEditTaskActivity.EXTRA_TASK_ID, taskId)
        )
    }

    private fun deleteTask(task: Task) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                taskDao.delete(task)
            }
            Toast.makeText(this@TaskListActivity, R.string.task_deleted, Toast.LENGTH_SHORT).show()
            loadTasks()
        }
    }

    private fun updateDone(task: Task, isDone: Boolean) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                taskDao.update(task.copy(isDone = isDone))
            }
            loadTasks()
        }
    }

    private fun openFlutterDashboard() {
        lifecycleScope.launch {
            val tasks = withContext(Dispatchers.IO) {
                taskDao.getAllTasks()
            }
            val todayStart = startOfToday()
            val tomorrowStart = todayStart + DAY_MILLIS
            val total = tasks.size
            val completed = tasks.count { it.isDone }
            val pending = total - completed
            val dueToday = tasks.count { !it.isDone && it.deadline in todayStart until tomorrowStart }
            val overdue = tasks.count { !it.isDone && it.deadline < todayStart }

            val launchIntent = packageManager.getLaunchIntentForPackage(FLUTTER_PACKAGE)
                ?: Intent(Intent.ACTION_MAIN).setClassName(FLUTTER_PACKAGE, FLUTTER_ACTIVITY)

            launchIntent.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(EXTRA_TOTAL_TASKS, total)
                putExtra(EXTRA_COMPLETED_TASKS, completed)
                putExtra(EXTRA_PENDING_TASKS, pending)
                putExtra(EXTRA_DUE_TODAY_TASKS, dueToday)
                putExtra(EXTRA_OVERDUE_TASKS, overdue)
            }

            try {
                startActivity(launchIntent)
            } catch (e: Exception) {
                Toast.makeText(
                    this@TaskListActivity,
                    R.string.flutter_app_not_found,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    companion object {
        private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
        private const val FLUTTER_PACKAGE = "com.example.study_planner_flutter"
        private const val FLUTTER_ACTIVITY = "com.example.study_planner_flutter.MainActivity"
        private const val EXTRA_TOTAL_TASKS = "total_tasks"
        private const val EXTRA_COMPLETED_TASKS = "completed_tasks"
        private const val EXTRA_PENDING_TASKS = "pending_tasks"
        private const val EXTRA_DUE_TODAY_TASKS = "due_today_tasks"
        private const val EXTRA_OVERDUE_TASKS = "overdue_tasks"
    }
}
