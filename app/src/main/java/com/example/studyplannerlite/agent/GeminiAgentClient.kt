package com.example.studyplannerlite.agent

import com.example.studyplannerlite.BuildConfig
import com.example.studyplannerlite.data.Task
import com.example.studyplannerlite.util.DateUtils
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GeminiAgentClient(
    private val apiKey: String,
    private val model: String = BuildConfig.GEMINI_MODEL.ifBlank { DEFAULT_MODEL },
    private val client: OkHttpClient = OkHttpClient()
) {

    fun sendMessage(
        userMessage: String,
        tasks: List<Task>,
        history: List<ChatMessage>
    ): AgentResponse {
        if (apiKey.isBlank()) {
            throw IllegalStateException("Gemini API key is missing")
        }

        val url = "$BASE_URL/models/$model:generateContent"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("key", apiKey)
            .build()

        val body = buildRequestBody(userMessage, tasks, history)
        val request = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Gemini request failed with HTTP ${response.code}")
            }

            val modelText = extractText(responseText)
            if (modelText.isBlank()) {
                throw IOException("Gemini returned an empty response")
            }
            return AgentActionParser.parse(modelText)
        }
    }

    private fun buildRequestBody(
        userMessage: String,
        tasks: List<Task>,
        history: List<ChatMessage>
    ): JSONObject {
        val contents = JSONArray()

        history.takeLast(10).forEach { message ->
            val role = if (message.role == ChatMessage.ROLE_ASSISTANT) "model" else "user"
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", message.text))
                    )
            )
        }

        contents.put(
            JSONObject()
                .put("role", "user")
                .put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", userMessage))
                )
        )

        return JSONObject()
            .put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", buildSystemPrompt(tasks)))
                )
            )
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.2)
                    .put("responseMimeType", "application/json")
            )
    }

    private fun buildSystemPrompt(tasks: List<Task>): String {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val taskLines = if (tasks.isEmpty()) {
            "No tasks."
        } else {
            tasks.joinToString("\n") { task ->
                "- id=${task.id}, title=${task.title}, deadline=${DateUtils.formatDate(task.deadline)}, done=${task.isDone}, description=${task.description}"
            }
        }

        return """
            You are the Study Planner agent. You control an Android task manager.
            Today is $today.
            Current tasks:
            $taskLines

            Return only one JSON object and no markdown.
            Schema:
            {"reply":"short user-facing message","action":"ADD_TASK|UPDATE_TASK|DELETE_TASK|MARK_DONE|SET_SORT_ORDER|SHARE_TASK|LIST_TASKS|NONE","taskId":0,"title":"","description":"","deadline":"yyyy-MM-dd","isDone":false,"sortOrder":"deadline"}

            Rules:
            - Use ADD_TASK for new tasks and include title, description, and deadline.
            - Use UPDATE_TASK with taskId and only the fields that should change.
            - Use DELETE_TASK with taskId.
            - Use MARK_DONE with taskId and isDone.
            - Use SET_SORT_ORDER with sortOrder set to deadline or title.
            - Use SHARE_TASK with taskId.
            - Use LIST_TASKS when the user asks to see tasks.
            - Use NONE for normal conversation.
            - Never invent task ids. Use only ids from Current tasks.
            - Ask for clarification with NONE if the task is ambiguous.
            - Keep reply short and friendly.
        """.trimIndent()
    }

    private fun extractText(body: String): String {
        val candidates = JSONObject(body).optJSONArray("candidates") ?: return ""
        val parts = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: return ""

        val text = StringBuilder()
        for (index in 0 until parts.length()) {
            text.append(parts.optJSONObject(index)?.optString("text").orEmpty())
        }
        return text.toString().trim()
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-2.5-flash"

        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
