---
name: android-module-structure
description: Module layout, package conventions, and Gradle setup for the TodoAI Android app. Use this skill whenever deciding where a new file/feature should live, asking "how should I structure this", scaffolding a new feature, working with the version catalog (`gradle/libs.versions.toml`), or making any decision about project-level architecture in this repo. Trigger on phrases like "set up the project", "add a feature", "create a module", "how should I structure", "project structure", "version catalog", "where does X live", "core or feature", or "split into modules".
---

# TodoAI — Module & Package Structure

## Project Reality (read this first)

TodoAI is a **single-module Android app**: one Gradle module, `:app` (`com.android.application` + `org.jetbrains.kotlin.plugin.compose`). AGP 9 compiles Kotlin with its **built-in Kotlin support**, so there is no `org.jetbrains.kotlin.android` plugin. Don't add it.

It is a proof of concept with **three screens behind a bottom navigation bar**:

- **List**: shows the todos, stored locally with **Room**.
- **Add**: a text field for the task and a date picker for the day it should be done.
- **AI assistant**: a small chat where the user can add todos, search them and get insights. The agent is built with **Koog** (see **koog-agents**) and works on the todos through tools.

The stack: **Room** (storage), **Koog** (agents), **Navigation 3** (see **android-navigation**), **Koin Annotations with the Koin compiler plugin** (see **android-di-koin**).

> The repo may still be the Android Studio template (`ui/theme`, a `NavigationSuiteScaffold` with placeholder destinations). The layout below is the **target**. CLAUDE.md says what exists today.

We organize the code inside `:app` as if it were `:core:*` + `:feature:<name>:*` modules, but with **packages**, not Gradle modules. This keeps everything for a feature in one place, preserves the layering rules (`presentation` → `domain` ← `data`), and leaves the door open to split into modules later. The trade-off: cross-feature imports are not blocked by the compiler. They're blocked by convention and code review.

```
TodoAI/
├── CLAUDE.md
├── settings.gradle.kts            # include(":app") + foojay toolchain plugin
├── build.gradle.kts               # apply false for every shared plugin
├── gradle.properties              # configuration-cache=true, kotlin.code.style=official
├── gradle/
│   ├── libs.versions.toml         # version catalog — source of truth
│   └── wrapper/
└── app/
    ├── build.gradle.kts           # applicationId, SDK levels, buildTypes, R8 optimization {}
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── keepRules/         # R8 keep rules (*.keep) — not proguard-rules.pro
        │   ├── res/
        │   └── java/com/mat/todoai/
        │       ├── TodoAIApp.kt                  # @KoinApplication Application — startKoin<TodoAIApp> { }
        │       ├── MainActivity.kt               # setContent { TodoAITheme { TodoAIRoot() } }
        │       │
        │       ├── core/
        │       │   ├── domain/                   # Result, Error, DataError, EmptyResult,
        │       │   │                             #   Todo, TodoLocalDataSource, TodoError + validation
        │       │   ├── presentation/             # UiText, ObserveAsEvents, DataError.toUiText()
        │       │   └── ui/theme/                 # TodoAITheme, Color, Type, TodoAISpacing, TodoAIRadius
        │       │
        │       ├── feature/
        │       │   ├── todo/                     # the List and Add screens
        │       │   │   ├── data/                 # TodoDatabase, TodoDao, TodoEntity, mappers,
        │       │   │   │                         #   RoomTodoDataSource
        │       │   │   └── presentation/         # TodoListScreen.kt, AddTodoScreen.kt (Root + Screen each),
        │       │   │                             #   State/Action/Event/ViewModel per screen, TodoUi
        │       │   │
        │       │   └── assistant/                # the AI chat
        │       │       ├── domain/               # TodoAssistant interface, ChatTurn
        │       │       ├── data/                 # KoogTodoAssistant, tools, system prompt, ErrorMapping
        │       │       └── presentation/         # AssistantScreen.kt (Root + Screen), State, Action,
        │       │                                 #   Event, ViewModel
        │       │
        │       ├── navigation/                   # routes, TopLevelBackStack, NavDisplay + bottom bar
        │       └── di/                           # CoreModule, TodoModule, AssistantModule,
        │                                         #   GatewayKoogHttpClient.kt
        ├── test/java/com/mat/todoai/             # JVM unit tests (ViewModel, mappers, tools)
        └── androidTest/java/com/mat/todoai/      # Room tests + Compose UI tests
```

---

## Core Philosophy

