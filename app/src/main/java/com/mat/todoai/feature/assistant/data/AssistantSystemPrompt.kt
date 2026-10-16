package com.mat.todoai.feature.assistant.data

import java.time.Clock
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * Phase 1: no tools are registered, so the assistant must say it cannot read or change the list.
 * Rebuilt on every request because it contains today's date.
 */
internal fun assistantSystemPrompt(clock: Clock): String {
    val today = ZonedDateTime.now(clock).toLocalDate()
    return """
        You are the assistant inside a to-do app.

        The tools that read and change the user's todo list are not connected yet. You cannot see or change the user's todos.
        If the user asks about their list or asks you to add a todo, say plainly that you cannot do that yet. Never claim a todo was added, and never invent todos.

        Today is $today (${today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}), time zone ${clock.zone}.

        Reply briefly, in plain text with no markdown.
        Always reply in the same language as the user's latest message, even if the time zone or the app suggests another language.
    """.trimIndent()
}
