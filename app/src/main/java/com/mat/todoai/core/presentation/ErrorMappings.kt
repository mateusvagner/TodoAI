package com.mat.todoai.core.presentation

import com.mat.todoai.R
import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.MAX_TITLE_LENGTH
import com.mat.todoai.core.domain.TodoError

fun TodoError.toUiText(): UiText = when (this) {
    TodoError.EMPTY_TITLE -> UiText.StringResource(R.string.error_title_empty)
    TodoError.TITLE_TOO_LONG -> UiText.StringResource(R.string.error_title_too_long, listOf(MAX_TITLE_LENGTH))
}

fun DataError.toUiText(): UiText = when (this) {
    DataError.Local.DISK_FULL -> UiText.StringResource(R.string.error_disk_full)
    DataError.Local.UNKNOWN -> UiText.StringResource(R.string.error_local_unknown)
    DataError.Network.NO_INTERNET -> UiText.StringResource(R.string.error_no_internet)
    DataError.Network.REQUEST_TIMEOUT -> UiText.StringResource(R.string.error_request_timeout)
    DataError.Network.UNAUTHORIZED -> UiText.StringResource(R.string.error_unauthorized)
    DataError.Network.RATE_LIMITED -> UiText.StringResource(R.string.error_rate_limited)
    DataError.Network.SERVER_ERROR -> UiText.StringResource(R.string.error_server)
    DataError.Network.UNKNOWN -> UiText.StringResource(R.string.error_unknown)
    DataError.Agent.NOT_CONFIGURED -> UiText.StringResource(R.string.error_agent_not_configured)
    DataError.Agent.STEP_LIMIT_REACHED -> UiText.StringResource(R.string.error_agent_step_limit)
    DataError.Agent.INVALID_RESPONSE -> UiText.StringResource(R.string.error_agent_invalid_response)
    DataError.Agent.UNKNOWN -> UiText.StringResource(R.string.error_unknown)
}
