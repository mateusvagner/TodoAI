---
name: android-testing
description: |
  Testing patterns for the TodoAI Android app — ViewModel unit tests with JUnit 4, AssertK, Turbine and a main-dispatcher rule, fake data sources and a fake assistant, a fixed Clock, Koog tool tests, Room tests on a device, and Compose UI tests with the robot pattern. Use this skill whenever writing or reviewing tests for ViewModels, data sources, DAOs, agent tools, mappers, or Compose screens. Trigger on phrases like "write a test", "unit test the ViewModel", "test a data source", "test the DAO", "test the tool", "Turbine", "AssertK", "fake", "MainDispatcherRule", "runTest", "ComposeTestRule", or "JUnit".
---

# TodoAI — Testing

## Project Context

- **JUnit 4.** The template already uses it, and Compose UI tests (`createComposeRule`) need it. Don't add JUnit 5.
- JVM unit tests go in `app/src/test/`. Tests that need a device or emulator (Room, Compose UI) go in `app/src/androidTest/`.
- **Never call a real LLM from a test**, and never start Koin in a unit test. Construct classes directly with fakes.
- Koin checks the dependency graph at **compile time**, so there is no `checkModules()` / `verify()` test (see **android-di-koin**).

## Stack

| Concern | Library | Notes |
|---|---|---|
| Test framework | JUnit 4 (`libs.junit`) | in the template |
| Assertions | AssertK (`com.willowtreeapps.assertk:assertk`, 0.28.1) | to add |
| Flow / StateFlow / events | Turbine (`app.cash.turbine:turbine`, 1.2.1) | to add |
| Coroutine testing | `kotlinx-coroutines-test` | to add. **Pin it to the coroutines version the app resolves** so tests run on the same coroutines: check `./gradlew :app:dependencies --configuration debugRuntimeClasspath` |
| UI testing | `ComposeTestRule` (`ui-test-junit4`) | in the template |
| Device tests | AndroidX Test, `androidx.test.ext:junit` | in the template |

```toml
# gradle/libs.versions.toml (additions)
[versions]
assertk = "0.28.1"
turbine = "1.2.1"
coroutines = "<the version the app resolves>"

[libraries]
assertk = { group = "com.willowtreeapps.assertk", name = "assertk", version.ref = "assertk" }
turbine = { group = "app.cash.turbine", name = "turbine", version.ref = "turbine" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
```

```kotlin
// app/build.gradle.kts
testImplementation(libs.junit)
testImplementation(libs.assertk)
testImplementation(libs.turbine)
testImplementation(libs.kotlinx.coroutines.test)
```

---

## ViewModel Unit Tests

### Setup: a main-dispatcher rule

`viewModelScope` runs on `Dispatchers.Main`. Replace it for every ViewModel test with a JUnit 4 rule, kept once in `app/src/test/.../MainDispatcherRule.kt`:

```kotlin
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
```

```kotlin
class AddTodoViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-03-15T09:00:00Z"), ZoneOffset.UTC)
    private val todos = FakeTodoLocalDataSource()

    private fun viewModel() = AddTodoViewModel(SavedStateHandle(), todos, clock)
}
```

With the unconfined dispatcher, `onAction` runs a launched coroutine to completion (or to its first real suspension) before it returns, so most tests simply assert on `state.value`.

### State

```kotlin
@Test
fun `saving a blank title shows an error and saves nothing`() {
    val viewModel = viewModel()

    viewModel.onAction(AddTodoAction.OnTitleChange("   "))
    viewModel.onAction(AddTodoAction.OnSaveClick)

    assertThat(viewModel.state.value.titleError).isEqualTo(UiText.StringResource(R.string.error_title_empty))
    assertThat(todos.todos).isEmpty()
}

@Test
fun `picking a date uses the UTC day, not the device zone`() {
    val viewModel = viewModel()
    val picked = LocalDate.of(2026, 4, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    viewModel.onAction(AddTodoAction.OnDateSelected(picked))

    assertThat(viewModel.state.value.dueDate).isEqualTo(LocalDate.of(2026, 4, 1))
}
```

### Events (one-time side effects) with Turbine

Start collecting **before** the action. A `Channel`-backed event flow has no replay:

```kotlin
@Test
fun `saving a todo stores it and sends a snackbar`() = runTest {
    val viewModel = viewModel()

    viewModel.events.test {
        viewModel.onAction(AddTodoAction.OnTitleChange("Buy milk"))
        viewModel.onAction(AddTodoAction.OnSaveClick)

        assertThat(awaitItem())
            .isEqualTo(AddTodoEvent.ShowSnackbar(UiText.StringResource(R.string.todo_added)))
    }
    assertThat(todos.todos.map { it.title }).containsExactly("Buy milk")
    assertThat(viewModel.state.value.title).isEqualTo("")
}
```

### A state flow that comes from a data source

`TodoListViewModel.state` is built with `stateIn(WhileSubscribed)`, so it only runs while collected. Collect it with Turbine:

