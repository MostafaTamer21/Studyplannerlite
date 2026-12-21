package com.example.studyplannerlite.agent

import org.json.JSONObject
import java.util.Locale

object AgentActionParser {

    fun parse(raw: String): AgentResponse {
        val cleaned = clean(raw)
        return runCatching {
            val json = JSONObject(cleaned)
            val reply = json.optString("reply").ifBlank { json.optString("message") }
            val actionValue = json.opt("action")
            val actionObject = actionValue as? JSONObject
            val actionName = when (actionValue) {
                is JSONObject -> actionValue.optString("type")
                is String -> actionValue
                else -> ""
            }.uppercase(Locale.US)
            val data = actionObject ?: json

            AgentResponse(
                reply = reply.trim(),
                action = buildAction(actionName, data)
            )
        }.getOrElse {
            AgentResponse(reply = raw.trim(), action = AgentAction.None)
        }
    }

    private fun buildAction(name: String, data: JSONObject): AgentAction =
        when (name) {
            "ADD_TASK", "CREATE_TASK" -> AgentAction.AddTask(
                title = data.optString("title").trim(),
                description = data.optString("description").trim(),
                deadline = AgentDateParser.parse(data.optString("deadline"))
                    ?: AgentDateParser.startOfToday()
            )

            "UPDATE_TASK", "EDIT_TASK" -> AgentAction.UpdateTask(
                taskId = taskId(data),
                title = optionalText(data, "title"),
                description = optionalText(data, "description"),
                deadline = AgentDateParser.parse(data.optString("deadline"))
            )

            "DELETE_TASK", "REMOVE_TASK" -> AgentAction.DeleteTask(taskId(data))

            "MARK_DONE", "COMPLETE_TASK" -> AgentAction.MarkDone(
                taskId = taskId(data),
                isDone = data.optBoolean("isDone", true)
            )

            "SET_SORT_ORDER", "SORT_TASKS" -> AgentAction.SetSortOrder(
                order = data.optString("sortOrder")
                    .ifBlank { data.optString("order") }
                    .ifBlank { "deadline" }
                    .lowercase(Locale.US)
            )

            "SHARE_TASK" -> AgentAction.ShareTask(taskId(data))

            "LIST_TASKS" -> AgentAction.ListTasks

            else -> AgentAction.None
        }

    private fun taskId(data: JSONObject): Int =
        data.optInt("taskId", data.optInt("id", -1))

    private fun optionalText(data: JSONObject, key: String): String? =
        if (data.has(key)) data.optString(key).trim() else null

    private fun clean(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            text = text.removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .trim()
            if (text.endsWith("```")) {
                text = text.removeSuffix("```").trim()
            }
        }

        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        return if (start >= 0 && end > start) {
            text.substring(start, end + 1)
        } else {
            text
        }
    }
}
