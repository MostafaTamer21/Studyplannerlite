package com.example.studyplannerlite.agent

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object AgentDateParser {

    private const val DATE_PATTERN = "yyyy-MM-dd"
    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    fun parse(value: String?, now: Long = System.currentTimeMillis()): Long? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null

        return when (text.lowercase(Locale.US)) {
            "today" -> startOfToday(now)
            "tomorrow" -> startOfToday(now) + DAY_MILLIS
            else -> parseExact(text)
        }
    }

    fun startOfToday(now: Long = System.currentTimeMillis()): Long =
        Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun parseExact(text: String): Long? {
        val datePart = if (text.length >= 10) text.substring(0, 10) else text
        return runCatching {
            SimpleDateFormat(DATE_PATTERN, Locale.US).apply {
                isLenient = false
            }.parse(datePart)?.time
        }.getOrNull()
    }
}
