package com.example.studyplannerlite.agent

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class ChatHistoryStore(private val preferences: SharedPreferences) {

    fun load(): List<ChatMessage> {
        val raw = preferences.getString(KEY_MESSAGES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val messages = mutableListOf<ChatMessage>()
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                messages.add(
                    ChatMessage(
                        role = item.optString("role"),
                        text = item.optString("text")
                    )
                )
            }
            messages
        }.getOrDefault(emptyList())
    }

    fun save(messages: List<ChatMessage>) {
        val array = JSONArray()
        messages.takeLast(MAX_MESSAGES).forEach { message ->
            array.put(
                JSONObject()
                    .put("role", message.role)
                    .put("text", message.text)
            )
        }
        preferences.edit().putString(KEY_MESSAGES, array.toString()).apply()
    }

    fun clear() {
        preferences.edit().remove(KEY_MESSAGES).apply()
    }

    companion object {
        const val PREFS_NAME = "agent_chat"

        private const val KEY_MESSAGES = "messages"
        private const val MAX_MESSAGES = 40
    }
}
