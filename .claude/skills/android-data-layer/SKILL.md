---
name: android-data-layer
description: |
  Data and domain layer patterns for the TodoAI Android app — the Todo domain model, the TodoLocalDataSource interface, the Room 3 database (entity, DAO, mappers, date storage, search), the RoomTodoDataSource implementation, and the TodoAssistant interface that the Koog agent implements. Use this skill whenever writing or reviewing a data source or agent implementation, defining domain models, adding a DAO or entity, writing mappers, changing the database schema, or wiring how the AI agent reads and writes todos. Trigger on phrases like "create a data source", "add a DAO", "Room entity", "Room database", "TodoLocalDataSource", "Todo model", "write a mapper", "migration", "search todos", "data layer", "domain model", or "persistence".
---

# TodoAI — Data & Domain Layer

## Project Context

TodoAI has **no backend of its own**. It has two data sources:

1. **Room** (local SQLite): the todos. Everything the List and Add screens show, and everything the assistant reads or changes, comes from here.
2. **An LLM**, reached through a **Koog** agent. The agent never talks to the database directly: it calls tools that go through the same `TodoLocalDataSource` the screens use.

Koog API details (agent construction, tool definitions, executors, models) are in the **koog-agents** skill. This skill covers the shape of the layers around Room and the agent.

Paths are under `app/src/main/java/com/mat/todoai/`. Quick reference (see **android-module-structure**):

- `core.domain`: `Result`, `Error`, `DataError`, `Todo`, `TodoLocalDataSource`, `TodoError` + `validateTitle`.
- `feature.todo.data`: `TodoDatabase`, `TodoDao`, `TodoEntity`, mappers, `RoomTodoDataSource`.
- `feature.assistant.domain`: the `TodoAssistant` interface and `ChatTurn`.
- `feature.assistant.data`: `KoogTodoAssistant`, the tools, the system prompt.

## Error Handling

This layer returns `Result<T, E>` with `DataError.Local` (Room), `DataError.Network` / `DataError.Agent` (the LLM), as defined in the **android-error-handling** skill. Exceptions are caught here and never cross into `domain` or `presentation`. **Always rethrow `CancellationException`.**

---

## Domain Model (`core.domain`)

Pure Kotlin: no Android, no Compose, no Room, no Koog imports. The todo model is in `core.domain` because two features use it (the todo screens and the assistant).

```kotlin
// core.domain.Todo.kt
data class Todo(
    val id: Long,
    val title: String,
    /** The day the task should be done. A date, not a moment: no time of day, no time zone. */
    val dueDate: LocalDate,
    val isDone: Boolean = false,
)
```

- `dueDate` is a `java.time.LocalDate` (minSdk 33, no desugaring needed). "Today" always comes from an injected `Clock`, never from `LocalDate.now()` in code a test runs.
- The Material 3 date picker returns the picked day as **UTC midnight in milliseconds**. Convert it with `Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()`, **not** the device time zone, or the saved day is off by one west of UTC. Do this in the Add ViewModel (see **android-presentation-mvi**), not in the composable.
- `isDone` is part of the model so the list can show finished todos and the assistant's insights can tell overdue from done. Whether the UI can complete or delete todos is an open decision in CLAUDE.md.

---

## Domain Interface

**Every data source a ViewModel (or a tool) uses has an interface in a `domain` package.** This keeps `presentation` and the tools from depending on `data`, and lets tests swap in fakes.

```kotlin
// core.domain.TodoLocalDataSource.kt
interface TodoLocalDataSource {
    /** Every todo, soonest due date first. Emits again whenever the table changes. */
    fun observeTodos(): Flow<Result<List<Todo>, DataError.Local>>

    suspend fun getTodos(): Result<List<Todo>, DataError.Local>

    suspend fun addTodo(title: String, dueDate: LocalDate): Result<Todo, DataError.Local>

    /**
     * Todos whose title contains [query] (ignored when null or blank) and whose due date is within
     * [from]..[to] inclusive (each bound ignored when null). Soonest first.
     */
    suspend fun searchTodos(query: String?, from: LocalDate?, to: LocalDate?): Result<List<Todo>, DataError.Local>

    suspend fun setDone(id: Long, isDone: Boolean): EmptyResult<DataError.Local>
    suspend fun deleteTodo(id: Long): EmptyResult<DataError.Local>
}
```

