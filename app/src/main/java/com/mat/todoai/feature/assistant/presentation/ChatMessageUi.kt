package com.mat.todoai.feature.assistant.presentation

import com.mat.todoai.feature.assistant.domain.ChatTurn

data class ChatMessageUi(val id: Long, val isFromUser: Boolean, val text: String)

fun ChatMessageUi.toChatTurn() =
    ChatTurn(if (isFromUser) ChatTurn.Role.User else ChatTurn.Role.Assistant, text)
