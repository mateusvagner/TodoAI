---
name: android-error-handling
description: |
  Generic Result wrapper, error types, and extension helpers for the TodoAI Android app — Result<T, E>, DataError (local, network and agent failures), EmptyResult, map, onSuccess, onFailure, validation errors, exception-to-error mapping for Room and Koog, and UiText mapping. Use this skill whenever defining error types, creating a Result wrapper, handling success/failure flows, validating user input, mapping exceptions from Room or the AI agent call, mapping errors to UI strings, or working with typed errors anywhere in the app. Trigger on phrases like "Result wrapper", "error handling", "DataError", "onSuccess", "onFailure", "EmptyResult", "map result", "error type", "validation error", "network error", "agent failed", "toDataError", or "typed errors".
---

# TodoAI — Error Handling

## Project Context

TodoAI has no backend of its own. Things fail in four places:

- **The local database.** Room can fail on disk problems or a bad query.
- **The LLM call.** The Koog agent talks to an AI provider over HTTP: no internet, timeouts, bad or missing API key, rate limits, provider outages.
- **The agent run.** The agent can stop before finishing (step limit reached) or produce output we can't use.
- **User input.** The todo title can be empty or too long. A chat message can be empty.

That gives this error model:

- `DataError.Local` for Room failures.
- `DataError.Network` for transport and provider failures.
- `DataError.Agent` for agent-run failures and a build with no AI configured.
- Feature-specific error enums (`TodoError`, `MessageError`) for domain validation.

Placement (see the **android-module-structure** skill):

- `Result`, `Error`, `EmptyResult`, `DataError`, and the helpers (`map`, `onSuccess`, `onFailure`, `asEmptyResult`) live in **`core.domain`**. So do `TodoError` and `validateTitle`, because the Add screen and the assistant's tool both validate titles.
- Feature-specific errors used by one feature (e.g. `MessageError`) live in **`feature.<name>.domain`**.
- Exception → `DataError` mapping lives in **`feature.<name>.data`**, next to the Room or Koog code that throws.

---

## Result Wrapper (`core.domain`)

A generic, typed Result that works across all layers: data, domain, presentation, validation, anywhere a function can succeed or fail with a typed error.

```kotlin
// core.domain.Result.kt
interface Error

sealed interface Result<out D, out E : Error> {
    data class Success<out D>(val data: D) : Result<D, Nothing>
    data class Error<out E : com.mat.todoai.core.domain.Error>(val error: E) : Result<Nothing, E>
}

typealias EmptyResult<E> = Result<Unit, E>
```

The fully qualified `com.mat.todoai.core.domain.Error` is needed because inside the interface body `Error` means the nested class.

---

## Extension Helpers (`core.domain`)

These live alongside the `Result` definition:

```kotlin
inline fun <T, E : Error, R> Result<T, E>.map(map: (T) -> R): Result<R, E> =
    when (this) {
        is Result.Error -> Result.Error(error)
        is Result.Success -> Result.Success(map(this.data))
    }

inline fun <T, E : Error> Result<T, E>.onSuccess(action: (T) -> Unit): Result<T, E> =
    when (this) {
        is Result.Error -> this
        is Result.Success -> { action(this.data); this }
    }

inline fun <T, E : Error> Result<T, E>.onFailure(action: (E) -> Unit): Result<T, E> =
    when (this) {
        is Result.Error -> { action(error); this }
        is Result.Success -> this
    }

fun <T, E : Error> Result<T, E>.asEmptyResult(): EmptyResult<E> = map { }
```

All helpers return `Result` so they chain. Because they're `inline`, their lambdas can call suspend functions and `return` from the enclosing function:

```kotlin
validateTitle(title).onFailure { error ->
    _state.update { it.copy(titleError = error.toUiText()) }
    return                                   // returns from the enclosing function
}

todos.addTodo(title, dueDate)
    .onSuccess { _events.send(AddTodoEvent.ShowSnackbar(UiText.StringResource(R.string.todo_added))) }   // suspend call
    .onFailure { error -> _events.send(AddTodoEvent.ShowSnackbar(error.toUiText())) }
```