A `Flow` can't carry a `Result`, so each emission is wrapped: failures arrive as `Result.Error` items instead of throwing into the collector.

The assistant has its own interface in its feature (see "Assistant interface" below).

---

## Data Source vs Repository

- **Data source**: accesses a single backing service. `RoomTodoDataSource` is one: it talks to Room only. `KoogTodoAssistant` is one too: it talks to one LLM through Koog.
- **Repository**: combines several data sources or applies coordination policy on top of one (caching, sync, fallback). Only introduce one when that coordination actually exists. Today there is none.

Name interfaces for what they do (`TodoLocalDataSource`, `TodoAssistant`). Name implementations for what makes them unique, never with an `Impl` suffix: `RoomTodoDataSource`, `KoogTodoAssistant`, `FakeTodoLocalDataSource` (tests).

---

## Room (`feature.todo.data`)

**Room 3** (`androidx.room3`), with **KSP** as the processor. Everything lives in the `androidx.room3` package (`androidx.room3.Dao`, `Database`, `Entity`, `Insert`, `PrimaryKey`, `Query`, `Room`, `RoomDatabase`). Don't import `androidx.room.*`, and don't add `room-ktx` or kapt. TypeConverters are renamed `@ColumnTypeConverter` / `@ColumnTypeConverters`.

```toml
# gradle/libs.versions.toml
[versions]
room3 = "3.0.3"
ksp = "2.3.12"

[libraries]
androidx-room3-runtime = { group = "androidx.room3", name = "room3-runtime", version.ref = "room3" }
androidx-room3-compiler = { group = "androidx.room3", name = "room3-compiler", version.ref = "room3" }

[plugins]
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
```

```kotlin
// app/build.gradle.kts
plugins { alias(libs.plugins.ksp) }
dependencies {
    implementation(libs.androidx.room3.runtime)
    ksp(libs.androidx.room3.compiler)
}
```

The KSP version must be compatible with the project's Kotlin version (see **android-module-structure**). Re-check both when Kotlin changes. KSP is for Room only: **Koin does not use it**.

### Entity, DAO, database

Store the date as an epoch day (`Long`) so it sorts and compares in SQL and needs no TypeConverter.

```kotlin
// feature.todo.data.TodoEntity.kt
@Entity(tableName = "todos")
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dueEpochDay: Long,        // LocalDate.toEpochDay()
    val isDone: Boolean = false,
)

// feature.todo.data.TodoDao.kt
@Dao
interface TodoDao {
    @Query("SELECT * FROM todos ORDER BY dueEpochDay, id")
    fun observeAll(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todos ORDER BY dueEpochDay, id")
    suspend fun getAll(): List<TodoEntity>

    @Insert
    suspend fun insert(todo: TodoEntity): Long

    @Query(
        """
        SELECT * FROM todos
        WHERE (:query IS NULL OR title LIKE '%' || :query || '%')
          AND (:fromEpochDay IS NULL OR dueEpochDay >= :fromEpochDay)
          AND (:toEpochDay IS NULL OR dueEpochDay <= :toEpochDay)
        ORDER BY dueEpochDay, id
        """
    )
    suspend fun search(query: String?, fromEpochDay: Long?, toEpochDay: Long?): List<TodoEntity>

    @Query("UPDATE todos SET isDone = :isDone WHERE id = :id")
    suspend fun setDone(id: Long, isDone: Boolean)

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun delete(id: Long)
}

// feature.todo.data.TodoDatabase.kt
@Database(entities = [TodoEntity::class], version = 1, exportSchema = false)
abstract class TodoDatabase : RoomDatabase() {
    abstract fun todoDao(): TodoDao
}
```

