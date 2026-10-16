# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this app is

TodoAI is a proof-of-concept Android todo app with an AI assistant. It has three screens behind a bottom navigation bar, in this order:

- **List**: shows the todos.
- **Add**: a text field for the task and a date picker for the date it is scheduled for.
- **AI**: a small chat. The assistant can **add** todos, **search** them and give **insights** about the list.

Storage is local (Room). The assistant is built with [Koog](https://docs.koog.ai/) and reads and writes the todos through tools. See `README.md` for the product description.

## Current state (read this first)

**The repository is still the Android Studio template.** The architecture, skills and decisions below are the plan, and nothing in them has been built or compiled yet. What exists:

- `MainActivity` with a `NavigationSuiteScaffold` demo and an `AppDestinations` enum, and the template theme in `com.mat.todoai.ui.theme` (`Color.kt`, `Theme.kt`, `Type.kt`).
- `app/build.gradle.kts` with AGP 9.4.1 built-in Kotlin, Compose, Java 11 bytecode, minSdk 33, compileSdk/targetSdk 37, R8 `optimization {}`. No `buildConfig`, no serialization plugin.
- `gradle/libs.versions.toml` with Kotlin **2.2.10**, Compose BOM 2025.12.00, activity-compose, lifecycle-runtime-ktx 2.11.0 and JUnit 4. **No Koin, Room, Koog, Navigation 3 or KSP yet.**
- A manifest with no `Application` class and no `INTERNET` permission. `docs/` is empty.
- `local.properties` (gitignored) already holds `ANTHROPIC_BASE_URL` and `ANTHROPIC_AUTH_TOKEN`: the same AI gateway settings CanvaAI uses.

Bring the build up to the target setup first (see "Suggested build order"), and update this section as parts are built.

## Development log

`docs/DEVELOPMENT_LOG.md` is the story of the project: a dated timeline of what was done, the decisions made and why (`D-nnn`), the things not yet verified (`V-nnn`) and the known risks and possible bugs (`R-nnn`). **Keep it current as you work, not at the end:** add a timeline entry when you start, record each decision, update a `V-nnn` when you check it (how, and what you saw), and add any bug or risk you notice. Never write secrets in it. The rules for keeping it are at the top of the file.

## Commands

```bash
./gradlew :app:assembleDebug                      # build debug APK
./gradlew :app:installDebug                       # install on connected device/emulator
adb shell am start -n com.mat.todoai/.MainActivity
./gradlew :app:lintDebug                          # Android Lint

./gradlew :app:testDebugUnitTest                  # JVM unit tests (app/src/test)
./gradlew :app:testDebugUnitTest --tests "com.mat.todoai.feature.todo.presentation.AddTodoViewModelTest"

./gradlew :app:connectedDebugAndroidTest          # Room + Compose UI tests (app/src/androidTest), needs a device
```

No ktlint/detekt/spotless is configured. Kotlin style is `official` (`gradle.properties`).

## Toolchain gotchas

- One Gradle module, `:app`. Android only, package `com.mat.todoai`, minSdk 33, compileSdk/targetSdk 37.
- AGP 9.4.1 uses **built-in Kotlin**: there is no `org.jetbrains.kotlin.android` plugin, only `kotlin.compose` (and `kotlin.serialization` once added). Don't add kotlin-android.
- Gradle 9.6.0, daemon JVM from foojay (`gradle/gradle-daemon-jvm.properties`). Configuration cache is on.
- **Target: Kotlin 2.3.20 or later** (the Koin compiler plugin needs it), bytecode **Java 17** (Koog's classes need it).
- **KSP is for Room only.** Koin uses its compiler plugin, never KSP. After moving annotated classes, do a clean build: stale compile-time DI results are common.
- R8 keep rules go in `app/src/main/keepRules/*.keep`, not `proguard-rules.pro`.
- Declare dependencies only in `gradle/libs.versions.toml`. Target libraries: Koin BOM 4.2.2 and Koin compiler plugin 1.2.1, Room 3.0.3 (`androidx.room3`) with KSP 2.3.12, Koog 1.3.0, Navigation 3 1.2.0 and `lifecycle-viewmodel-navigation3` 2.11.0; tests use JUnit 4, AssertK 0.28.1, Turbine 1.2.1 and `kotlinx-coroutines-test` pinned to the coroutines version the app resolves.
- `TodoAITheme` defaults to `dynamicColor = true`. With minSdk 33 the dynamic-color branch always wins, so the custom scheme in `Color.kt` never appears on a device. Pass `dynamicColor = false` to see custom colors.

## First-build checks

The skills mix library versions nobody has built together yet. On the first build, check and fix in this order, recording what you find in the skill that mentions it:

1. **Kotlin ≥ 2.3.20 with the rest.** Does the Koin compiler plugin 1.2.1, KSP 2.3.12 (for Room 3), the Compose compiler plugin and AGP 9.4.1 all accept the same Kotlin version? Koog 1.3.0 was built with Kotlin 2.3.10: confirm it links.
2. **Room 3.** The skills use `androidx.room3.*`, `Room.databaseBuilder<T>(context, name).setDriver(AndroidSQLiteDriver())`, `@ColumnTypeConverter` and a `Flow`-returning DAO query. Confirm the imports, the in-memory builder used in tests, and that the plugin-generated code compiles.
3. **Koin compiler plugin.** `@KoinApplication` + `startKoin<TodoAIApp>` from `org.koin.plugin.module.dsl`, `@Configuration` root modules, auto-binding to a single interface, and `@KoinViewModel` with a `SavedStateHandle` parameter.
4. **Koog `AIAgent` with tools on Android.** Run the assistant spike described in `koog-agents` ("Spike first") before building the chat screen around it. Also confirm whether a tool that throws fails the run or is reported to the model.
5. **Navigation 3.** The saveable tab back stack and the two entry decorators (`android-navigation` "Checks"): rotation, tab round trip, Back, and the keyboard over the bottom bar.

## Project skills

The skills in `.claude/skills/<name>/SKILL.md` define this project's conventions. Read the relevant one before writing code in that area (`.claude/skills/README.md` has the overview):

| Skill | Covers |
|---|---|
| `android-module-structure` | package layout (`core.*`, `feature.<name>.*`), layering and dependency rules, toolchain |
| `android-data-layer` | `Todo`, `TodoLocalDataSource`, Room 3, `RoomTodoDataSource`, the `TodoAssistant` interface |
| `android-error-handling` | `Result<T, E>`, `DataError`, validation, `toUiText()`, exception mapping |
| `android-presentation-mvi` | State / Action / Event / ViewModel, `Root` + `Screen` composables, `UiText` |
| `android-compose-ui` | stability, date picker, lists, bottom bar, insets, previews, accessibility, theme tokens |
| `android-di-koin` | Koin Annotations (compiler plugin), modules, `@KoinViewModel` |
| `android-navigation` | Navigation 3 routes, tab back stack, `NavDisplay` (project layer on the global `navigation-3` skill) |
| `koog-agents` | Koog setup, gateway wrapper, assistant agent and tools, system prompt, Koog exceptions |
| `android-testing` | JUnit 4 + AssertK + Turbine, fakes, tool tests, Room and Compose tests |

## AI assistant (Koog)

- Built with Koog (https://docs.koog.ai/), version 1.3.0 once it is in the catalog. The `koog-agents` skill is adapted from CanvaAI's verified setup, and it marks what is not yet run in this project.
- Koog code stays in `feature.assistant.data`, with its wiring in `di`. `domain` and `presentation` see only `TodoAssistant` and `ChatTurn`, never `ai.koog.*` types.
- Provider and model: Anthropic through an AI gateway, Haiku 4.5 (`AnthropicModels.Haiku_4_5`). The shared `PromptExecutor` is provided in `di/AssistantModule`. The gateway needs a Bearer token and ends every stream with `data: [DONE]`, so `di/GatewayKoogHttpClient.kt` wraps Koog's HTTP client to handle both.
- Gateway config is read from `local.properties` (gitignored): `ANTHROPIC_BASE_URL` and `ANTHROPIC_AUTH_TOKEN`. They become `BuildConfig` fields in debug builds only; release builds get empty strings, and the assistant answers `NOT_CONFIGURED`. Never print or commit the token. (`local.properties` also has an `ANTHROPIC_API_KEY` that the build doesn't read.)
- The assistant has three tools: `add_todo(title, dueDate)`, `search_todos(query?, from?, to?)` and `todo_stats()`. The system prompt carries today's date from the injected `Clock`.
- Koog's API changes between releases. When upgrading, re-check the signatures in `koog-agents` against the new release.

## Architecture (target)

Following `android-module-structure`: `core` plus two feature packages, wired in `di` and started from `TodoAIApp`.

- `core.domain`: `Result` / `Error` / `DataError`, `Todo`, `TodoLocalDataSource`, `TodoError` + `validateTitle`. They live here because both features use them.
- `core.presentation`: `UiText`, `ObserveAsEvents`, `DataError.toUiText()`. `core.ui.theme`: `TodoAITheme`, `TodoAISpacing`, `TodoAIRadius`.
- `feature.todo.data`: Room (`TodoEntity`, `TodoDao`, `TodoDatabase`, mappers) and `RoomTodoDataSource`. `feature.todo.presentation`: the List and Add screens with their ViewModels.
- `feature.assistant.domain`: `TodoAssistant`, `ChatTurn`, `MessageError` + `validateMessage`. `feature.assistant.data`: `KoogTodoAssistant`, the tools, the system prompt, `ErrorMapping.kt`. `feature.assistant.presentation`: the chat screen and `AssistantViewModel`, which owns the transcript.
- `navigation`: the three `NavKey` routes, the saveable tab back stack, `NavDisplay` and the bottom bar. `di`: `CoreModule` (`Clock`), `TodoModule` (Room), `AssistantModule` (the `PromptExecutor`), `GatewayKoogHttpClient.kt`.

Features never depend on each other, and only `navigation` knows every screen. The assistant reaches the todos through `TodoLocalDataSource` in `core.domain`, bound in DI. Screens only render, and the ViewModels hold all state.

## Suggested build order

1. **Build setup**: Kotlin 2.3.20+, Java 17, KSP, the serialization plugin, Koin plugin and BOM, Room 3, Koog, Navigation 3, test libraries, `buildConfig` and the debug-only gateway fields, `INTERNET` permission. Get an empty app building (see "First-build checks").
2. **Core**: `core.domain` (`Result`, `DataError`, `Todo`, validation), `UiText`, `ObserveAsEvents`, theme tokens (move the template theme into `core.ui.theme`), `TodoAIApp` with `@KoinApplication`, `CoreModule` (`Clock`).
3. **Todos**: Room, `RoomTodoDataSource`, then the Add and List screens with ViewModels and tests.
4. **Navigation**: the three routes, the bottom bar, `NavDisplay`. Replace the template `NavigationSuiteScaffold`.
5. **Assistant**: the gateway wrapper and executor, a spike (`koog-agents`), the tools with tests, `KoogTodoAssistant`, then the chat screen.
6. **Polish**: empty and error states, previews, accessibility, rotation and process-death checks.

## Open decisions

These aren't decided. Ask before building, or pick the proposed default and say so:

- **Complete and delete todos.** The brief only has add, list and search. Should the list let the user tick a todo as done or delete it? The model has `isDone` and `setDone` ready for it. Proposed: a done checkbox in the list, no delete.
- **Past due dates.** Can a todo be scheduled in the past? Proposed: allow it (it shows as overdue), and pass `selectableDates` to the picker if that changes.
- **Assistant with no date.** What does "add buy milk" do without a date? Proposed: the assistant asks for one (the system prompt says so).
- **After saving a todo.** Proposed: a snackbar, and clear the title and keep the date. The alternative is switching to the List tab.
- **Chat persistence.** The transcript lives in the ViewModel: it survives tab switches and rotation but not process death or Back from the AI tab. Proposed for a POC: leave it.
- **Model.** Haiku 4.5 is proposed. A bigger model only if tool use is unreliable.
- **API key for release.** A dev-only key from `local.properties` goes into debug builds only. Anyone can extract a key bundled in an APK, so a release build needs a backend proxy (or another key source) before it can call the AI.
