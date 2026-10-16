package com.mat.todoai.feature.assistant.data

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.endsWith
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.mat.todoai.feature.assistant.domain.ChatTurn
import org.junit.Test

class AgentInputTest {

    @Test
    fun `a single turn is passed through unchanged`() {
        val input = listOf(ChatTurn(ChatTurn.Role.User, "What can you do?")).toAgentInput()

        assertThat(input).isEqualTo("What can you do?")
    }

    @Test
    fun `earlier turns are listed before the new message`() {
        val input = listOf(
            ChatTurn(ChatTurn.Role.User, "My name is Sam"),
            ChatTurn(ChatTurn.Role.Assistant, "Nice to meet you, Sam."),
            ChatTurn(ChatTurn.Role.User, "What is my name?"),
        ).toAgentInput()

        assertThat(input).contains("User: My name is Sam\n")
        assertThat(input).contains("Assistant: Nice to meet you, Sam.\n")
        assertThat(input).endsWith("The user's new message: What is my name?")
    }

    @Test
    fun `only the last 20 earlier turns are kept`() {
        // 30 earlier turns m0..m29, then the new message.
        val turns = (0 until 30).map { ChatTurn(ChatTurn.Role.User, "m$it") } +
            ChatTurn(ChatTurn.Role.User, "now")

        val input = turns.toAgentInput()

        assertThat(input).contains("User: m10\n")
        assertThat(input).contains("User: m29\n")
        assertThat(input).doesNotContain("User: m9\n")
    }

    @Test
    fun `a conversation that ends with the assistant is rejected`() {
        assertFailure {
            listOf(
                ChatTurn(ChatTurn.Role.User, "Hi"),
                ChatTurn(ChatTurn.Role.Assistant, "Hello"),
            ).toAgentInput()
        }.isInstanceOf(IllegalArgumentException::class)
    }

    @Test
    fun `an empty conversation is rejected`() {
        assertFailure { emptyList<ChatTurn>().toAgentInput() }.isInstanceOf(IllegalArgumentException::class)
    }
}