- **Feature-first organization.** Code lives inside a `feature.<name>` package unless more than one feature genuinely shares it. Then it moves to the right `core.*` package.
- **Layering inside each feature.** `presentation` → `domain` ← `data`. `domain` is innermost and depends on nothing in `data` or `presentation`.
- **Features never depend on other features.** The assistant needs the todos, and so do the List and Add screens, so `Todo` and the `TodoLocalDataSource` interface live in `core.domain`. Each feature sees only that interface. The Room implementation stays in `feature.todo.data` and is bound in `di`.
- **`core.*` never depends on `feature.*`.** Dependencies point inward (features → core), never outward.
- **Room stays in `feature.todo.data`.** No `androidx.room3.*` import anywhere else (except the `di` module that builds the database).
- **Koog stays in `feature.assistant.data` and `di`.** No `ai.koog.*` import anywhere else. `domain` and `presentation` only see the `TodoAssistant` interface and domain models.
- **`navigation` and `di` are the only packages that know every feature.** They assemble the app and hold no business logic.

---

## Dependency Rules

| Layer | May depend on |
|---|---|
| `core.domain` | nothing in the project, and no Android imports (Kotlin, `java.time` and coroutines `Flow` are fine) |
| `core.presentation` | `core.domain` (for `UiText` mapping of error types) |
| `core.ui.theme` | nothing in the project |
| `feature.todo.data` | `core.domain`, Room |
| `feature.todo.presentation` | `core.domain`, `core.presentation`, `core.ui.theme` |
| `feature.assistant.domain` | `core.domain` only |
| `feature.assistant.data` | `core.domain`, `feature.assistant.domain`, Koog |
| `feature.assistant.presentation` | `core.domain`, `core.presentation`, `core.ui.theme`, `feature.assistant.domain` |
| `navigation` | every `feature.*.presentation` (it shows their screens), `core.ui.theme` |
| `di` | every layer (it wires them together) |

If you find yourself importing across features, stop and promote the shared piece to `core.*`.

---

## Where Does X Live?

### Core

| Concern | Package | Notes |
|---|---|---|
| `Result<T,E>`, `Error`, `DataError`, `EmptyResult` | `core.domain` | Pure Kotlin. See **android-error-handling**. |
| `Todo`, `TodoLocalDataSource`, `TodoError` and its validation | `core.domain` | Shared by the todo screens and the assistant. See **android-data-layer**. |
| `UiText`, `ObserveAsEvents`, `DataError.toUiText()` | `core.presentation` | Helpers every screen reuses. |
| `TodoAITheme`, colors, typography, `TodoAISpacing`, `TodoAIRadius` | `core.ui.theme` | Theme primitives and design tokens. See **android-compose-ui**. |

### Features

| Concern | Package | Notes |
|---|---|---|
| Room database, DAO, entity, entity ↔ `Todo` mappers | `feature.todo.data` | See **android-data-layer**. |
| `RoomTodoDataSource` (implements `TodoLocalDataSource`) | `feature.todo.data` | Bound in `TodoModule`. |
| List screen and Add screen (Root, Screen, State, Action, Event, ViewModel) | `feature.todo.presentation` | See "Convention: New Screen". |
| `TodoUi` and its mapper (formatted date, overdue flag) | `feature.todo.presentation` | See **android-presentation-mvi**. |
| `TodoAssistant` interface, `ChatTurn` | `feature.assistant.domain` | What the chat ViewModel talks to. |
| Koog agent, tools, system prompt, exception → `DataError` mapping | `feature.assistant.data` | `KoogTodoAssistant` implements `TodoAssistant`. See **koog-agents**. |
| Chat screen | `feature.assistant.presentation` | |

### Top-level (non-layer)

| Concern | Package | Notes |
|---|---|---|
| Koin module declarations | `di` | `CoreModule`, `TodoModule`, `AssistantModule`. See **android-di-koin**. |
| Koog `PromptExecutor` and the gateway HTTP wrapper | `di` | One shared HTTP client for every agent. See **koog-agents**. |
| Room `TodoDatabase` / `TodoDao` provision | `di` (`TodoModule`) | Function builders, because they can't be constructor-injected. |
| `Application` subclass | root package (`TodoAIApp.kt`) | Starts Koin. Registered in the manifest with `android:name`. |
| Routes, back stack state, `NavDisplay`, bottom bar | `navigation` | See **android-navigation**. |

---

## Convention: New Screen

A screen lives in `feature.<name>.presentation/` and contains exactly these files:

```
feature/todo/presentation/
├── AddTodoScreen.kt          # @Composable AddTodoRoot + AddTodoScreen + @Previews (one file)
├── AddTodoState.kt           # data class AddTodoState
├── AddTodoAction.kt          # sealed interface AddTodoAction
├── AddTodoEvent.kt           # sealed interface AddTodoEvent (only if one-time events exist)
├── AddTodoViewModel.kt       # @KoinViewModel, StateFlow<AddTodoState>, processes actions
└── (one set per screen: TodoList…, and screen-specific composables big enough for their own file)
```

See the **android-presentation-mvi** skill for the MVI pattern, **android-di-koin** for the annotations, and **android-navigation** for adding the route.

---

## Key Libraries

