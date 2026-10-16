package com.mat.todoai.feature.assistant.domain

data class ChatTurn(val role: Role, val text: String) {
    enum class Role { User, Assistant }
}