---

## Shared Error Types (`core.domain`)

### DataError

```kotlin
// core.domain.DataError.kt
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
```

`DataError.Local.NOT_FOUND` isn't there because nothing looks a todo up by id and expects it to exist. Add it when something does.

### Validation errors

Errors a feature defines implement `Error`.

**Import `com.mat.todoai.core.domain.Error` explicitly** outside `core.domain`. Without the import, `Error` resolves to Kotlin's default-imported `kotlin.Error` (`java.lang.Error`), and `enum class MessageError : Error` fails to compile.

```kotlin
// core.domain.TodoError.kt (shared: the Add screen and the assistant both validate titles)
enum class TodoError : Error {
    EMPTY_TITLE,
    TITLE_TOO_LONG,
}

const val MAX_TITLE_LENGTH = 200

fun validateTitle(title: String): EmptyResult<TodoError> = when {
    title.isBlank() -> Result.Error(TodoError.EMPTY_TITLE)
    title.trim().length > MAX_TITLE_LENGTH -> Result.Error(TodoError.TITLE_TOO_LONG)
    else -> Result.Success(Unit)
}

// feature.assistant.domain.MessageError.kt
import com.mat.todoai.core.domain.EmptyResult
import com.mat.todoai.core.domain.Error
import com.mat.todoai.core.domain.Result

enum class MessageError : Error { EMPTY, TOO_LONG }

const val MAX_MESSAGE_LENGTH = 1000

fun validateMessage(message: String): EmptyResult<MessageError> = when {
    message.isBlank() -> Result.Error(MessageError.EMPTY)
    message.length > MAX_MESSAGE_LENGTH -> Result.Error(MessageError.TOO_LONG)
    else -> Result.Success(Unit)
}
```

Multiple validation errors at once aren't supported. Always return a single error per `Result`. Whether a due date in the past is allowed is an open decision (CLAUDE.md): until it's decided there is no date validation.

---

## Exception Handling Philosophy

Never throw exceptions for expected failures. Always return `Result.Error`. Catch exceptions in the layer responsible for them:

| Exception origin | Catch in | Example |
|---|---|---|
| Room | `feature.todo.data` | any `Exception` from a DAO call → `DataError.Local.UNKNOWN` (the `localCall` helper in **android-data-layer**) |
| LLM call (Koog executor / HTTP client) | `feature.assistant.data` | `UnknownHostException` → `DataError.Network.NO_INTERNET` |
| Agent run | `feature.assistant.data` | step limit hit → `DataError.Agent.STEP_LIMIT_REACHED` |
| Business logic | `core.domain` / `feature.<name>.domain` | blank title → `Result.Error(TodoError.EMPTY_TITLE)` |
| Presentation | `feature.<name>.presentation` (rare) | catch and map to `Result.Error` at that layer |

The layer that owns the exception catches it and converts it to a typed `Result.Error`. Upper layers never see raw exceptions for expected failures, and nothing outside `data` ever sees a Koog or Room type.

**A tool that can't do what the model asked is not an app error.** If the model calls `add_todo` with a date that isn't `yyyy-MM-dd`, or an empty title, the tool **returns a short message saying what is wrong** as its result, and the model corrects itself on its next step. A storage failure (the database is broken) also comes back as a result string ("not added, tell the user"), because Koog may report an exception thrown from a tool to the model as a failed call instead of failing the run (unverified: the first assistant spike checks it). Don't depend on a thrown tool exception reaching the mapper below. See **koog-agents**.

### Mapping exceptions to `DataError`

Keep one mapper next to the agent implementation. Walk the cause chain, because Koog may wrap the underlying exception. The Koog types are listed in **koog-agents**:

