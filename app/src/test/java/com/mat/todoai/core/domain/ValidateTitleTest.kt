package com.mat.todoai.core.domain

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.Test

class ValidateTitleTest {

    @Test
    fun `a blank title is empty`() {
        assertThat(validateTitle("   ")).isEqualTo(Result.Error(TodoError.EMPTY_TITLE))
    }

    @Test
    fun `a title at the limit is valid`() {
        assertThat(validateTitle("x".repeat(MAX_TITLE_LENGTH))).isEqualTo(Result.Success(Unit))
    }

    @Test
    fun `a title over the limit after trimming is too long`() {
        assertThat(validateTitle("  " + "x".repeat(MAX_TITLE_LENGTH + 1) + "  "))
            .isEqualTo(Result.Error(TodoError.TITLE_TOO_LONG))
    }
}
