# TodoAI Project Skills

Project-level skills for Claude Code in this repository. Claude Code finds them in `.claude/skills/<name>/SKILL.md` and applies the ones that match the task, so there is nothing to install. Describe what you want ("add a list screen that shows overdue todos") and the matching skills load together.

They describe the **target** architecture. The code in the repo may still be the Android Studio template: `CLAUDE.md` says what exists today.

## The skills

| Skill | Covers |
|---|---|
| `android-module-structure` | Single `:app` module, package layout (`core.*`, `feature.todo.*`, `feature.assistant.*`, `navigation`, `di`), dependency rules, where each kind of code lives, toolchain notes |
| `android-data-layer` | The `Todo` model, `TodoLocalDataSource`, Room 3 (entity, DAO, mappers, date storage, search), `RoomTodoDataSource`, the `TodoAssistant` interface |
| `android-error-handling` | `Result<T, E>`, `DataError`, validation errors, mapping Room and Koog exceptions, `UiText` mapping, cancellation |
| `android-presentation-mvi` | State / Action / Event / ViewModel (`@KoinViewModel`), Root + Screen composables, UI models, `UiText`, `SavedStateHandle` |
| `android-compose-ui` | Stability and recomposition, the Material 3 date picker, the todo list and chat list, bottom bar, edge-to-edge and keyboard insets, previews, accessibility, theme tokens |
| `android-di-koin` | Koin Annotations with the Koin compiler plugin: root modules, `@ComponentScan`, `@Singleton`, `@KoinViewModel`, function builders, `@KoinApplication`, compile-time graph checks |
| `android-navigation` | Navigation 3 for the three tabs: `@Serializable` `NavKey` routes, the saveable back stack, `NavDisplay`, the bottom `NavigationBar` |
| `koog-agents` | Koog on Android: build setup and gotchas, the gateway HTTP wrapper, API key handling, the todo assistant, its tools, the system prompt, exception mapping |
| `android-testing` | JUnit 4 + AssertK + Turbine: ViewModel tests, fakes, a fixed `Clock`, Koog tool tests, Room tests on a device, Compose tests with the robot pattern |

Two **global** skills in `~/.claude/skills/` are used as well:

- `navigation-3`: the Navigation 3 API, recipes and migration guide. `android-navigation` is the project layer on top of it.
- `jetpack-compose-performance`: for profiling and diagnosing recomposition problems.

## How they fit together

```
android-module-structure ── where code lives, dependency direction
        │
        ├── android-data-layer ─── android-error-handling ─── koog-agents
        │        (Room, TodoAssistant interface)   (Result/DataError)   (the agent behind TodoAssistant)
        │
        ├── android-presentation-mvi ── android-compose-ui ── android-navigation
        │        (ViewModels, screens)     (composables, theme)    (tabs, back stack)
        │
        ├── android-di-koin ── wires all of the above
        └── android-testing ── tests all of the above
```

A feature that touches all layers (for example "show overdue todos in the list") typically uses `android-data-layer` (the query), `android-presentation-mvi` (state and ViewModel), `android-compose-ui` (the row), `android-testing` and `android-di-koin` (if a new class needs binding).

## Decisions these skills encode

These were settled up front. Change them deliberately, and update every skill that mentions them:

1. **Koin Annotations through the Koin compiler plugin** (`io.insert-koin.compiler.plugin`, Kotlin 2.3.20 or later). KSP stays in the build for Room only. Never Koin KSP, never `koin-ksp-compiler`, never `org.koin.ksp.generated.*`.
2. **A single `:app` module** with layered packages. A split into Gradle modules is mechanical later (see `android-module-structure`).
3. **JUnit 4 + AssertK + Turbine** for tests. No JUnit 5, no mocking library by default: fakes.
4. **Plain Navigation 3 `entryProvider`**, without `koin-compose-navigation3`.

## Where they came from

The skills were adapted from the sibling project CanvaAI (same toolchain, same Koog gateway, same MVI conventions), with the rules from the [koin-skills](https://github.com/InsertKoinIO/koin-skills) `skills_rework` branch folded into `android-di-koin` in the Annotations style. That branch is unreleased, so the skills are not installed from it, and its Kotzilla runtime-debugging material is left out.

## Keeping them honest

- Code snippets that mention a library API say so when they were not run in this project. Search for "verify" and "unverified" in the skills: those items are checked on the first build or the first assistant spike, and the result is recorded in the skill.
- Library versions live in `gradle/libs.versions.toml`. The skills quote target versions (Koin plugin 1.2.1, Room 3.0.3, Koog 1.3.0, Navigation 3 1.2.0): update the skill when you bump them.
- When a convention changes, change the skill in the same commit as the code.
