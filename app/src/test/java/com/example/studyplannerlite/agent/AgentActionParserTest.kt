package com.example.studyplannerlite.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentActionParserTest {

    @Test
    fun parsesAddTaskJson() {
        val response = AgentActionParser.parse(
            """{"reply":"Added","action":"ADD_TASK","title":"Math","description":"Chapter 4","deadline":"2026-12-10"}"""
        )

        assertEquals("Added", response.reply)
        val action = response.action as AgentAction.AddTask
        assertEquals("Math", action.title)
        assertEquals("Chapter 4", action.description)
        assertEquals(AgentDateParser.parse("2026-12-10"), action.deadline)
    }

    @Test
    fun parsesNestedDeleteAction() {
        val response = AgentActionParser.parse(
            """{"reply":"Deleted","action":{"type":"DELETE_TASK","taskId":4}}"""
        )

        assertEquals("Deleted", response.reply)
        assertEquals(AgentAction.DeleteTask(4), response.action)
    }

    @Test
    fun parsesFencedJson() {
        val response = AgentActionParser.parse(
            """```json
                {"reply":"Added","action":"ADD_TASK","title":"Physics","deadline":"2026-12-11"}
            ```"""
        )

        val action = response.action as AgentAction.AddTask
        assertEquals("Physics", action.title)
    }

    @Test
    fun markDoneDefaultsToTrue() {
        val response = AgentActionParser.parse(
            """{"reply":"Done","action":"MARK_DONE","taskId":7}"""
        )

        assertEquals(AgentAction.MarkDone(7, true), response.action)
    }

    @Test
    fun parsesSortOrder() {
        val response = AgentActionParser.parse(
            """{"reply":"Sorted","action":"SET_SORT_ORDER","sortOrder":"title"}"""
        )

        assertEquals(AgentAction.SetSortOrder("title"), response.action)
    }

    @Test
    fun invalidJsonReturnsNoneAndRawReply() {
        val response = AgentActionParser.parse("I can help with that.")

        assertEquals("I can help with that.", response.reply)
        assertTrue(response.action is AgentAction.None)
    }
}