```kotlin
// feature.assistant.data.ErrorMapping.kt
// imports: ai.koog.agents.core.agent.exception.AIAgentException
//          ai.koog.agents.core.agent.exception.AIAgentMaxNumberOfIterationsReachedException
//          ai.koog.http.client.KoogHttpClientException
//          io.ktor.client.plugins.HttpRequestTimeoutException
//          java.net.ConnectException, SocketTimeoutException, UnknownHostException
internal fun Throwable.toDataError(): DataError {
    val causes = generateSequence(this) { it.cause }

    if (causes.any { it is AIAgentMaxNumberOfIterationsReachedException }) return DataError.Agent.STEP_LIMIT_REACHED

    causes.filterIsInstance<KoogHttpClientException>().firstOrNull()?.statusCode?.let { status ->
        return when (status) {
            401, 403 -> DataError.Network.UNAUTHORIZED
            429 -> DataError.Network.RATE_LIMITED
            in 500..599 -> DataError.Network.SERVER_ERROR
            else -> DataError.Network.UNKNOWN
        }
    }

    return causes.firstNotNullOfOrNull { cause ->
        when (cause) {
            is UnknownHostException, is ConnectException -> DataError.Network.NO_INTERNET
            is SocketTimeoutException, is HttpRequestTimeoutException -> DataError.Network.REQUEST_TIMEOUT
            is AIAgentException -> DataError.Agent.UNKNOWN
            else -> null
        }
    } ?: DataError.Network.UNKNOWN
}
```

An `ErrorMappingTest` covers each branch. Koog's exceptions are checked against the version in the catalog: re-check the class names when upgrading Koog.

A build with no gateway settings never reaches the mapper: `KoogTodoAssistant` checks `BuildConfig.ANTHROPIC_AUTH_TOKEN.isBlank()` first and returns `Result.Error(DataError.Agent.NOT_CONFIGURED)`, which reads better than a 401.

### Cancellation

`CancellationException` is **always** rethrown. Leaving the chat or sending a new message can cancel the running agent job, and swallowing the cancellation would turn it into a bogus error:

```kotlin
override suspend fun reply(conversation: List<ChatTurn>): Result<String, DataError> =
    try {
        Result.Success(agent.run(conversation.toAgentInput()))
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Result.Error(e.toDataError())
    }
```

Don't wrap suspend calls in `runCatching`. It catches `CancellationException` too. The same rule holds in the Room data source (`localCall`).

---

## Mapping Errors to UiText

Every error type shown to the user has a `.toUiText()` extension function. Place it in:

- **`core.presentation`** if the error is shared (`DataError`, `TodoError`).
- **`feature.<name>.presentation`** if it's feature-specific (e.g. `MessageError.toUiText()` next to `AssistantViewModel`).

Errors that are purely internal and never shown to the user don't need a mapping.

```kotlin
// core.presentation.ErrorMappings.kt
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

fun TodoError.toUiText(): UiText = when (this) {
    TodoError.EMPTY_TITLE -> UiText.StringResource(R.string.error_title_empty)
    TodoError.TITLE_TOO_LONG -> UiText.StringResource(R.string.error_title_too_long, listOf(MAX_TITLE_LENGTH))
}

// feature.assistant.presentation.MessageErrorMappings.kt
fun MessageError.toUiText(): UiText = when (this) {
    MessageError.EMPTY -> UiText.StringResource(R.string.error_message_empty)
    MessageError.TOO_LONG -> UiText.StringResource(R.string.error_message_too_long, listOf(MAX_MESSAGE_LENGTH))
}
```

`UiText` is defined in the **android-presentation-mvi** skill. Strings live in `app/src/main/res/values/strings.xml`.

---

## When to Use What

| Scenario | Error type | Example return |
|---|---|---|
| Read or write todos in Room | `DataError.Local` | `Result<Todo, DataError.Local>` |
| Observe todos | `DataError.Local`, per emission | `Flow<Result<List<Todo>, DataError.Local>>` |
| Assistant answers a message | `DataError` (`Network`, `Agent` or `Local`) | `Result<String, DataError>` |
| Todo title validation | `TodoError` | `EmptyResult<TodoError>` |
| Chat message validation | `MessageError` | `EmptyResult<MessageError>` |
| A tool gets bad arguments from the model | none (the tool returns a message the model reads and retries) | `String` result |

The `Result` wrapper isn't limited to the data layer. Use it anywhere a function has typed success and failure outcomes.
