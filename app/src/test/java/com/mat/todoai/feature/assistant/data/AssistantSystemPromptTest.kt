package com.mat.todoai.feature.assistant.data

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class AssistantSystemPromptTest {
    // 2026-10-16 is a Friday.
    private val clock = Clock.fixed(Instant.parse("2026-10-16T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun `the prompt carries today's date and weekday`() {
        val prompt = assistantSystemPrompt(clock)

        assertThat(prompt).contains("Today is 2026-10-16 (Friday)")
    }

    @Test
    fun `phase 1 names no tool, because none is registered`() {
        val prompt = assistantSystemPrompt(clock)

        assertThat(prompt).contains("not connected")
        assertThat(prompt).contains("same language as the user's latest message")
        assertThat(prompt).doesNotContain("add_todo")
        assertThat(prompt).doesNotContain("search_todos")
        assertThat(prompt).doesNotContain("todo_stats")
    }
}
