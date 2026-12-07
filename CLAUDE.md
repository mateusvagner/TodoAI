# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this app is

TodoAI is a proof-of-concept Android todo app with an AI assistant. It has three screens behind a bottom navigation bar, in this order:

- **List**: shows the todos.
- **Add**: a text field for the task and a date picker for the date it is scheduled for.
- **AI**: a small chat. The assistant can **add** todos, **search** them and give **insights** about the list.

Storage is local (Room). The assistant is built with [Koog](https://docs.koog.ai/) and reads and writes the todos through tools. See `README.md` for the product description.

## Current state (read this first)

Phases 1 and 2 are built and run on the emulator. Navigation 3 is in: the bottom bar with List, Add and AI, and the AI tab keeps its chat across tab switches and rotation. The List screen is built (`TodoListViewModel`, the card and its atoms, D-048). The Add screen is built (`AddTodoViewModel`, D-053 to D-056): a title field, a due-date field that opens the date picker, and a save button. Room 3 and KSP are in: the todo data layer reads and writes Room (D-041 to D-045). The bottom bar is hidden while the keyboard is up, so the AI input sits above the keyboard (D-040, R-022). Back with the keyboard open closes the keyboard first (R-023). What exists:

- **Build**: Kotlin **2.3.20**, AGP 9.4.1 with built-in Kotlin, Compose BOM 2025.12.00, Koin BOM 4.2.2 with the compiler plugin 1.2.1, Koog 1.3.0, Java 17 bytecode, minSdk 33, compileSdk/targetSdk 37, `buildConfig` with the debug-only gateway fields (values from `local.properties`), `INTERNET` permission, `TodoAIApp` with `@KoinApplication`.
- **Core**: `core.domain` (`Result`, `DataError`, `Todo`, `TodoLocalDataSource`, `TodoError` with `validateTitle`), `core.presentation` (`UiText`, `ObserveAsEvents`, `toUiText()`), `core.ui.theme` (`TodoAITheme`, spacing, radius).
- **Assistant**: the chat screen with Clear chat, `AssistantViewModel`, and `KoogTodoAssistant` with the three tools (`add_todo`, `search_todos`, `todo_stats`). The tools read and write todos through `TodoLocalDataSource`, which `RoomTodoDataSource` implements on Room. `maxIterations = 10`.
- **Git**: `main`, with the Phase 1 commit 7f3babf. Pushed to `origin` (`git@github.com:mateusvagner/TodoAI.git`) on 2026-12-07. Commit and push only when asked. Commits use the GitHub noreply address (local `user.email`, D-060).
- `docs/DEVELOPMENT_LOG.md` holds the timeline, the decisions (`D-nnn`), the checks (`V-nnn`) and the risks (`R-nnn`).

Update this section as parts are built.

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

Checked on the Phase 1 and 2 builds (2026-10-16). The evidence is in `docs/DEVELOPMENT_LOG.md`.

1. **Kotlin ≥ 2.3.20 with the rest.** Done for the Koin compiler plugin, the Compose and serialization plugins and AGP 9.4.1 (V-001). Koog 1.3.0 links and runs on Kotlin 2.3.20 (V-002, partly). KSP 2.3.12 and Room 3 are not in the build yet.
2. **Room 3.** Partly (V-004): the `androidx.room3.*` imports, `Room.databaseBuilder<T>(...).setDriver(AndroidSQLiteDriver())`, the in-memory builder and the KSP-generated DAO and database compile, and `RoomTodoDataSourceTest` passes 8 of 8 on the emulator. Still to check: `@ColumnTypeConverter` (not used yet) and that todos survive a restart.
3. **Koin compiler plugin.** Done (V-003): `@KoinApplication` + `startKoin<TodoAIApp>`, `@KoinViewModel` (import `org.koin.core.annotation`, not the Android one), and the `@Singleton` and `@Module` graph for the assistant and the in-memory store. `SavedStateHandle` is not used yet.
4. **Koog `AIAgent` with tools on Android.** Done (V-006 partly, V-007): the agent runs three tools through the gateway, and a tool that throws is reported to the model, not a failed run. See `koog-agents` "Spike first".
5. **Navigation 3.** Partly (V-010): the 1.2.0 and 2.11.0 versions resolve and build, and rotation, tab round trip and Back order pass on the emulator. The bottom bar hides while the keyboard is up, so the AI input sits above it (V-011, D-040). Back with the keyboard open closes the keyboard first (R-023, fixed). Not checked: the ViewModel cleared when a tab is popped.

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
- Provider and model: both Anthropic (Haiku 4.5, `AnthropicModels.Haiku_4_5`) and OpenAI (GPT-5 Mini, `OpenAIModels.Chat.GPT5Mini`) through the same AI gateway and token. `di/AssistantModule` builds an `AssistantLlm` (executor + model) for the provider set in its `provider` line; the agent takes only the `AssistantLlm`, so switching provider changes no agent code. The gateway needs a Bearer token and ends every stream with `data: [DONE]`, so `di/GatewayKoogHttpClient.kt` wraps Koog's HTTP client to handle both.
- Gateway config is read from `local.properties` (gitignored): `ANTHROPIC_BASE_URL` and `ANTHROPIC_AUTH_TOKEN`. They become `BuildConfig` fields in debug builds only; release builds get empty strings, and the assistant answers `NOT_CONFIGURED`. Never print or commit the token. (`local.properties` also has an `ANTHROPIC_API_KEY` that the build doesn't read.)
- The assistant has five tools: `add_todo(title, dueDate)`, `search_todos(query?, from?, to?)`, `todo_stats()`, `complete_todo(id)` and `delete_todo(id)`. The last two take the `#id` that `search_todos` shows. The system prompt carries today's date from the injected `Clock`.
- Koog's API changes between releases. When upgrading, re-check the signatures in `koog-agents` against the new release.

## Architecture (target)

Following `android-module-structure`: `core` plus two feature packages, wired in `di` and started from `TodoAIApp`.

- `core.domain`: `Result` / `Error` / `DataError`, `Todo`, `TodoLocalDataSource`, `TodoError` + `validateTitle`. They live here because both features use them.
- `core.presentation`: `UiText`, `ObserveAsEvents`, `DataError.toUiText()`. `core.ui.theme`: `TodoAITheme`, `TodoAISpacing`, `TodoAIRadius`.
- `feature.todo.data`: Room (`TodoEntity`, `TodoDao`, `TodoDatabase`, mappers) and `RoomTodoDataSource`. `feature.todo.presentation`: the List and Add screens with their ViewModels.
- `feature.assistant.domain`: `TodoAssistant`, `ChatTurn`, `MessageError` + `validateMessage`. `feature.assistant.data`: `KoogTodoAssistant`, the tools, the system prompt, `ErrorMapping.kt`. `feature.assistant.presentation`: the chat screen and `AssistantViewModel`, which owns the transcript.
- `navigation`: the three `NavKey` routes, the saveable tab back stack, `NavDisplay` and the bottom bar. `di`: `CoreModule` (`Clock`), `TodoModule` (Room), `AssistantModule` (the `PromptExecutor`), `GatewayKoogHttpClient.kt`.

Features never depend on each other, and only `navigation` knows every screen. Each assistant tool gets its own dependencies from DI (the todos through `TodoLocalDataSource` in `core.domain`). The assistant takes only the tool list, an `AssistantToolSet` built by `assistantToolSet` in `AssistantModule`. Koin injects a bare `List` as all definitions of its element type, so the list has to be wrapped. Screens only render, and the ViewModels hold all state.

## Suggested build order

1. **Build setup**: Kotlin 2.3.20+, Java 17, KSP, the serialization plugin, Koin plugin and BOM, Room 3, Koog, Navigation 3, test libraries, `buildConfig` and the debug-only gateway fields, `INTERNET` permission. Get an empty app building (see "First-build checks").
2. **Core**: `core.domain` (`Result`, `DataError`, `Todo`, validation), `UiText`, `ObserveAsEvents`, theme tokens (move the template theme into `core.ui.theme`), `TodoAIApp` with `@KoinApplication`, `CoreModule` (`Clock`).
3. **Todos**: Room, `RoomTodoDataSource`, then the Add and List screens with ViewModels and tests.
4. **Navigation**: the three routes, the bottom bar, `NavDisplay`. Replace the template `NavigationSuiteScaffold`.
5. **Assistant**: the gateway wrapper and executor, a spike (`koog-agents`), the tools with tests, `KoogTodoAssistant`, then the chat screen.
6. **Polish**: empty and error states, previews, accessibility, rotation and process-death checks.

## Open decisions

These aren't decided. Ask before building, or pick the proposed default and say so:

- **Complete and delete todos.** Decided (D-048): the list has a done button and a delete button, and delete has no undo (D-049).
- **Past due dates.** Decided (D-053): allowed; the todo shows as overdue. Pass `selectableDates` to the picker if that changes.
- **Assistant with no date.** What does "add buy milk" do without a date? Proposed: the assistant asks for one (the system prompt says so).
- **After saving a todo.** Decided (D-057): a "Todo added" snackbar, the title clears, and the due date resets to today.
- **Chat persistence.** The transcript lives in the ViewModel: it survives tab switches and rotation but not process death or Back from the AI tab. Proposed for a POC: leave it.
- **Model.** The active provider is OpenAI, GPT-5 Mini (set in `AssistantModule`). Haiku 4.5 stopped after `search_todos` without calling `complete_todo` on the device (2026-10-19), so GPT-5 Mini is used for now.
- **API key for release.** A dev-only key from `local.properties` goes into debug builds only. Anyone can extract a key bundled in an APK, so a release build needs a backend proxy (or another key source) before it can call the AI.
