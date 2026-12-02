package com.mat.todoai.feature.assistant.presentation

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.mat.todoai.MainDispatcherRule
import com.mat.todoai.R
import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.presentation.UiText
import com.mat.todoai.feature.assistant.FakeTodoAssistant
import com.mat.todoai.feature.assistant.domain.ChatTurn
import com.mat.todoai.feature.assistant.domain.MessageError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class AssistantViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val assistant = FakeTodoAssistant()
    private val viewModel = AssistantViewModel(assistant)

    private fun send(text: String) {
        viewModel.onAction(AssistantAction.OnInputChange(text))
        viewModel.onAction(AssistantAction.OnSendClick)
    }

    @Test
    fun `a send appends the user message, then the reply`() {
        send("Hello")

        assertThat(viewModel.state.value.messages).isEqualTo(
            listOf(
                ChatMessageUi(0, isFromUser = true, text = "Hello"),
                ChatMessageUi(1, isFromUser = false, text = "Done"),
            ),
        )
        assertThat(viewModel.state.value.input).isEqualTo("")
        assertThat(viewModel.state.value.isThinking).isEqualTo(false)
    }

    @Test
    fun `a failed reply sends a snackbar, keeps only the user message and stops thinking`() = runTest {
        val failing = AssistantViewModel(FakeTodoAssistant(result = Result.Error(DataError.Network.NO_INTERNET)))

        failing.events.test {
            failing.onAction(AssistantAction.OnInputChange("What is due today?"))
            failing.onAction(AssistantAction.OnSendClick)

            assertThat(awaitItem()).isEqualTo(
                AssistantEvent.ShowSnackbar(UiText.StringResource(R.string.error_no_internet)),
            )
        }
        assertThat(failing.state.value.isThinking).isEqualTo(false)
        assertThat(failing.state.value.messages.map { it.text }).containsExactly("What is due today?")
    }

    @Test
    fun `a blank message is rejected and nothing is sent`() {
        viewModel.onAction(AssistantAction.OnInputChange("   "))
        viewModel.onAction(AssistantAction.OnSendClick)

        assertThat(viewModel.state.value.inputError).isEqualTo(MessageError.EMPTY.toUiText())
        assertThat(assistant.conversations).isEmpty()
        assertThat(viewModel.state.value.messages).isEmpty()
    }

    @Test
    fun `a send while the assistant is thinking is ignored`() {
        assistant.gate = CompletableDeferred()
        send("first")

        send("second")

        assertThat(assistant.conversations).hasSize(1)
        assertThat(viewModel.state.value.isThinking).isEqualTo(true)

        assistant.gate!!.complete(Unit)
        assertThat(viewModel.state.value.messages.map { it.text }).containsExactly("first", "Done")
    }

    @Test
    fun `the first message is given to the assistant exactly once`() {
        send("Hello")

        assertThat(assistant.conversations.single()).isEqualTo(
            listOf(ChatTurn(ChatTurn.Role.User, "Hello")),
        )
    }

    @Test
    fun `the transcript given to the assistant contains the earlier turns`() {
        send("My name is Sam")
        send("What is my name?")

        assertThat(assistant.conversations.last()).isEqualTo(
            listOf(
                ChatTurn(ChatTurn.Role.User, "My name is Sam"),
                ChatTurn(ChatTurn.Role.Assistant, "Done"),
                ChatTurn(ChatTurn.Role.User, "What is my name?"),
            ),
        )
    }

    @Test
    fun `clear cancels the reply in flight and empties the transcript`() {
        assistant.gate = CompletableDeferred()
        send("Hello")

        viewModel.onAction(AssistantAction.OnClearClick)
        assistant.gate!!.complete(Unit)

        assertThat(assistant.cancelledCount).isEqualTo(1)
        assertThat(viewModel.state.value.messages).isEmpty()
        assertThat(viewModel.state.value.isThinking).isEqualTo(false)
    }
}
