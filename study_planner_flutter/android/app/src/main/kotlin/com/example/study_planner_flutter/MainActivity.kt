package com.example.study_planner_flutter

import android.content.Intent
import android.os.Bundle
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {

    private val stats = mutableMapOf<String, Int>()
    private var methodChannel: MethodChannel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readStatsFromIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readStatsFromIntent(intent)
        methodChannel?.invokeMethod("statsChanged", null)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        methodChannel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL).also { channel ->
            channel.setMethodCallHandler { call, result ->
                if (call.method == "getStats") {
                    result.success(stats.toMap())
                } else {
                    result.notImplemented()
                }
            }
        }
    }

    private fun readStatsFromIntent(intent: Intent) {
        stats["total_tasks"] = intent.getIntExtra("total_tasks", 0)
        stats["completed_tasks"] = intent.getIntExtra("completed_tasks", 0)
        stats["pending_tasks"] = intent.getIntExtra("pending_tasks", 0)
        stats["due_today_tasks"] = intent.getIntExtra("due_today_tasks", 0)
        stats["overdue_tasks"] = intent.getIntExtra("overdue_tasks", 0)
    }

    companion object {
        private const val CHANNEL = "study_planner/stats"
    }
}
