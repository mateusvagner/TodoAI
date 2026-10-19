package com.mat.todoai.feature.assistant.data

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import com.mat.todoai.feature.todo.FakeTodoLocalDataSource
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class AssistantSystemPromptTest {
    // 2026-10-16 is a Friday.
    private val clock = Clock.fixed(Instant.parse("2026-10-16T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun `the prompt carries today's date and weekday`() {
        assertThat(assistantSystemPrompt(clock)).contains("Today is 2026-10-16 (Friday)")
    }

    @Test
    fun `the prompt names every tool the assistant gets`() {
        val prompt = assistantSystemPrompt(clock)

        // The same five tools AssistantModule.assistantToolSet() provides.
        val fake = FakeTodoLocalDataSource()
        val names = listOf(
            AddTodoTool(fake),
            SearchTodosTool(fake),
            TodoStatsTool(fake, clock),
            CompleteTodoTool(fake),
            DeleteTodoTool(fake),
        ).map { it.name }
        assertThat(names.toSet()).isEqualTo(setOf("add_todo", "search_todos", "todo_stats", "complete_todo", "delete_todo"))
        names.forEach { assertThat(prompt).contains(it) }
    }

    @Test
    fun `the prompt tells the model to finish a change in the same reply`() {
        assertThat(assistantSystemPrompt(clock)).contains("Never say what you will do and then stop")
    }

    @Test
    fun `the prompt keeps the language rule`() {
        assertThat(assistantSystemPrompt(clock)).contains("write every reply in the language of the user's latest message")
    }
}