```kotlin
@Test
fun `list shows todos and marks past due ones overdue`() = runTest {
    todos.todos += Todo(1, "Pay rent", LocalDate.of(2026, 3, 10), isDone = false)
    val viewModel = TodoListViewModel(todos, clock)

    viewModel.state.test {
        val loaded = expectMostRecentItem()
        assertThat(loaded.isLoading).isEqualTo(false)
        assertThat(loaded.todos.single().isOverdue).isEqualTo(true)
    }
}
```

The first item of a `StateFlow` is its current value, so `awaitItem()` returns the **initial** state before any change. Use `expectMostRecentItem()` or `skipItems(1)` deliberately.

### The assistant ViewModel

```kotlin
@Test
fun `a failed reply sends a snackbar and stops the thinking indicator`() = runTest {
    val assistant = FakeTodoAssistant(result = Result.Error(DataError.Network.NO_INTERNET))
    val viewModel = AssistantViewModel(assistant)

    viewModel.events.test {
        viewModel.onAction(AssistantAction.OnInputChange("What is due today?"))
        viewModel.onAction(AssistantAction.OnSendClick)

        assertThat(awaitItem())
            .isEqualTo(AssistantEvent.ShowSnackbar(UiText.StringResource(R.string.error_no_internet)))
    }
    assertThat(viewModel.state.value.isThinking).isEqualTo(false)
    assertThat(assistant.conversations.single().last().text).isEqualTo("What is due today?")
}
```

---

## Fakes, Not Mocks

Prefer **fakes** (simple in-memory implementations of the domain interface) over mocks. They are shared by ViewModel tests and tool tests, and live in `app/src/test/`:

```kotlin
class FakeTodoLocalDataSource : TodoLocalDataSource {
    val todos = mutableListOf<Todo>()          // set up and inspect directly
    var shouldFail = false

    private val changes = MutableStateFlow(0)  // re-emit observeTodos() after every change
    private var nextId = 1L

    override fun observeTodos(): Flow<Result<List<Todo>, DataError.Local>> =
        changes.map { snapshot() }

    override suspend fun getTodos() = snapshot()

    override suspend fun addTodo(title: String, dueDate: LocalDate): Result<Todo, DataError.Local> {
        if (shouldFail) return Result.Error(DataError.Local.UNKNOWN)
        return Result.Success(Todo(nextId++, title, dueDate)).also { todos += it.data; changes.value++ }
    }

    override suspend fun searchTodos(query: String?, from: LocalDate?, to: LocalDate?): Result<List<Todo>, DataError.Local> =
        if (shouldFail) Result.Error(DataError.Local.UNKNOWN) else Result.Success(
            todos.filter { todo ->
                (query.isNullOrBlank() || todo.title.contains(query, ignoreCase = true)) &&
                    (from == null || !todo.dueDate.isBefore(from)) &&
                    (to == null || !todo.dueDate.isAfter(to))
            }.sortedWith(compareBy({ it.dueDate }, { it.id }))
        )

    override suspend fun setDone(id: Long, isDone: Boolean): EmptyResult<DataError.Local> {
        val index = todos.indexOfFirst { it.id == id }
        if (index >= 0) todos[index] = todos[index].copy(isDone = isDone).also { changes.value++ }
        return Result.Success(Unit)
    }

    override suspend fun deleteTodo(id: Long): EmptyResult<DataError.Local> {
        todos.removeAll { it.id == id }
        return Result.Success(Unit)
    }

    private fun snapshot(): Result<List<Todo>, DataError.Local> =
        if (shouldFail) Result.Error(DataError.Local.UNKNOWN)
        else Result.Success(todos.sortedWith(compareBy({ it.dueDate }, { it.id })))
}

class FakeTodoAssistant(
    private val result: Result<String, DataError> = Result.Success("Done"),
) : TodoAssistant {
    val conversations = mutableListOf<List<ChatTurn>>()
    /** When set, reply() suspends until this completes. Lets a test observe isThinking or cancel. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun reply(conversation: List<ChatTurn>): Result<String, DataError> {
        conversations += conversation
        gate?.await()
        return result
    }
}
```

Keep the fake's behaviour identical to the real one where tests depend on it (ordering, the search filters). If `RoomTodoDataSource.searchTodos` changes, change the fake and the DAO test together.

### Time

"Today" always comes from an injected `Clock`. Tests use `Clock.fixed(Instant.parse("2026-03-15T09:00:00Z"), ZoneOffset.UTC)`. Never call `LocalDate.now()` without a clock in code under test.

### `SavedStateHandle`

Instantiate it directly, no mocking: `SavedStateHandle(mapOf("title" to "Buy milk"))`. To test process-death restore, build a second ViewModel from the handle the first one wrote to.

---

## Agent Tool Tests (Koog)

The assistant's tools are plain `SimpleTool` classes over `TodoLocalDataSource` and a `Clock`. Test them by calling `execute` directly, with no LLM and no agent:

```kotlin
class AddTodoToolTest {
    private val todos = FakeTodoLocalDataSource()
    private val tool = AddTodoTool(todos)

    @Test
    fun `adds a todo for a valid date`() = runTest {
        val result = tool.execute(AddTodoTool.Args(title = "Call mom", dueDate = "2026-03-20"))

        assertThat(todos.todos.single().dueDate).isEqualTo(LocalDate.of(2026, 3, 20))
        assertThat(result).contains("Call mom")
    }

    @Test
    fun `a malformed date comes back as a message for the model and saves nothing`() = runTest {
        val result = tool.execute(AddTodoTool.Args(title = "Call mom", dueDate = "next friday"))

        assertThat(todos.todos).isEmpty()
        assertThat(result).contains("yyyy-MM-dd")
    }
}
```

Also test, as pure functions: the arg mappers and parsers, `toDataError()` (each branch, including a wrapped cause), and the system prompt builder (it must contain today's date and mention every registered tool). `KoogTodoAssistant` itself needs an executor: prefer testing everything around it, and keep the agent run for an on-device check. Koog ships `ai.koog:agents-test` (`getMockExecutor { mockLLMAnswer(...) }`, `withTesting()`); it is **not** on the classpath, and whether it resolves in an Android unit-test classpath is unconfirmed. Add it only after a spike shows it works.

---

## Room Tests (device)

Run the real SQL against an in-memory database, in `app/src/androidTest/`. This is where the `search` query's filters, ordering and the entity mappers are tested:

```kotlin
@RunWith(AndroidJUnit4::class)
class TodoDaoTest {
    private lateinit var database: TodoDatabase
    private lateinit var dao: TodoDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder<TodoDatabase>(context)
            .setDriver(AndroidSQLiteDriver())
            .build()
        dao = database.todoDao()
    }

    @After
    fun tearDown() = database.close()
}
```

Room 3 is new: confirm the in-memory builder and driver API against the Room 3 docs the first time. Run with `./gradlew :app:connectedDebugAndroidTest`.

---

## Compose UI Tests and the Robot Pattern

Screens take only `state` and `onAction`, so UI tests build a state object and pass a recording `onAction`. No ViewModel, no Koin:

```kotlin
@get:Rule
val composeTestRule = createComposeRule()

@Test
fun todoList_showsTodoTitles() {
    composeTestRule.setContent {
        TodoAITheme {
            TodoListScreen(
                state = TodoListState(
                    todos = listOf(TodoUi(1, "Buy milk", "Mar 15, 2026", isOverdue = false, isDone = false)),
                    isLoading = false,
                ),
            )
        }
    }
    composeTestRule.onNodeWithText("Buy milk").assertIsDisplayed()
}
```

For a screen with 3+ UI test cases, or shared setup and assertion sequences, use the **Robot Pattern**: a class that owns every `composeTestRule` interaction for the screen, so tests read like intent. Every robot function returns `this`:

```kotlin
class AddTodoRobot(private val composeTestRule: ComposeContentTestRule) {

    fun setContent(state: AddTodoState, onAction: (AddTodoAction) -> Unit = {}) = apply {
        composeTestRule.setContent { TodoAITheme { AddTodoScreen(state = state, onAction = onAction) } }
    }

    fun typeTitle(text: String) = apply {
        composeTestRule.onNodeWithTag("title_field").performTextInput(text)
    }

    fun clickSave() = apply { composeTestRule.onNodeWithTag("save_button").performClick() }

    fun assertTitleError(message: String) = apply {
        composeTestRule.onNodeWithText(message).assertIsDisplayed()
    }
}
```

```kotlin
class AddTodoScreenTest {
    @get:Rule val composeTestRule = createComposeRule()
    private val robot by lazy { AddTodoRobot(composeTestRule) }

    @Test
    fun clickingSave_sendsTheSaveAction() {
        val actions = mutableListOf<AddTodoAction>()
        robot
            .setContent(AddTodoState(title = "Buy milk", dueDate = LocalDate.of(2026, 3, 15)), actions::add)
            .clickSave()

        assertThat(actions).containsExactly(AddTodoAction.OnSaveClick)
    }
}
```

Give interactive elements a `testTag` (`Modifier.testTag("save_button")`) when text alone isn't stable. Run with `./gradlew :app:connectedDebugAndroidTest`.

---

## What to Test

- Unit-test every ViewModel and any non-trivial domain/data logic (validation, mappers, date conversion, error mapping).
- Unit-test every Koog tool and the system prompt builder. Unit-test any logic that is likely to change.
- Test the DAO queries and `RoomTodoDataSource` on a device.
- Use fakes over mocks where possible: fakes are simpler and catch more real bugs.
- Write Compose tests for critical flows (add a todo, send a chat message), and use the robot pattern when a screen has several tests.
- Check the real agent against the real gateway by running the app, not in an automated test.

---

## Commands

```bash
./gradlew :app:testDebugUnitTest                  # JVM unit tests
./gradlew :app:testDebugUnitTest --tests "com.mat.todoai.feature.todo.presentation.AddTodoViewModelTest"
./gradlew :app:connectedDebugAndroidTest          # Room + Compose UI tests, needs a device or emulator
```