- **Non-observable DAO functions must be `suspend`.** Observable ones return `Flow` and are not.
- `LIKE` treats `%` and `_` in the user's query as wildcards. That's fine for a POC. Escape them (`ESCAPE`) if exact matching ever matters.
- **The database is built in `di`** (`TodoModule`), not here: `Room.databaseBuilder<TodoDatabase>(context, "todoai.db").setDriver(AndroidSQLiteDriver()).build()` (see **android-di-koin**). Room 3 runs on a `SQLiteDriver`; `AndroidSQLiteDriver` uses the platform SQLite and needs no extra native library. `BundledSQLiteDriver` (artifact `androidx.sqlite:sqlite-bundled`) is the alternative when a specific SQLite version is needed.
- **Verified 2026-10-16 (emulator, Room 3.0.3, KSP 2.3.12):** `androidx.sqlite.driver.AndroidSQLiteDriver` is on the classpath through `room3-runtime` (no extra artifact); `exportSchema` is still a `@Database` parameter; `Room.inMemoryDatabaseBuilder<T>(context).setDriver(...)` works in `androidTest`. The DI builders must be `internal` when they return or take internal Room types.

### Migrations

`version = 1` today, so there are none. When the schema changes: bump `version` and add a migration. In Room 3, migrations take a `SQLiteConnection` and are `suspend` (`override suspend fun migrate(connection: SQLiteConnection)`). Never use `fallbackToDestructiveMigration` for data the user typed.

### Mappers

Mappers are `internal` extension functions **next to the entity** in `feature.todo.data`. Domain models never go into Room, and entities never leave `data`.

```kotlin
// feature.todo.data.TodoMappers.kt
internal fun TodoEntity.toTodo() = Todo(id = id, title = title, dueDate = LocalDate.ofEpochDay(dueEpochDay), isDone = isDone)

internal fun newTodoEntity(title: String, dueDate: LocalDate) =
    TodoEntity(title = title, dueEpochDay = dueDate.toEpochDay())
```

---

## Implementation (`feature.todo.data`)

```kotlin
// feature.todo.data.RoomTodoDataSource.kt
@Singleton
internal class RoomTodoDataSource(private val dao: TodoDao) : TodoLocalDataSource {

    override fun observeTodos(): Flow<Result<List<Todo>, DataError.Local>> =
        dao.observeAll()
            .map<List<TodoEntity>, Result<List<Todo>, DataError.Local>> { Result.Success(it.map(TodoEntity::toTodo)) }
            .catch { emit(Result.Error(DataError.Local.UNKNOWN)) }   // catch does not intercept cancellation

    override suspend fun getTodos() = localCall { dao.getAll().map(TodoEntity::toTodo) }

    override suspend fun addTodo(title: String, dueDate: LocalDate) = localCall {
        val entity = newTodoEntity(title.trim(), dueDate)
        entity.toTodo().copy(id = dao.insert(entity))
    }

    override suspend fun searchTodos(query: String?, from: LocalDate?, to: LocalDate?) = localCall {
        dao.search(query?.trim()?.ifEmpty { null }, from?.toEpochDay(), to?.toEpochDay()).map(TodoEntity::toTodo)
    }

    override suspend fun setDone(id: Long, isDone: Boolean) = localCall { dao.setDone(id, isDone) }

    override suspend fun deleteTodo(id: Long) = localCall { dao.delete(id) }
}

/** Runs a Room call and turns failures into a typed error. Inline, so the block can call suspend functions. */
private inline fun <T> localCall(block: () -> T): Result<T, DataError.Local> =
    try {
        Result.Success(block())
    } catch (e: Exception) {
        if (e is CancellationException) throw e      // never swallow cancellation
        Result.Error(DataError.Local.UNKNOWN)        // map disk-full to DISK_FULL once it is actually seen
    }
```

