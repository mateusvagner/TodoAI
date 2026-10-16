package com.mat.todoai.core.domain

sealed interface DataError : Error {
    enum class Local : DataError {
        DISK_FULL,
        UNKNOWN,
    }

    enum class Network : DataError {
        NO_INTERNET,
        REQUEST_TIMEOUT,
        UNAUTHORIZED,       // missing or invalid API key
        RATE_LIMITED,
        SERVER_ERROR,       // provider 5xx / overloaded
        UNKNOWN,
    }

    enum class Agent : DataError {
        NOT_CONFIGURED,     // this build has no AI gateway settings (release builds, or local.properties not filled in)
        STEP_LIMIT_REACHED, // the agent hit its max iterations before finishing
        INVALID_RESPONSE,   // the model's output couldn't be used
        UNKNOWN,
    }
}
