package com.mat.todoai.feature.assistant.domain

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.mat.todoai.core.domain.Result
import org.junit.Test

class MessageErrorTest {

    @Test
    fun `a blank message is empty`() {
        assertThat(validateMessage("  ")).isEqualTo(Result.Error(MessageError.EMPTY))
    }

    @Test
    fun `a message over the limit is too long`() {
        assertThat(validateMessage("x".repeat(MAX_MESSAGE_LENGTH + 1)))
            .isEqualTo(Result.Error(MessageError.TOO_LONG))
    }

    @Test
    fun `a message at the limit is valid`() {
        assertThat(validateMessage("x".repeat(MAX_MESSAGE_LENGTH))).isEqualTo(Result.Success(Unit))
    }
}