The `@Singleton` annotation makes Koin create it and bind it to `TodoLocalDataSource`, its one interface (see **android-di-koin**).

- **No dispatcher switching.** Room 3's suspend DAO functions are main-safe. Don't wrap them in `withContext(Dispatchers.IO)`.
- **Room types stay here.** `TodoDao`, `TodoEntity` and `TodoDatabase` never appear in a `domain` or `presentation` signature. They are `internal`, so the compiler enforces it.
- **Validate before saving, not in the data source.** Title rules live in `core.domain` (`validateTitle`, see **android-error-handling**), and both the Add ViewModel and the assistant's `add_todo` tool call it first.

---

## Assistant interface (`feature.assistant.domain`)

The chat ViewModel talks to a domain interface and never touches Koog:

```kotlin
// feature.assistant.domain.TodoAssistant.kt
interface TodoAssistant {
    /**
     * Answers the last user turn in [conversation], using what the earlier turns said. The agent may add,
     * search and summarize todos while it works. Returns the assistant's reply text.
     */
    suspend fun reply(conversation: List<ChatTurn>): Result<String, DataError>
}

data class ChatTurn(val role: Role, val text: String) {
    enum class Role { User, Assistant }
}
```

The ViewModel owns the transcript (it's UI state too) and passes it in on every call, so the data layer holds no conversation state and nothing can drift out of sync when a ViewModel is recreated. How `KoogTodoAssistant` feeds the history to the model is in **koog-agents**. The implementation is stateless and is a `@Singleton`.

---

## Testing

- Mappers and validation are pure functions. Test them in `app/src/test/` with plain JUnit.
- `RoomTodoDataSource` runs against Room: test it in `app/src/androidTest/` with an in-memory database, or test the DAO's SQL (the search filters) there. See **android-testing**.
- ViewModels and tools use `FakeTodoLocalDataSource` (see **android-testing**), never Room.
- Don't call a real LLM from unit tests.

---

## Naming Conventions

| Thing | Convention | Example | Where it lives |
|---|---|---|---|
| Data source interface | `<Entity><Local/Remote>DataSource` | `TodoLocalDataSource` | `core.domain` (shared) or `feature.<name>.domain` |
| Agent interface | what it does | `TodoAssistant` | `feature.assistant.domain` |
| Data source implementation | backing technology + interface name | `RoomTodoDataSource`, `KoogTodoAssistant` | `feature.<name>.data` |
| Test fake | `Fake` + interface name | `FakeTodoLocalDataSource`, `FakeTodoAssistant` | `app/src/test/` |
| Room entity | `<Model>Entity` | `TodoEntity` | `feature.todo.data` |
| DAO / database | `<Model>Dao`, `<App-or-Feature>Database` | `TodoDao`, `TodoDatabase` | `feature.todo.data` |
| Mapper | `internal` extension function | `TodoEntity.toTodo()` | next to the entity |
| UI model | `<Model>Ui` | `TodoUi` | `feature.todo.presentation` |

---

## Checklist: Adding a Data Source or Changing the Schema

- [ ] Define or extend the domain model in `core.domain` (if shared) or `feature.<name>.domain` (pure Kotlin).
- [ ] Define the interface next to it, returning `Result<…, DataError.Local>` (or `DataError`).
- [ ] Implement it in `feature.<name>.data`, catching exceptions there and rethrowing `CancellationException`.
- [ ] For a schema change: update `TodoEntity` and the DAO, bump `TodoDatabase.version`, and write the migration.
- [ ] Update the mappers, `FakeTodoLocalDataSource`, and the assistant's tools if they read or write the changed data.
- [ ] Unit-test mappers; test DAO queries and the data source on a device or emulator.
- [ ] Annotate the implementation `@Singleton` (see **android-di-koin**). If it needs a function builder, add it to the feature's `@Module`.
