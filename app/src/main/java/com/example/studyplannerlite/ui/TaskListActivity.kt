package com.example.studyplannerlite.ui

import android.content.ActivityNotFoundException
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
        val settingsButton = findViewById<Button>(R.id.settingsButton)
        val openDashboardButton = findViewById<Button>(R.id.openDashboardButton)

        adapter = TaskAdapter(
            context = this,
            onDeleteClick = { task -> deleteTask(task) },
            onShareClick = { task -> ShareHelper.shareTask(this, task) },
            onDoneChange = { task, isDone -> updateDone(task, isDone) }
        )
        taskListView.adapter = adapter

        taskListView.setOnItemClickListener { _, _, position, _ ->
            val task = adapter.getItem(position)
            val intent = Intent(this, AddEditTaskActivity::class.java)
            intent.putExtra(AddEditTaskActivity.EXTRA_TASK_ID, task.id)
            startActivity(intent)
        }

        addTaskButton.setOnClickListener {
            openTaskEditor(AddEditTaskActivity.NEW_TASK_ID)
        }
        settingsButton.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            startActivity(intent)
        }
        openDashboardButton.setOnClickListener {
            openFlutterDashboard()
        }
    }

    override fun onResume() {
        super.onResume()
        loadTasks()
    }

    private fun openTaskEditor(taskId: Int) {
        val intent = Intent(this, AddEditTaskActivity::class.java)
        intent.putExtra(AddEditTaskActivity.EXTRA_TASK_ID, taskId)
        startActivity(intent)
    }

    private fun loadTasks() {
        lifecycleScope.launch(Dispatchers.IO) {
            val tasks = taskDao.getAllTasks()
            val sortedTasks = if (settingsManager.getSortOrder() == SettingsManager.SORT_TITLE) {
                tasks.sortedBy {task -> task.title.lowercase()}
            }
            else {
                tasks.sortedBy {task -> task.deadline}
            }
            withContext(Dispatchers.Main) {
                adapter.updateTasks(sortedTasks)
                if (sortedTasks.isEmpty()) {
                    emptyText.visibility = View.VISIBLE
                }
                else {
                    emptyText.visibility = View.GONE
                }
            }
        }
    }

    private fun deleteTask(task: Task) {
        lifecycleScope.launch(Dispatchers.IO) {
            taskDao.delete(task)
            withContext(Dispatchers.Main) {
                Toast.makeText(applicationContext, R.string.task_deleted, Toast.LENGTH_SHORT).show()
                loadTasks()
            }
        }
    }

    private fun updateDone(task: Task, isDone: Boolean) {
        lifecycleScope.launch(Dispatchers.IO) {
            val updatedTask = Task(
                id = task.id,
                title = task.title,
                description = task.description,
                deadline = task.deadline,
                isDone = isDone
            )
            taskDao.update(updatedTask)
            withContext(Dispatchers.Main) {
                loadTasks()
            }
        }
    }

    private fun openFlutterDashboard() {
        lifecycleScope.launch(Dispatchers.IO) {
            val tasks = taskDao.getAllTasks()
            val stats = calculateDashboardStats(tasks)
            withContext(Dispatchers.Main) {
                launchFlutterDashboard(stats)
            }
        }
    }

    private fun calculateDashboardStats(tasks: List<Task>): DashboardStats {
        val todayStart = startOfToday()
        val total = tasks.size
        val completed = tasks.count { it.isDone }
        val pending = total - completed
        val dueToday = tasks.count { !it.isDone && it.deadline == todayStart }
        val overdue = tasks.count { !it.isDone && it.deadline < todayStart }
        return DashboardStats(
            total = total,
            completed = completed,
            pending = pending,
            dueToday = dueToday,
            overdue = overdue
        )
    }

    private fun launchFlutterDashboard(stats: DashboardStats) {
        val launchIntent = packageManager.getLaunchIntentForPackage(FLUTTER_PACKAGE)
        if (launchIntent == null) {
            Toast.makeText(this, R.string.flutter_app_not_found, Toast.LENGTH_SHORT).show()
            return
        }

        launchIntent.putExtra(EXTRA_TOTAL_TASKS, stats.total)
        launchIntent.putExtra(EXTRA_COMPLETED_TASKS, stats.completed)
        launchIntent.putExtra(EXTRA_PENDING_TASKS, stats.pending)
        launchIntent.putExtra(EXTRA_DUE_TODAY_TASKS, stats.dueToday)
        launchIntent.putExtra(EXTRA_OVERDUE_TASKS, stats.overdue)

        try {
            startActivity(launchIntent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.flutter_app_not_found, Toast.LENGTH_SHORT).show()
        }
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private data class DashboardStats(
        val total: Int,
        val completed: Int,
        val pending: Int,
        val dueToday: Int,
        val overdue: Int
    )

    companion object {
        private const val FLUTTER_PACKAGE = "com.example.study_planner_flutter"
        private const val EXTRA_TOTAL_TASKS = "total_tasks"
        private const val EXTRA_COMPLETED_TASKS = "completed_tasks"
        private const val EXTRA_PENDING_TASKS = "pending_tasks"
        private const val EXTRA_DUE_TODAY_TASKS = "due_today_tasks"
        private const val EXTRA_OVERDUE_TASKS = "overdue_tasks"
    }
}
