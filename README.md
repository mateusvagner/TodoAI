# TodoAI

A proof-of-concept Android todo app with an AI assistant. You can add todos by hand, or ask the assistant to add them, find them and tell you what to focus on.

TodoAI is a learning and exploration project. It tries out a modern Android stack (Room, Koog, Navigation 3, Koin Annotations) on a small app with a clear job, and it doubles as a testbed for how an LLM agent can work on an app's own data through tools.

> **Status: preparing to build.** The repository is still the Android Studio template, with the architecture, conventions and project skills written down and agreed. See [Project status](#project-status).

## What it does

The app has three screens behind a bottom navigation bar.

| Tab | What it does |
|---|---|
| **List** | Shows your todos with their due dates. Overdue ones stand out. |
| **Add** | A text field for the task and a date picker for the day you plan to do it. |
| **AI** | A small chat with an assistant that works on your list. |

### The assistant

The assistant is an AI agent that can use three tools on your list:

- **Add** a todo: *"Remind me to call the dentist next Tuesday."*
- **Search** the list by words and by date: *"What do I have this week?", "Find everything about the trip."*
- **Get insights** from it: *"What's overdue?", "Am I overloaded on Friday?", "What should I do first?"*

It knows today's date, so relative dates ("tomorrow", "end of the month") work. It only says something was added when the app really saved it, and it asks for a date when you don't give one.

## Tech stack

| Concern | Choice |
|---|---|
| Language and UI | Kotlin, Jetpack Compose, Material 3 |
| Local storage | [Room 3](https://developer.android.com/jetpack/androidx/releases/room3) |
| AI agent | [Koog](https://docs.koog.ai/) (JetBrains), Anthropic model through an AI gateway |
| Navigation | [Navigation 3](https://developer.android.com/guide/navigation/navigation-3) |
| Dependency injection | [Koin Annotations](https://insert-koin.io/docs/quickstart/android-annotations) with the Koin compiler plugin |
| Presentation | MVI (State / Action / Event), `ViewModel`, `StateFlow` |
| Tests | JUnit 4, AssertK, Turbine, Compose UI tests |
| Build | Gradle 9, AGP 9 (built-in Kotlin), version catalog; minSdk 33 |

## How it is put together

One Android module, `:app`, with the code organised in layers by package:

```
com.mat.todoai
├── core/            shared domain types (Todo, Result, DataError), UiText, theme
├── feature/
│   ├── todo/        Room storage, the List and Add screens
│   └── assistant/   the Koog agent, its tools, the chat screen
├── navigation/      routes, bottom bar, NavDisplay
└── di/              Koin modules, the AI gateway client
```

The dependency direction is `presentation → domain ← data`. Screens only render state, ViewModels talk to domain interfaces, and only the data layer knows about Room or Koog. The assistant reads and writes todos through the same `TodoLocalDataSource` the screens use, so what the AI adds shows up in the list straight away, because the list observes the database.

## Getting started

Once the build setup is done (see below), you need:

- Android Studio with a recent Android SDK (compileSdk 37) and a device or emulator running Android 13 (API 33) or later.
- For the assistant, AI gateway settings in `local.properties` (this file is gitignored, never commit it):

  ```properties
  ANTHROPIC_BASE_URL=<your gateway's base URL>
  ANTHROPIC_AUTH_TOKEN=<your token>
  ```

  They are compiled into **debug** builds only. Without them the app still builds and the List and Add screens work, but the assistant answers that it isn't configured.

```bash
./gradlew :app:installDebug          # build and install
./gradlew :app:testDebugUnitTest     # unit tests
```

Release builds can't call the AI yet: a key bundled in an APK can be extracted, so a release build needs a backend proxy first.

## Project status

What exists: the Android Studio template (a Compose activity with a navigation-suite demo and the Material 3 theme), the build configuration for AGP 9, the gateway settings in `local.properties`, and a set of [project skills](.claude/skills/README.md) that describe the target architecture and conventions.

What is next, in order: bring the build up to the target stack, the core types, Room and the Add and List screens, Navigation 3, then the assistant (starting with a spike to check Koog's agent with tools on Android), and finally polish. The details are in [CLAUDE.md](CLAUDE.md), which also lists the version combinations to verify on the first build and the product questions that are still open (can a todo be completed or deleted, can it be scheduled in the past, and so on).

## Working with Claude Code

This repo is set up for [Claude Code](https://claude.com/claude-code):

- [`CLAUDE.md`](CLAUDE.md): the app, its current state, commands, toolchain gotchas, the build order and the open decisions.
- [`.claude/skills/`](.claude/skills/README.md): the project's conventions as skills (module structure, data layer, error handling, MVI, Compose UI, Koin, navigation, Koog agents, testing). Claude reads the relevant ones before writing code in that area.