Versions below are the targets to put in `gradle/libs.versions.toml`. Re-check "latest" on Maven Central when adding them.

| Concern | Library | Target |
|---|---|---|
| UI | Jetpack Compose (BOM), Material 3 | in catalog |
| Activity / lifecycle | `activity-compose`, `lifecycle-runtime-ktx`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose` (same version as `lifecycle-runtime-ktx`) | in catalog / to add |
| Navigation | Navigation 3: `navigation3-runtime`, `navigation3-ui` (1.2.0), `lifecycle-viewmodel-navigation3` (2.11.0) | to add. See **android-navigation** |
| DI | Koin BOM 4.2.2: `koin-android`, `koin-androidx-compose`, `koin-annotations`; Gradle plugin `io.insert-koin.compiler.plugin` 1.2.1 | to add. See **android-di-koin** |
| Local database | Room 3: `androidx.room3:room3-runtime` + `ksp(room3-compiler)` (3.0.3) | to add. See **android-data-layer** |
| Annotation processing | KSP (`com.google.devtools.ksp`, 2.3.12 is the latest on Maven Central), **for Room only** | to add |
| AI agent | Koog (`ai.koog:koog-agents` 1.3.0) | to add. See **koog-agents** |
| Serialization | `kotlin.plugin.serialization` (Koog brings the runtime) | to add. Tool `Args` and Nav3 `NavKey`s are `@Serializable` |
| Testing | JUnit 4, AssertK, Turbine, `kotlinx-coroutines-test`, AndroidX Test, Compose UI test | JUnit 4 and Compose UI test are in the template. See **android-testing** |

Add new dependencies through `libs.versions.toml` only. Never inline a hardcoded version in a build script.

---

## Build & Toolchain

- **Kotlin 2.3.20 or later.** The Koin compiler plugin requires it (the template ships 2.2.10, so bump `kotlin` in the catalog). Koog 1.3.0 is built with Kotlin 2.3.10 and runs with a newer Kotlin; confirm on the first build. When Kotlin changes, re-check that KSP, the Compose compiler plugin, Room and AGP still line up.
- **KSP is for Room only.** Koin uses its compiler plugin, never KSP (see **android-di-koin**).
- **Bytecode target Java 17** (`compileOptions`), because Koog's classes are compiled to it.
- **`BuildConfig`** is on (`buildFeatures { buildConfig = true }`). Debug builds get `ANTHROPIC_BASE_URL` and `ANTHROPIC_AUTH_TOKEN` from the gitignored `local.properties`; release builds get empty strings. See **koog-agents**.
- **minSdk 33.** Anything gated on API ≤ 33 (dynamic color, `POST_NOTIFICATIONS`, `java.time`) is always available. Don't add `SDK_INT` checks or desugaring for it.
- **R8** is configured with AGP 9's `optimization { enable = true }` block on `release`. Keep rules go in `app/src/main/keepRules/*.keep`.
- **Configuration cache is on.** If you write a Gradle task that breaks it, opt out with `notCompatibleWithConfigurationCache`.
- **Clean build after DI refactors.** The Koin compiler plugin checks the graph at build time, and stale results after moving annotated classes are common.

---

## When (and When Not) to Split into Gradle Modules

Stay single-module unless one of these is true:

- A second app consumes the code (Wear, TV, a desktop/KMP target).
- Compile time of `:app` degrades meaningfully.
- A piece needs to be published as a library.

If you do split, the package layout makes it mechanical: `core.*` becomes `:core:domain` / `:core:presentation` / `:core:ui`, each `feature.<name>` becomes `:feature:<name>:domain` / `:data` / `:presentation`, and `di` and `navigation` stay in `:app`. The Koin compiler plugin then has to be applied in every Gradle module that declares definitions, and each module's root `@Module` carries `@Module @Configuration @ComponentScan("its.package")`.

---

## Checklists

### Adding a New Feature

- [ ] Create a `feature.<name>/` package with at least `presentation/` (plus `domain/` and `data/` if needed).
- [ ] Models and interfaces the feature owns go in `feature.<name>.domain`, implementations in `feature.<name>.data`. Anything a second feature needs goes in `core.domain`.
- [ ] Create `<Screen>State`, `<Screen>Action`, `<Screen>Event` (if needed), `<Screen>ViewModel` (`@KoinViewModel`), and one `<Screen>Screen.kt` with both Root and Screen composables.
- [ ] Add a Koin module `<Feature>Module` in `di/` with `@Module @Configuration @ComponentScan("com.mat.todoai.feature.<name>")` (see **android-di-koin**).
- [ ] Add a route and an entry in `navigation` (see **android-navigation**).
- [ ] Add any new dependency to `libs.versions.toml` only.

### Promoting Feature Code to `core.*`

When a second feature needs the same model, interface, helper, or composable:

- [ ] Move the type to the right `core.*` package.
- [ ] Update imports in the original feature.
