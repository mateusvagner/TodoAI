---
name: android-di-koin
description: |
  Koin dependency injection in the TodoAI Android app using Koin Annotations with the Koin compiler plugin — Gradle setup, @Singleton / @KoinViewModel definitions, @Module + @Configuration + @ComponentScan modules, function-builder definitions for Room and the Koog executor, @KoinApplication with startKoin<App>, and koinViewModel() in composables. Use this skill whenever defining a Koin module or definition, providing a data source, agent, database or ViewModel, injecting a dependency, adding Koin to the build, or wiring Koin in the Application class. Trigger on phrases like "set up Koin", "add a Koin module", "inject a dependency", "DI module", "koinViewModel", "provide a ViewModel", "startKoin", "@Singleton", "@KoinViewModel", "@Module", "@ComponentScan", "androidContext", or "NoDefinitionFoundException".
---

# TodoAI — Dependency Injection (Koin Annotations)

## Project Context

- Single Android module `:app`. Koin modules live in `app/src/main/java/com/mat/todoai/di/`. Koin starts in the `Application` class, `TodoAIApp`.
- **Definition style: Koin Annotations**, compiled by the **Koin compiler plugin** (`io.insert-koin.compiler.plugin`). The whole graph is checked at build time. Don't mix in the Koin DSL (`module { }`, `singleOf`) unless the user asks.
- **Never use Koin KSP.** No `com.google.devtools.ksp` for Koin, no `koin-ksp-compiler`, no `koin-annotations` 2.x pinned by hand (let the BOM resolve it), no `org.koin.ksp.generated.*` imports. KSP is in the project for Room only.
- Versions: **Koin 4.2.2** (BOM), **compiler plugin 1.2.1**, **Kotlin 2.3.20 or later** (a Kotlin below 2.3.20 can't run the plugin). Before writing Gradle, check the latest release on Maven Central (`io.insert-koin:koin-bom` and `io.insert-koin:koin-compiler-gradle-plugin`) and use it if newer.
- Rules and syntax here follow the official Koin skills (`InsertKoinIO/koin-skills`, branch `skills_rework`) and the Koin docs. When this file and the docs disagree, the docs win.

```toml
# gradle/libs.versions.toml
[versions]
koinBom = "4.2.2"
koinCompiler = "1.2.1"

[libraries]
koin-bom = { group = "io.insert-koin", name = "koin-bom", version.ref = "koinBom" }
koin-android = { group = "io.insert-koin", name = "koin-android" }
koin-androidx-compose = { group = "io.insert-koin", name = "koin-androidx-compose" }
koin-annotations = { group = "io.insert-koin", name = "koin-annotations" }

[plugins]
koin-compiler = { id = "io.insert-koin.compiler.plugin", version.ref = "koinCompiler" }
```

```kotlin
// build.gradle.kts (root)
alias(libs.plugins.koin.compiler) apply false

// app/build.gradle.kts
plugins {
    alias(libs.plugins.koin.compiler)
}
dependencies {
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)            // startKoin, androidContext, androidLogger
    implementation(libs.koin.androidx.compose)   // koin-compose + koin-compose-viewmodel → koinViewModel()
    implementation(libs.koin.annotations)        // the annotations
}
```

Imports:

| Symbol | Import |
|---|---|
| `@Singleton`, `@Factory`, `@KoinViewModel`, `@Module`, `@Configuration`, `@ComponentScan`, `@KoinApplication`, `@Named`, `@InjectedParam` | `org.koin.core.annotation.*` (never `org.koin.android.annotation.KoinViewModel`, the legacy KSP location) |
| `startKoin<App> { }` | `org.koin.plugin.module.dsl.startKoin` (**not** `org.koin.core.context.startKoin`: only this one runs the compiler plugin's discovery) |
| `androidContext`, `androidLogger` | `org.koin.android.ext.koin.*` |
| `Level` | `org.koin.core.logger.Level` |
| `koinViewModel()` | `org.koin.compose.viewmodel.koinViewModel` |

See **android-module-structure** for the package layout this skill assumes.

---

## Principles

- **Constructor injection everywhere.** A class declares its dependencies as constructor parameters and carries one annotation. Nothing in `domain` or `presentation` logic uses `KoinComponent` or `get()`.
- **Bind domain interfaces, not implementations.** The ViewModel asks for `TodoLocalDataSource` or `TodoAssistant`. Only `di` and the implementation's own annotation know the concrete class.
- **Prefer `@Singleton`** over `@Single` (same thing, matches JSR-330).
- **Auto-bind.** A `@Singleton` class that implements exactly one interface is bound to it automatically. Don't write `binds = [...]`. Set `binds` only when a class implements several interfaces and you want a specific one.
- **Types you can't construct get a function builder**: a `@Singleton fun` inside a `@Module` class. That's the case for Room (`TodoDatabase`, `TodoDao`), the Koog `PromptExecutor` and `Clock`.
- **Modules track the package map**: `CoreModule`, `TodoModule`, `AssistantModule`, never by binding type (`SingletonsModule`).
- **Koog types stop at `di` and `feature.assistant.data`.** Room types stop at `di` and `feature.todo.data`.
- In Compose Root composables, always inject ViewModels with `koinViewModel()`.

---

## Module Definitions

Every root module carries the **full triad**: `@Module`, `@Configuration`, `@ComponentScan("its.own.package")`. **Missing any of the three fails silently**: the build passes and the app crashes at the first injection with `NoDefinitionFoundException`.

Scan a **focused package** (the feature's own), never a broad root like `com.mat.todoai`. Because the module classes live in `di`, pass the package explicitly.

```kotlin
// di/CoreModule.kt
@Module
@Configuration
@ComponentScan("com.mat.todoai.core")
class CoreModule {
    // Injected wherever "today" matters (system prompt, insights, tests swap it).
    @Singleton
    fun clock(): Clock = Clock.systemDefaultZone()
}
```

```kotlin
// di/TodoModule.kt
@Module
@Configuration
@ComponentScan("com.mat.todoai.feature.todo")   // RoomTodoDataSource, TodoListViewModel, AddTodoViewModel
class TodoModule {

    // Room can't be built from a constructor, so it's a function builder. androidContext() provides Context.
    @Singleton
    fun database(context: Context): TodoDatabase =
        Room.databaseBuilder<TodoDatabase>(context, "todoai.db")
            .setDriver(AndroidSQLiteDriver())
            .build()

    @Singleton
    fun todoDao(database: TodoDatabase): TodoDao = database.todoDao()
}
```

```kotlin
// di/AssistantModule.kt
@Module
@Configuration
@ComponentScan("com.mat.todoai.feature.assistant")   // KoogTodoAssistant, AssistantViewModel
class AssistantModule {

    // One shared LLM client for every agent. The gateway needs a Bearer token and a filtered SSE stream,
    // which GatewayKoogHttpClientFactory takes care of. See koog-agents for the full setup and API key handling.
    @Singleton
    fun promptExecutor(): PromptExecutor =
        MultiLLMPromptExecutor(
            AnthropicLLMClient(
                apiKey = BuildConfig.ANTHROPIC_AUTH_TOKEN,
                settings = AnthropicClientSettings(baseUrl = BuildConfig.ANTHROPIC_BASE_URL),
                httpClientFactory = GatewayKoogHttpClientFactory(
                    delegate = KtorKoogHttpClient.Factory(HttpClient(OkHttp)),
                    token = BuildConfig.ANTHROPIC_AUTH_TOKEN,
                ),
            ),
        )
}
```

Classes in the scanned packages just carry an annotation:

```kotlin
// feature.todo.data.RoomTodoDataSource.kt — auto-bound to its one interface, TodoLocalDataSource
@Singleton
class RoomTodoDataSource(private val dao: TodoDao) : TodoLocalDataSource { /* … */ }

// feature.assistant.data.KoogTodoAssistant.kt — auto-bound to TodoAssistant
@Singleton
class KoogTodoAssistant(
    private val promptExecutor: PromptExecutor,   // from AssistantModule
    private val todos: TodoLocalDataSource,       // from feature.todo, bound by its annotation
    private val clock: Clock,                     // from CoreModule
) : TodoAssistant { /* … */ }

// feature.todo.presentation.AddTodoViewModel.kt
@KoinViewModel
class AddTodoViewModel(
    private val savedStateHandle: SavedStateHandle,   // injected automatically, nothing to declare
    private val todos: TodoLocalDataSource,
    clock: Clock,                                     // from CoreModule
) : ViewModel() { /* … */ }
```

`KoogTodoAssistant` can be a `@Singleton` because it holds no per-run state: it builds a fresh agent for each request (see **koog-agents**). `@KoinViewModel` classes are created per ViewModel store owner, so a ViewModel is never a singleton.

An `@InjectedParam` (a runtime value passed with `parametersOf(...)`) isn't needed today, because no screen takes route arguments. If one does, remember injected params are **not** saved across process death: read anything that must survive from `SavedStateHandle`.

Sub-modules (a helper module composed with `@Module(includes = [Other::class])`) need only `@Module`, plus `@ComponentScan` if they own a package. They don't need `@Configuration`.

---

## Assembly — in the Application class

`@KoinApplication` on the Application class plus a bare `startKoin<App> { }`. There is **no `modules(...)` call**: the compiler plugin discovers every `@Configuration` module.

```kotlin
// TodoAIApp.kt (root package)
import org.koin.plugin.module.dsl.startKoin

@KoinApplication
class TodoAIApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin<TodoAIApp> {
            androidLogger(Level.ERROR)
            androidContext(this@TodoAIApp)
        }
    }
}
```

The reified `<TodoAIApp>` is what triggers discovery. Register the class in `AndroidManifest.xml`:

```xml
<application
    android:name=".TodoAIApp"
    ... >
```

Escape hatch, only for test overrides or variant modules: `modules(module<TodoModule>())`. Never `TodoModule().module` (the Koin KSP idiom, it breaks the compiler plugin path).

`MainActivity` stays thin and only sets content:

```kotlin
setContent {
    TodoAITheme { TodoAIRoot() }   // navigation package
}
```

We start Koin in `Application`, not with a `KoinApplication { }` composable. `KoinContext` and the older `KoinApplication` overloads are deprecated: don't write them.

---

## Injecting in Composables

Always use `koinViewModel()` in **Root** composables (the `<Screen>Root` composable that owns the ViewModel):

```kotlin
@Composable
fun AddTodoRoot(
    viewModel: AddTodoViewModel = koinViewModel(),
) { ... }
```

A default parameter lets previews and tests pass a fake. Never pass ViewModels down the composable tree: inject at the Root only and pass `state` + `onAction` down. See **android-presentation-mvi** for the Root/Screen split.

**Navigation 3.** Declare screens with Nav3's own `entryProvider { entry<Route> { … } }` (see **android-navigation**). Do not use `koin-compose-navigation3`: it is experimental, DSL-only for now (no annotation form), and meant for modularized navigation. Each entry's Root resolves its ViewModel with `koinViewModel()`, and `NavDisplay` is given `rememberViewModelStoreNavEntryDecorator()` so every entry gets its own ViewModel store.

---

## Testing

Graph verification is **compile-time**: the plugin reports `[KOIN-…]` errors during the build. Don't write `checkModules()` or `verify()` tests.

Unit tests construct classes directly with fakes (e.g. `AddTodoViewModel(SavedStateHandle(), FakeTodoLocalDataSource())`) and don't start Koin. Only a test that needs part of the real graph starts Koin, with `KoinTestRule` from `koin-test-junit4` and the modules it needs loaded explicitly with `module<T>()`. See **android-testing**.

---

## Scoping Rules

| Scope | Annotation | When to use |
|---|---|---|
| Singleton | `@Singleton` (class), or `@Singleton fun` in a `@Module` | One instance for the app's lifetime (data sources, the agent implementation, the prompt executor, the database) |
| ViewModel | `@KoinViewModel` | ViewModels, scoped to their ViewModel store owner |
| Factory | `@Factory` | A new instance on every injection (rare) |

Koin scopes (`@ActivityScope`, `@ViewModelScope`, `@Scope` + `@Scoped`) are advanced. Don't introduce one without asking.

---

## Naming Conventions

| Thing | Convention | Example |
|---|---|---|
| Koin module class | `<Feature>Module`, `CoreModule` for shared infrastructure | `CoreModule`, `TodoModule`, `AssistantModule` |
| Module location | `di` package, one file per module | `di/TodoModule.kt` |
| Function builder | named for what it returns | `database()`, `todoDao()`, `promptExecutor()` |
| `Application` class | `<App>App` | `TodoAIApp` |

---

## Checklist: Adding DI for a New Class

- [ ] Data source / agent implementation in `feature.<name>.data` → annotate it `@Singleton`. It's bound to its single interface automatically. It must be inside the package its module scans.
- [ ] Something that can't be built from its constructor (a Room database, an SDK client, a clock) → a `@Singleton fun` in the right `@Module` class.
- [ ] ViewModel → annotate it `@KoinViewModel`.
- [ ] New feature → a `<Feature>Module` in `di/` with the full triad (`@Module @Configuration @ComponentScan("com.mat.todoai.feature.<name>")`). No change to `TodoAIApp`.
- [ ] In the Root composable, resolve the ViewModel with `koinViewModel()`. Never pass it in from above.
- [ ] Run a **clean build** after moving annotated classes between packages, and fix any `[KOIN-…]` compile error before running the app.
