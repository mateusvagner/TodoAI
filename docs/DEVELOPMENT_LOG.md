# TodoAI Development Log

The story of how TodoAI is being built: what was done and why, the decisions made, what still has to be verified, and the bugs and risks we know about. It is a living document. **Whoever works on the project (a person or a Claude session) keeps it current, as things happen, not at the end.**

## How to keep this log

- **Timeline** is append-only and dated. One entry per session or phase: what was done, what happened, surprises, dead ends. Add the entry when the work starts and extend it as you go, so a crash still leaves a record.
- **Decisions** get the next free `D-nnn` id. Say who decided (the user, or Claude as a proposal), why, what else was considered, and where it is written down. Never delete a decision: if it changes, mark the old one *Superseded by D-nnn* and add the new one.
- **To verify** items (`V-nnn`) are claims we have not checked. When you check one, change its status and add a dated line saying how and what you saw. Keep the evidence short and honest: "passed", "failed: …", "partly: …". If a check couldn't be run (no device, no network), say that instead of leaving it open silently.
- **Risks and known bugs** (`R-nnn`) are things that may be wrong or that behave in a way someone could call a bug. Add them when you notice them, even if you don't fix them. When fixed or accepted, change the status, don't delete.
- Never write secrets here: no tokens, no `local.properties` values, no full prompts.
- When a fact here changes the code's conventions, update the matching skill in `.claude/skills/` and `CLAUDE.md` too.

Status words: **Locked** (the user decided), **Proposed** (Claude's suggestion, not separately confirmed), **Temporary** (on purpose, to be replaced), **Superseded**; for checks: **Open**, **Verified**, **Failed**, **Partly**.

---

## Timeline

### 2026-10-16, session 1: project skills and project docs

**Starting point.** The repository was the Android Studio template (package `com.mat.todoai`, Kotlin 2.2.10, no Koin, Room, Koog or Navigation 3). The project already had a set of generic Android/KMP architecture skills in `.claude/skills/`. The brief: a POC todo app with three screens behind a bottom bar (List, Add, AI chat), Room, Koog agents, Navigation 3 and Koin Annotations. The task was to review the skills and adapt them to this project.

**What the review found.** The generic skills assumed a different project: a multi-module Gradle layout, JUnit 5, Koin's classic DSL, Compose Navigation 2, and no Room, Koog or Navigation 3 content. The skills README listed six skills and an `android-navigation` skill that didn't exist in the folder.

**What was done.**
1. The four architecture decisions were taken one by one with the user (D-001 to D-004).
2. The user pointed to the `InsertKoinIO/koin-skills` repository. On `main` it only has a migration skill. A `skills_rework` branch has the Annotations material, but it is unreleased, not self-contained, and leans on Kotzilla (the Koin maintainers' commercial runtime-debugging tool). This corrected an earlier claim of mine that the repo had only one skill. Decision: don't install it, fold its rules into `android-di-koin` (D-006).
3. A sibling project, `/Users/mateusvagner/Dev/CanvaAI` (same toolchain, same AI gateway, same MVI conventions), turned out to have verified Koog 1.3.0 setup and a working gateway wrapper. The user chose it as the baseline (D-005).
4. Nine skills were written or adapted, plus `.claude/skills/README.md`, `CLAUDE.md` and the root `README.md`: `android-module-structure`, `android-data-layer`, `android-error-handling`, `android-presentation-mvi`, `android-compose-ui`, `android-di-koin`, `android-testing` (adapted) and `android-navigation`, `koog-agents` (new).
5. A cross-check pass compared package names, class names, `DataError` members, the `TodoLocalDataSource` signatures, versions and skill cross-references, and fixed three inconsistencies (an `AddTodoEvent` variant, a missing `AssistantEvent` definition, a missing `Clock` parameter in a Koin example).

**Not done on purpose.** No build file was changed and nothing was compiled. CanvaAI's `conventional-commits` skill was not copied (not requested, and the folder is not a git repository). Several earlier fetches of Koog and Room docs were interrupted by the user; the Koog facts come from CanvaAI's verified skill and the Room 3 facts from the docs, unrun.

**Dead ends and surprises.** A few documentation fetches returned nothing or a 404 (Koin annotation docs pages); the koin-skills shared references were used instead. A small Python helper failed on an f-string with a backslash and was rewritten.

**Next.** A chat-first spike: a single chat screen with a Koog agent (Phase 1, no tools), then the three todo tools on a temporary in-memory todo store (Phase 2). See D-015.

### 2026-10-16, session 2: chat-first spike

**Starting point.** Repository still the template. Brief: Phase 1 = build setup and one chat screen with a Koog agent and no tools; Phase 2 = three tools over a temporary in-memory store. Out of scope: Room, KSP, Navigation 3, bottom bar, List and Add screens.

**Step 1: build setup.** Catalog and Gradle files changed: Kotlin 2.2.10 → 2.3.20 (D-019), Koin BOM 4.2.2 and compiler plugin 1.2.1, Koog 1.3.0, serialization plugin, lifecycle `viewmodel-compose` and `runtime-compose` on 2.11.0, AssertK 0.28.1, Turbine 1.2.1, `kotlinx-coroutines-test` pinned to 1.10.2 (D-020). Java 17 bytecode, `buildConfig = true`, debug-only `ANTHROPIC_*` fields read from `local.properties` (key names only checked, no values printed). Manifest gets `INTERNET` and `android:name=".TodoAIApp"`. `./gradlew :app:dependencies --configuration debugRuntimeClasspath` resolved in 10 s: `kotlinx-coroutines-core` resolves to 1.10.2 (V-014 verified for dependency resolution; the build still to run).

**Step 2: code (Phase 1).** Written per the skills: `core.domain` (Result, DataError), `core.presentation` (UiText, ObserveAsEvents, DataError.toUiText), `core.ui.theme` (template theme moved, TodoAISpacing, TodoAIRadius), `feature.assistant.domain` (TodoAssistant, ChatTurn, MessageError), `feature.assistant.data` (KoogTodoAssistant, toAgentInput, Phase 1 system prompt, toDataError), `feature.assistant.presentation` (state, actions incl. Clear chat, events, ChatMessageUi, AssistantViewModel, AssistantScreen with Root and previews), `di` (CoreModule, AssistantModule, GatewayKoogHttpClient.kt), `TodoAIApp`, `MainActivity` (template `NavigationSuiteScaffold`, `AppDestinations` and `Greeting` removed). Template `ui/theme` moved to `core/ui/theme`; the unused template icons `ic_home`, `ic_favorite`, `ic_account_box` were deleted with `AppDestinations`.

**Step 3: first build.** `./gradlew :app:assembleDebug` failed once, on a missing `onFailure` import in `AssistantViewModel`. After that it passed. The Koin compiler plugin ran without `[KOIN-…]` errors and wrote its output under `org/koin/plugin`. First-build API differences found in the Koog 1.3.0 sources (recorded as D-021, D-022): `MultiLLMPromptExecutor` takes a `Map<LLMProvider, LLMClient>`, not a single client as the skill snippet shows. `AnthropicLLMClient(apiKey, settings, httpClientFactory)` exists as a secondary constructor, as the skill says. The Koog snippets in `koog-agents` need fixing; that is part of the skill update after the device tests.

**Step 4: unit tests.** `./gradlew :app:testDebugUnitTest`: 27 tests, all passed (the template `ExampleUnitTest` plus 26 new: `AssistantViewModelTest` 6, `AgentInputTest` 5, `ErrorMappingTest` 10, `AssistantSystemPromptTest` 2, `MessageErrorTest` 3). The results XML was read to confirm the tests really ran.

**Step 5: lint.** `./gradlew :app:lintDebug`: 0 errors, 15 warnings. One of them was mine (`PluralsCandidate` on the message-length string) and was fixed. The rest are template leftovers or version notices, recorded as R-014 and R-015.

**Step 6: install and launch.** `installDebug` on the emulator `Pixel_9_35` (Android 15, API 35). `am start` brought the app up with no `FATAL` or `AndroidRuntime` lines in logcat. A screenshot shows the Assistant screen: top bar with "Clear chat", the empty-state text, the input and a disabled send icon. This is a launch smoke test only. The conversation checks (real replies, memory, airplane mode, rotation, Clear while thinking, keyboard gap) are left to the user and are not marked as verified here.

**Step 7: the user's device test.** The user tested Phase 1 on the emulator and reported it working. The reply language was wrong (Portuguese for English messages), so the prompt was changed (D-027) and the tests rerun. The user did not itemise the other checks: V-005 is marked Verified on that report, and airplane mode, rotation, Clear while thinking and the keyboard gap stay Open.

**Step 8: git.** The repository was missing, so `git init -b main` (D-028). The `conventional-commits` skill was adapted to TodoAI's scopes and breaking-change cases. `.claude/settings.local.json` is ignored (per-user permissions). The first commit is Phase 1. Before staging, the gateway values in `local.properties` were searched for in the staged files: no hits.

### 2026-10-16, session 2 (continued): Phase 2, tools over an in-memory store

**Starting point.** Phase 1 committed as 7f3babf. Brief: three tools (`add_todo`, `search_todos`, `todo_stats`) over a temporary in-memory store, unit tests, device conversation checks against the real gateway, the V-007 throwing-tool check, and the log updated as the work goes.

**What was built.** `InMemoryTodoDataSource` (D-029, temporary). `AddTodoTool`, `SearchTodosTool`, `TodoStatsTool`, `ToolSupport.kt` (`parseIsoDate`, `TodoError.reason()`) and `TodoToolRegistry.kt` (`todoToolRegistry(todos, clock)`). `KoogTodoAssistant` now takes the todos and the clock, sets `maxIterations = 10`, and uses the full system prompt, which names the three tools and today's date (D-030, D-031).

**Errors met and fixed.** The first `SearchTodosTool` draft used types that don't exist (`LocalDate??`, `Optional.NONE`), rewritten with `parseIsoDate`. `AssistantSystemPromptTest` referenced a missing `FakeTodos`; it now uses `FakeTodoLocalDataSource`. The secret scan's `git grep` had its arguments in the wrong order once; rerun with `--cached -F -l -e` gave 0 hits.

**Tests and lint.** `./gradlew :app:testDebugUnitTest`: 56 tests, 0 failures, 0 skipped (counted from the results XML). `./gradlew :app:lintDebug`: 0 errors, 14 warnings, the template and dependency-version notices of R-014 and R-015. Both were rerun after the last code change (the probe removal and the empty-state string).

**Device conversation.** Emulator `Pixel_9_35`, one chat session, one process, so the store held only what this session added. Each reply was checked against the expected store state, with today as Friday 2026-10-16:

| # | Message | Reply (short) | Check |
|---|---|---|---|
| 1 | add buy milk tomorrow | Done. "buy milk" is due 2026-10-17 | correct |
| 2 | add call the dentist next Friday | Done. "call the dentist" is due 2026-10-23 | correct: the Friday after today |
| 3 | what do I have this week? | only buy milk | correct: the dentist is next week |
| 4 | how many are overdue? | none | correct |
| 5 | give me a summary of my list | 2 open, both within 7 days, both listed | correct |
| 6 | add pay rent | asks "When should 'pay rent' be due?", nothing saved | correct (R-011) |
| 7 | add x for 31 February | refuses, asks for a valid date | correct: the tool's message reached the model |
| 8 | what can you help me with? | capability list, no tool call | correct. The bubble reads "what can yo": adb typing dropped the last characters, not checked as an app bug |
| 9 | how many todos do I have in total? | "You have 2 todos total, ..." | matches the store; the rest of the reply was not read |

Tool calls were not read from the logs, so which tool ran for each reply is inferred from the replies (V-006). Latency was not measured; each reply appeared within the 14–18 s wait used for the screenshots.

**V-007 check.** A temporary tool `probe_failure` whose `execute` throws `IllegalStateException`. Asked to "call the probe_failure tool now", the run did not fail: the reply said the tool failed with the error, and logcat shows the exception logged once. The probe file and its registration were removed, then the app was rebuilt, tested, linted and relaunched.

**Other finding.** The empty-state text still said the tools were "not connected yet", the Phase 1 wording. Changed in `strings.xml`; the device shows the new text.

**Not done or not verified.** The last bubble of a long reply stays clipped under the input row until the user scrolls (R-018, not fixed). Airplane mode, rotation and the keyboard gap are still open (V-011). Replies were checked on one day only (R-020).

**Next.** Room replaces `InMemoryTodoDataSource` (V-004, R-019), then the List and Add screens, then Navigation 3.

### 2026-10-16, session 2 (continued): a second provider, OpenAI

**Change.** A second prompt executor for OpenAI, through the same AI gateway and the same token (`ANTHROPIC_AUTH_TOKEN`; no new key). `AssistantLlm` (`feature/assistant/data`) wraps the executor and the model, and `KoogTodoAssistant` receives one `AssistantLlm` without naming a provider. `AssistantModule` keeps both providers and builds the one named by `private val provider` (D-032). Anthropic stays. The provider is set to Anthropic in the code.

**Build.** `assembleDebug`, `testDebugUnitTest` (56 pass, 0 fail) and `lintDebug` (0 errors, 14 warnings). The Koin plugin compiled the graph with no errors.

**Device, the same message on both providers: "add buy milk tomorrow".**
- OpenAI (GPT-4o-mini through the gateway): the tool ran and the todo was added for 17 October. The reply came back in Portuguese: "Adicionei "buy milk", com vencimento em 17 de outubro de 2026." This breaks the reply-language rule (D-027). Open as R-021.
- Anthropic (Haiku 4.5): the tool ran and the reply was in English: "Done! I've added "buy milk" to your list for tomorrow, October 17th."

Typing after a relaunch twice did not reach the field. Retried, with a screenshot checked before sending. Not an app fault found.

**Not done.** The provider is a compile-time choice (one line in `AssistantModule`). A switch on the screen would need a setting and was not built. The OpenAI language fix is not made: the prompt or the model choice has to change for both providers, then be re-tested.

**Next.** Decide the OpenAI language fix (R-021), then Room (V-004, R-019).

### 2026-10-16, session 2 (continued): fixing the OpenAI reply language

**Change.** The system prompt's language rule now has its own paragraph near the top, with an example, and the zone ID in the prompt is replaced by the UTC offset (D-035). The unit test checks the new wording. The OpenAI model moved from GPT-4o-mini to GPT-5 Mini (D-034).

**Build.** `assembleDebug`, `testDebugUnitTest` (56 pass, 0 fail) and `lintDebug` (0 errors, 14 warnings), before and after the provider was set back.

**Device, same message "add buy milk tomorrow", same prompt:**
- GPT-4o-mini (with the old prompt): Portuguese reply. Still Portuguese with the stronger prompt.
- GPT-4.1 mini: no reply within 28 s on the thinking indicator. The model is not on the user's list, and no error line appeared in logcat. Not investigated further.
- GPT-5 Mini: English reply to the English message ("Added: buy milk — 2026-10-17"). Portuguese message "adicione leite amanhã" got a Portuguese reply ("Adicionado: elite — 2026-10-17"). adb dropped the "l" when typing, which explains "elite"; the reply matches what the app received.
- Anthropic (Haiku 4.5), with the new prompt: English reply, correct date ("Done. "buy milk" is due tomorrow, 2026-10-17.").

**Not separated.** The stronger prompt alone did not fix GPT-4o-mini, and the model change alone was not tested with the old prompt. What fixed GPT-5 Mini is therefore the model plus the prompt together.

**Next.** Room (V-004, R-019).

### 2026-10-16, session 2 (continued): decisions on the provider and the prompt

The app is left with the provider set to Anthropic, as the user asked.

### 2026-10-16, session 3: Navigation 3, bottom bar and placeholder tabs

**Starting point.** Last commit 4ec5285, not changed here. The app shows only `AssistantRoot` (no navigation). Brief: Navigation 3 1.2.0 and `lifecycle-viewmodel-navigation3` 2.11.0; three routes (List, Add, AI) behind a Material 3 `NavigationBar`; placeholder List and Add screens with one line of text; the AI chat unchanged; unit tests for the tab back stack; device checks of tabs, rotation, Back and the keyboard. No Room, no KSP, no assistant changes, no commit.

**Step 1: dependencies.** Added Navigation 3 1.2.0 and `lifecycle-viewmodel-navigation3` 2.11.0 to the catalog and `app/build.gradle.kts`. Koin's `koin-androidx-compose` stays; `koin-compose-navigation3` not added (D-004). Resolved and built with no changes to the versions.

**Step 2: navigation package.** `navigation/Routes.kt` (three `@Serializable` `NavKey`s and the `TopLevelDestination` enum), `BackStackExtensions.kt` (`switchTo` and `goBack` on `MutableList<NavKey>`, D-037), `TodoAINavigation.kt` (Scaffold with a `NavigationBar`, `NavDisplay` with both entry decorators, `entryProvider`). Tab icons are vector drawables (`ic_list`, `ic_add`, `ic_assistant`, D-038); labels come from `strings.xml`. First compile error: `entry` is a member of the `entryProvider` builder, not a top-level import. Removing the import fixed it.

**Step 3: placeholders and host.** `feature/todo/presentation`: `ListRoot`/`ListScreen` and `AddRoot`/`AddScreen`, both on a shared `PlaceholderText` (D-039). `MainActivity` now calls `TodoAINavigation()`. The AI screen code is unchanged.

**Step 4: tests and lint.** `BackStackExtensionsTest`, 8 tests. `./gradlew :app:testDebugUnitTest`: 64 tests, 0 failures (56 before, plus 8). `./gradlew :app:lintDebug`: 0 errors, 14 warnings, the same count as before.

**Step 5: device, emulator `Pixel_9_35`, Android 15, 1080×2424.** `installDebug`, then launch. No `FATAL` or `AndroidRuntime` line in logcat at any step.
- Launch: the first capture showed the splash screen; the next capture (about 4 s later) showed the List tab.
- List and Add: the placeholder line sits in the middle; the bar shows List, Add, AI with the current tab highlighted.
- Switching: List → Add → AI works. One capture 2 s after a tap on AI still showed Add with a pressed indicator on AI; a capture 5 s later showed the AI tab. Timing of the capture, not a fault found.
- Chat survives tab switches: "hello there" sent on the AI tab, the real gateway replied. Away to List and back to AI: the same transcript was there.
- Rotation (AI tab, chat present): landscape shows the transcript, input and bar with no overlap. Back in portrait the transcript is intact. The first landscape capture was black (taken 3 s after rotating); the next one, 4 s after rotating, showed the layout.
- Back, from AI with stack [List, Add, AI]: Back went to Add, then to List. From [AI, List], Back went to AI, and Back from AI left the app (the launcher came to the front).
- Keyboard in the AI tab: **failed**, see V-011 and R-022. With the keyboard open (IME frame y 2193–2424, 231 px tall), the input stayed where it was with the keyboard closed, and the bottom bar stayed between the input and the keyboard.

**Not checked.** A Back with the keyboard open (the keyboard had closed on rotation before the first Back, not checked again). The chat being cleared on Back from AI (not re-entered after popping). The Add field: none exists yet, so the "typed title survives" check is not possible. Rotation on the List and Add tabs. A release build.

**Step 6: keyboard fix (R-022).** Cause, as far as it was tested: the bottom bar's height stays in the outer Scaffold's padding while the keyboard is up, so the AI input never reaches the keyboard's top. Change: the bar is not composed while `WindowInsets.isImeVisible` is true (D-040). Insets were not changed. The first try (no change to the Scaffold) is not a separate experiment.
- Device, emulator `Pixel_9_35`, 12:08: with the keyboard open, the bar is gone, and the input sits just above the keyboard (input bottom about y 2144, keyboard top y 2193). The gap is the screen padding, not the bar.
- Back with the keyboard open, on [List, AI]: the tab popped to List and the keyboard closed. Android usually closes the keyboard first. This is R-023.
- `testDebugUnitTest`: 64 tests, 0 failures. `lintDebug`: 0 errors, 14 warnings. A `@OptIn(ExperimentalLayoutApi)` was needed for `isImeVisible`.

**Step 7: Back with the keyboard open (R-023), fixed.** `onBack` hides the keyboard (`LocalSoftwareKeyboardController`) while the IME is up, and only pops the tab otherwise. Device, emulator: on AI with the keyboard up, the first Back hid the keyboard and stayed on AI (`mInputShown=false`); the second Back popped to List. `testDebugUnitTest`: 64 pass, 0 fail. `lintDebug`: 0 errors, 14 warnings. Not checked: Back with the keyboard up on the List tab (no input there).

**Step 8: auto-scroll to the last message (R-018), fixed.** `AssistantScreen`'s `Transcript` scrolls to the newest item, then moves it so its bottom edge meets the viewport bottom. The effect is keyed on `state.messages.size` and `state.isThinking`, because the item count stays the same when a reply lands. First try, keyed only on the item count, left a short reply cut off under the input. Device, emulator: a long reply ends fully above the input; a short reply ("hi") ends fully above the input. `testDebugUnitTest`: 64 pass. `lintDebug`: 0 errors, 14 warnings. Not committed.
### 2026-10-16, session 4: Room 3 and the todo data layer

**Starting point.** Phase 2 read and wrote todos through `InMemoryTodoDataSource` (D-029). Brief: add Room 3, build the todo data layer, and say whether a repository and per-tool DI make sense.

**What was done.**
1. Build: Room 3.0.3 (`room3-runtime`, `room3-compiler`) and KSP 2.3.12 in the catalog, KSP applied to `:app` for Room only. Both versions were confirmed on Google's and Maven Central's repositories. Room 3 brings `sqlite-framework` 2.7.0 in transitively, which provides `AndroidSQLiteDriver`, so no extra driver artifact was added.
2. `feature.todo.data`: `TodoEntity` (due date as epoch day), `TodoDao` (observe, get, insert, search with optional filters, setDone), `TodoDatabase` (version 1, `exportSchema = false`), `TodoMappers`, and `RoomTodoDataSource`, the only `TodoLocalDataSource`, annotated `@Singleton`.
3. DI: `TodoModule` provides the database (`todoai.db`, `AndroidSQLiteDriver`) and the DAO as singletons.
4. `InMemoryTodoDataSource` and its test were deleted (D-043). Its behaviour tests now run against Room in `RoomTodoDataSourceTest` (on a device), and the mapping rules in `TodoMappersTest` (JVM).

**What happened.** The first compile failed on two things, both mine: `RoomTodoDataSource` had no `@Singleton`, so the Koin plugin could not bind `TodoLocalDataSource`; and public `TodoModule` builders exposed the internal Room types. Both fixed (the builders are `internal` now, D-044). KSP generated `TodoDao_Impl` and `TodoDatabase_Impl` without errors.

**Checks.** `assembleDebug` passes. `testDebugUnitTest`: 12 suites, 59 tests, all passed, read from the XML. On the emulator `Pixel_9_35` (API 35), `RoomTodoDataSourceTest`: 8 of 8 passed. The app installed and launched with no `FATAL EXCEPTION`. Opening the AI tab resolved the graph down to Room with no crash, and the assistant screen rendered. Not checked: data surviving a process restart, and the assistant writing a todo to Room through the gateway. Both need a chat run on a device.

**Answers to the review questions** (kept in the chat, not decided here): no repository yet (D-042); the tools should get their own dependencies through DI when a fourth tool or a non-todo dependency arrives. Not built, so it is Proposed in the chat only.

### 2026-10-16, session 4 (continued): per-tool DI, and an open question about the device run

**What was done.** Each tool is a `@Singleton` that declares only its own dependencies: `AddTodoTool(todos)`, `SearchTodosTool(todos)`, `TodoStatsTool(todos, clock)`. `AssistantModule.assistantTools(...)` collects them into one list, and `KoogTodoAssistant` takes that list and `Clock`. It no longer takes `TodoLocalDataSource`. `TodoToolRegistry.kt` is deleted (D-046). `assembleDebug` passes, and the JVM tests pass (59 of 59, read from the XML). The Koin plugin's compile-time graph check accepted the new wiring.

**Device run, and what it does not prove.** Reinstalled on `Pixel_9_35`. Sending "Add buy milk due 2026-10-20" got the reply "Todo added: buy milk, due 2026-10-20". Afterwards: (1) the app's data directory had no `databases` folder and no `todoai.db`, and the process had no open database handle; (2) "List all my todos" answered "buy milk, due 2026-10-20", which may have come from the chat history the model is given, not from a search. So the reply does not show the add reached Room. (3) The app showed "TodoAI isn't responding" twice on opening the AI tab (once after a fresh install, once after a restart). The host was under load (load average about 6), and the system's own processes also dropped frames, so this may be emulator load. No thread dump was possible (no root). Open: whether the tool calls run and whether the database file is written to the app's storage. Next checks: a Room probe on the device that writes through `databaseBuilder` (not the in-memory builder) and reads the file back, and a temporary Koog event log for tool calls.

### 2026-10-16, session 4 (continued 2): the empty tool list, and the fix

**Found.** A temporary log showed the assistant's tool list was empty (`list=[]`), and Koog logged no tool execution. The model had no tools, so it answered "Added" and "Todo added" without writing anything. Cause: Koin injects a `List<T>` constructor parameter as "every definition of `T`", not as the list a function builder returns. No definition of `ToolBase` exists, so the list was empty. The earlier "buy milk" and "probe" replies were never saved, and the search that found "buy milk" answered from the chat history.

**Fix (D-047).** `AssistantToolSet` wraps the list. `AssistantModule.assistantToolSet(...)` returns it, and `KoogTodoAssistant` injects that type. The temporary logging and the probe test are removed.

**Device checks (Pixel 9 emulator, API 35).**
- On-disk Room (`OnDiskRoomProbeTest`, a file database in the app's storage, written, closed, reopened and read back): passed. The file `todoai.db` exists in the app's `databases` folder after the chat.
- Tool calls after the fix: `list=[add_todo, search_todos, todo_stats]`, and `add_todo` and `search_todos` both started.
- Restart: the app was force-stopped, relaunched, and asked "List all my todos" with no chat history. The reply was "probe three, due 2026-10-23", from the `search_todos` tool. Persistence across a restart is verified.
- Not checked: the Koin graph at runtime beyond this path, and a failing tool call on the device.

**Status.** R-011 is fixed for the cause found here (the model had no tools). V-004 is verified for the on-disk file and restart. V-006 is verified: tool calls run on the device.

### 2026-10-19: the List screen

**What was done.** The List tab is built: a header with the open and done counts, a card per todo with a done button, the title and due date, an "Overdue" badge when a todo is past its date and still open, and a delete button. An empty state and an error state. `TodoListViewModel` maps `observeTodos()` to `TodoListState` with `stateIn`, and its actions call `setDone` and the new `deleteTodo`. Room re-emits after each write, so the list updates itself. The atoms are `TodoCard`, `TodoDoneButton`, `TodoTexts`, `OverdueBadge` and `TodoDeleteButton` in `TodoCard.kt`, and `ListHeader`, `TodoList`, `EmptyTodos` and `CenteredMessage` in `TodoListScreen.kt`. The `PlaceholderText` stays for the Add tab. The old `ListScreen.kt` is removed.

**Data layer.** `TodoLocalDataSource.deleteTodo(id)` is new, with a `DELETE` query in `TodoDao` and `RoomTodoDataSource`, and the fake gets it too.

**Checks.** Unit tests pass (V-018). The Room tests pass on the emulator (V-019). On the emulator with five seeded rows, the screen was checked by screenshot and by taps: the done toggle and delete both work and the counts update (V-020). The seed was written into the app's database through `run-as`, because the device has no `sqlite3`.

**Next.** The Add screen, then a dark-theme and large-font check (V-021), and an undo for delete if it is wanted (R-026).


### 2026-10-19: assistant tools for completing and deleting

**What was done.** The user asked whether the assistant could mark a todo done or delete one. It could not: it had three tools. Added `complete_todo(id)` and `delete_todo(id)`, both `SimpleTool`s built by Koin with only `TodoLocalDataSource`, using the existing `setDone` and `deleteTodo`. A shared `findTodo` in `ToolSupport.kt` checks the id first, so the tools say "No todo #n" instead of pretending. The tool set, the system prompt and `AssistantSystemPromptTest` now name all five tools.

**Checks.** Unit tests for both tools (done, already done, unknown id, read failure, delete keeps the others) and the full unit suite pass: 16 classes, 0 failures.

### 2026-10-19: the assistant completes and deletes on the device

**Found.** With Haiku 4.5, asking to mark a todo done ran `search_todos` and then stopped with "Now I'll mark it as done." (twice, with and without a prompt rule telling it to finish in the same reply). No `complete_todo` call. The tools were in the installed build (the dex contains them).

**Change.** `AssistantModule` now uses GPT-5 Mini (`AssistantProvider.OpenAi`). The prompt rule "finish the job in the same reply" stays, and `AssistantSystemPromptTest` checks it.

**Device checks (Pixel 9 emulator).** Add: "Call the dentist" created. Mark done: `search_todos` then `complete_todo` with id 3, and the database shows it done. Delete: `search_todos` then `delete_todo` with id 3, and the row is gone. The replies were "\"Call the dentist\" marked done." and "\"Call the dentist\" deleted."

**Not checked.** The Haiku behaviour is not fixed: it may come back if the provider changes again. A tool-use check in the agent loop would make it robust across models (not done).

### 2026-10-20: the Add screen

**What was done.** The Add tab is a title field, a due-date field that opens a Material 3 date picker (starting on the current due date, UTC midnight in and out), and an "Add todo" button. `AddTodoViewModel` validates the title with `validateTitle` (the message comes from a new `TodoError.toUiText()`), saves through `TodoLocalDataSource.addTodo`, and sends a snackbar. The placeholder composable is removed.

**Checks.** `./gradlew :app:testDebugUnitTest`: 77 tests, 0 failures (five new in `AddTodoViewModelTest`: blank title, save with trim and picked date, failed save, process-death restore, and the start date). On the Pixel 9 emulator: type, pick Oct 25, save, the snackbar shows, the title clears, and the todo is on the List tab as "Oct 25, 2026" (V-023).

**Next.** The rest of V-023, and a keyboard-gap check on the Add field (R-022 applies here too).

### 2026-10-20 (later): title placeholder and the date reset

**What was done.** The title field shows "e.g. Buy milk" as a placeholder (`add_todo_title_hint`). Material shows it only while the field is focused and empty, with the label floating. After a save the due date resets to today (D-057), so the picked date no longer carries over; `AddTodoViewModel` takes the `Clock` as a property for this. The unit test for the save now asserts today's date.

**Checks.** `./gradlew :app:testDebugUnitTest`: 77 tests, 0 failures. On the Pixel 9 emulator: the placeholder shows with the field focused. Save with Oct 25 shows "Todo added", clears the title, and the due date shows Oct 20.

### 2026-12-02: the new message was sent to the agent twice

**What was seen.** The payload sent to the model had the last user message twice: once under "Earlier in this conversation" and again as "The user's new message". Not `toAgentInput()`: it drops the last turn and lists the rest as history, which is correct for a list that ends with the new message once.

**Cause.** In `AssistantViewModel.send()` the `conversation` line had been moved below the `_state.update` that appends the user message to the transcript, but it still added `ChatTurn(User, text)` on top of `state.messages`. So the new turn was in the list twice (R-028). The same uncommitted edit also changed `toAgentInput()` to `appendLine("The user's new message: $current")`, which dropped the blank line before it and added a trailing newline, and broke `AgentInputTest`.

**Fix.** `send()` now builds the conversation from the updated `state.messages` alone (its last entry is the new message), and `toAgentInput()` gives its old output again (blank line, no trailing newline). New test: the first message reaches the assistant exactly once.

**Checks.** Before the fix, `./gradlew :app:testDebugUnitTest --tests "com.mat.todoai.feature.assistant.*"`: 52 tests, 2 failed (`the transcript given to the assistant contains the earlier turns`, `earlier turns are listed before the new message`). After: `./gradlew :app:testDebugUnitTest`: 78 tests, 0 failures; the results XML shows `AssistantViewModelTest` 7 and `AgentInputTest` 5 run, none skipped. Not rerun on the device or against the gateway.

### 2026-12-07: secrets check before the first GitHub push

**Why.** The user wants to push the repository to GitHub and asked for a check that no key, token or other private data is in it.

**What was checked.** All 136 tracked files and every commit on both branches (`main`, `fix/assistant-duplicate-message`; no stashes or tags). Common key formats (Anthropic, OpenAI, AWS, Google, GitHub, Slack, private keys, JWTs): no match. The actual `local.properties` values (the gateway token, the unused API key, the gateway URL and its host, and the first 12 characters of each key) were searched for in the working tree and with `git log --all -S`, without printing them: none was ever committed. `local.properties`, `.claude/settings.local.json`, `.idea/` and the build folders are ignored and untracked. Release builds get empty gateway strings.

**What was found.** The work email was in `.idea/misc.xml`, committed in the first commit and untracked in D-058 (R-029). The same email is the author of every commit. `/Users/mateusvagner/Dev/CanvaAI` appears in this log and in the `koog-agents` skill: it shows the macOS username and a sibling project's name, judged low risk and left as is.

**Done.** Preventive `.gitignore` lines for files that don't exist yet (D-059). Checked with `git ls-files -ci --exclude-standard`: no tracked file becomes ignored. The user then asked to clean the history as well (R-029); that needs their GitHub noreply address, which can't be looked up here (`gh` is not installed).

**History rewrite (D-060).** The user gave the GitHub noreply address. A `git bundle` of every ref and a patch of the uncommitted changes were saved first (session scratchpad, not durable). The uncommitted changes were stashed, then `git filter-branch` rewrote both branches: `.idea/` removed from every commit's index, and the work email replaced by the noreply address as author and committer. `git-filter-repo` isn't installed, so the built-in command was used. The stash was popped, and the restored diff was byte-identical to the patch. The branches' commit email is now the noreply address in this repo's local git config, so the next commit doesn't bring the work email back.

**Checks after the rewrite.** All 14 commits have the noreply address as author and committer. No commit has a `.idea/` file. `git log --branches -p --format=fuller` has no match for the work email's domain. Both branch tips have the same files as before (`git diff` against `refs/original` was empty). Commit subjects and author dates match the old list one to one. `refs/original/*` was then deleted so it can't be pushed. The old objects stay in the local reflog until git prunes them; nothing reaches them from a branch, so a push doesn't send them. Every hash changed: `46df2b1` is now `7f3babf` and `f4b3073` is now `4ec5285`; `CLAUDE.md` and this log were updated.

**First push.** The user created `github.com/mateusvagner/TodoAI` and asked for the push. The remote was empty (`git ls-remote`: no refs). `origin` is `git@github.com:mateusvagner/TodoAI.git` (SSH, authenticated as `mateusvagner`). `main` (`eed2a3a`) and `fix/assistant-duplicate-message` (`cd3ee54`, already merged into `main`) were pushed with upstream tracking. Checked after the push: the remote refs match the local ones, all 16 commits on `origin/main` use the noreply address, and no ignored or secret file is in its tree. The provider switch in `AssistantModule.kt` stays uncommitted.


| Id | Decision | Status | Why / alternatives | Written in |
|---|---|---|---|---|
| D-001 | **DI with Koin Annotations through the Koin compiler plugin** (`io.insert-koin.compiler.plugin`, Kotlin ≥ 2.3.20). KSP stays in the build for Room only. | Locked | The user chose it. Alternatives: Koin's KSP annotations processor, Koin's classic DSL. The compiler plugin checks the graph at compile time, so no `checkModules()` tests. | `android-di-koin` |
| D-002 | **A single `:app` module** with layered packages (`core.*`, `feature.<name>.{domain,data,presentation}`, `navigation`, `di`). | Locked | The user chose it. Alternative: a Gradle module per feature and layer (the generic skills). Packages make a later split mechanical. | `android-module-structure` |
| D-003 | **JUnit 4 + AssertK + Turbine**, fakes instead of mocks. | Locked | The user chose it. The template and Compose UI tests already use JUnit 4. Alternative: JUnit 5 (generic skills). | `android-testing` |
| D-004 | **Plain Navigation 3 `entryProvider`**, no `koin-compose-navigation3`. | Locked | The user chose it. A Root composable gets its ViewModel with `koinViewModel()`. | `android-navigation`, `android-di-koin` |
| D-005 | **CanvaAI's adapted skills are the baseline** (including `koog-agents` and the CLAUDE.md shape). | Locked | CanvaAI has a verified Koog 1.3.0 setup on the same gateway. | all skills |
| D-006 | **Do not install the unreleased koin-skills plugin**; its rules are folded into `android-di-koin`, Annotations style. Kotzilla material left out. | Locked | The `skills_rework` branch is unreleased, not self-contained, and promotes a commercial tool. | `android-di-koin` |
| D-007 | `Todo`, `TodoLocalDataSource`, `TodoError` and `validateTitle` live in **`core.domain`**. Features never depend on each other. | Proposed | The assistant needs the todos, and the List/Add screens too. A feature-to-feature dependency would break the layering. The Room implementation is bound in DI. | `android-module-structure`, `android-data-layer` |
| D-008 | **`TodoAssistant.reply(conversation)` is stateless**: the ViewModel owns the transcript and passes it in on each call. | Proposed | Conversation state can't drift out of sync when a ViewModel is recreated, and `KoogTodoAssistant` can be a `@Singleton`. | `android-data-layer`, `android-presentation-mvi` |
| D-009 | **A fresh `AIAgent` per reply, history flattened into the input string** (last 20 turns). | Proposed | Simplest correct option on a stateless agent. Koog's `ChatMemory`, or an `AIAgentConfig` prompt, are unverified alternatives. Fallback if `AIAgent` + tools misbehaves: CanvaAI's own loop over `PromptExecutor.executeStreaming`. | `koog-agents` |
| D-010 | **Tab back stack = `rememberNavBackStack` + `switchTo` (move the tab to the end)**, not the `common-ui` recipe's `TopLevelBackStack`. | Proposed | The recipe uses `remember`, so rotation would reset the selected tab. With no sub-routes, per-tab stacks aren't needed. Keeps every visited tab alive, so the chat survives tab switches. Consequence: Back on the AI tab discards the chat (R-001). | `android-navigation` |
| D-011 | **Assistant tools return a short message string** for bad arguments and for storage failures. They don't throw. | Proposed | Koog may report a thrown tool exception to the model rather than fail the run, which is unverified (V-007). A message lets the model correct itself or tell the user. | `koog-agents`, `android-error-handling` |
| D-012 | **Dates**: stored as epoch day (`Long`) in Room; the Material 3 date picker's UTC-midnight millis are converted in the ViewModel with `ZoneOffset.UTC`; "today" always comes from an injected `Clock`. | Proposed | The picker works in UTC, so the device zone gives an off-by-one day west of UTC. An injected `Clock` makes the logic testable. | `android-data-layer`, `android-presentation-mvi`, `android-compose-ui` |
| D-013 | **Model: Haiku 4.5 (`AnthropicModels.Haiku_4_5`) through the AI gateway**, with `GatewayKoogHttpClientFactory` (Bearer auth, drops the `[DONE]` SSE line). | Proposed | Copied from CanvaAI, where it was verified on a device. The assistant makes a few small tool calls, not deep reasoning. Koog 1.3.0 has no Haiku 5.x constant. | `koog-agents` |
| D-014 | **Gateway settings come from `local.properties` into debug-only `BuildConfig` fields**; release builds get empty strings and the assistant answers `NOT_CONFIGURED`. | Temporary | Anyone can extract a key bundled in an APK. A release build needs a backend proxy before it can call the AI (still open). | `koog-agents`, `CLAUDE.md` |
| D-015 | **Chat-first spike**: Phase 1 is a single chat screen with a Koog agent and no tools; Phase 2 adds the three real tools over a **temporary `InMemoryTodoDataSource`** behind `TodoLocalDataSource`. Phase 2 starts only after Phase 1 works. Includes a "Clear chat" top-bar action as a testing aid. | Locked | The user asked to test the agent and the integration first, with a chat screen. The two-phase split, the tools and the in-memory store were Claude's proposal, accepted with "let's adjust". The in-memory store lets `AIAgent` + `ToolRegistry` be tested without Room, and Room replaces it later by changing one binding. | session prompt |
| D-016 | **Assistant replies are plain text**, no markdown rendering. | Proposed | The chat UI shows plain text, so the system prompt says so. | `koog-agents` |
| D-017 | **Screens don't take the Scaffold's `innerPadding`.** The host (`MainActivity`, later `NavDisplay`) applies it once and consumes it; screens with a text input add only `imePadding()`. | Proposed | Avoids double-counting the bottom bar's inset, and lets Navigation 3 replace the host without touching a screen. | `android-navigation`, `android-compose-ui` |
| D-018 | `conventional-commits` skill from CanvaAI **not copied**. | Proposed | Not requested, and the folder is not a git repository. | n/a |
| D-019 | **Kotlin 2.2.10 → 2.3.20** in the version catalog. | Proposed | Claude, to meet the Koin compiler plugin's minimum (2.3.20). The build with AGP 9.4.1, the Compose plugin and the serialization plugin passed on this version. Alternative: stop and report (the brief allowed it if the build failed; it did not). | `gradle/libs.versions.toml` |
| D-020 | **`kotlinx-coroutines-test` pinned to 1.10.2**, the version `debugRuntimeClasspath` resolves (`kotlinx-coroutines-core` 1.9.0 → 1.10.2). | Proposed | Claude, following the brief. Lint reports 1.11.0 as available; not changed. | `gradle/libs.versions.toml` |
| D-021 | **`MultiLLMPromptExecutor` takes `Map<LLMProvider, LLMClient>`** in Koog 1.3.0 (`ai.koog.prompt.executor.llms`). The `koog-agents` snippet `MultiLLMPromptExecutor(client)` does not compile. Used: `MultiLLMPromptExecutor(mapOf(LLMProvider.Anthropic to client))`. | Proposed | Found in the 1.3.0 sources. Fix the skill (step 9). | `AssistantModule`, `koog-agents` |
| D-022 | **`AnthropicLLMClient(apiKey, settings, httpClientFactory)` exists** as a secondary constructor in 1.3.0, as the skill says. The primary constructor takes a `KoogHttpClient`. | Proposed | Checked in the 1.3.0 sources. | `AssistantModule` |
| D-023 | **Screen insets**: `MainActivity` applies the `Scaffold` padding once and calls `consumeWindowInsets`. `AssistantScreen` has its own `Scaffold` (top bar and snackbar) with `contentWindowInsets = WindowInsets(0)` and the top bar's `windowInsets = WindowInsets(0)`, then adds `imePadding()`. | Proposed | Keeps the status bar from being counted twice, and keeps `AssistantRoot` free of insets. The keyboard gap still needs a device check (V-011). | `MainActivity`, `AssistantScreen.kt` |
| D-024 | **Phase 1 system prompt** says the todo tools are not connected, so the assistant cannot read or change the list and must say so. It gives today's date, weekday and zone, and asks for brief plain-text replies in the user's language. | Proposed | The brief's wording. Phase 2 replaces it with the full prompt. | `AssistantSystemPrompt.kt` |
| D-025 | **Clear chat** is a text button in the top bar (`AssistantAction.OnClearClick`). It cancels the reply job and empties the transcript but keeps the typed input. | Proposed | Testing aid, per the brief. Text rather than an icon, so it reads without an icon guess. | `AssistantViewModel`, `AssistantScreen.kt` |
| D-027 | **The reply language follows the user's latest message.** The first prompt said "in the user's language", and the assistant answered in Portuguese to English messages (device check, user report). The prompt now says "same language as the user's latest message, even if the time zone or the app suggests another language". | Proposed | Found by the user on the emulator. The time zone (America/Sao_Paulo) probably pulled the model towards Portuguese. Unit test checks the wording. A device re-check is still the user's. | `AssistantSystemPrompt.kt` |
| D-026 | **Send icon** is a vector drawable (`ic_send.xml`), not `material-icons-extended`. The template's unused icons (`ic_home`, `ic_favorite`, `ic_account_box`) were deleted with `AppDestinations`. | Proposed | Per the brief and the `android-compose-ui` skill. | `res/drawable` |
| D-028 | **Git repository on `main`**, started in session 2. Each phase is committed when it works, with the `conventional-commits` skill (adapted to TodoAI scopes). `.claude/settings.local.json` is ignored. | Proposed | The user asked to save progress. Alternative: no version control until Phase 2. Commits are made only when asked. | `.gitignore`, `.claude/skills/conventional-commits` |
| D-029 | **`InMemoryTodoDataSource` is a temporary `TodoLocalDataSource`**: a singleton over a `MutableStateFlow` with ids from an `AtomicLong`. | Superseded by D-043 | Lets the tools and the agent run before Room. Room replaced it on 2026-10-16 (D-043). Until then, lost on process death and on each install (R-019). | `feature/todo/data/InMemoryTodoDataSource.kt` |
| D-030 | **Tools are registered in one place**: `todoToolRegistry(todos, clock)`, and the system prompt names the same three (a unit test checks the two lists match). The agent has `maxIterations = 10`. | Superseded by D-046 | One list to change when a tool is added (now `assistantTools` in `AssistantModule`). Ten iterations allow several tool calls in one reply without a loop running on. The number is a guess; it was not measured. | `TodoToolRegistry.kt`, `AssistantSystemPromptTest`, `KoogTodoAssistant` |
| D-031 | **Tool results are short strings written for the model.** A bad date, an empty title, a backwards date range or a storage failure each come back as a "Not added: …" or "could not be read" message, never as an exception (extends D-011). The search returns at most 50 lines and says how many it left out. | Proposed | The model can correct itself or report the failure. The wording is part of the contract: the system prompt only lets the assistant say "added" when the tool says so. | `AddTodoTool.kt`, `SearchTodosTool.kt`, `TodoStatsTool.kt` |
| D-032 | **The assistant wraps a model and its executor in `AssistantLlm`.** The agent takes it and never names a provider. `AssistantModule` holds both providers (`anthropicPromptExecutor`, `openAiPromptExecutor`) and builds one, chosen by `AssistantProvider`. | Proposed | Lets the model change without changing the agent (the user's request, to show Koog's model wrapping). A switch on the screen is not built; the choice is one line in DI. | `feature/assistant/data/AssistantLlm.kt`, `di/AssistantModule.kt` |
| D-033 | **OpenAI uses the same gateway base URL and token as Anthropic**: `OpenAILLMClient` with `OpenAIClientSettings(baseUrl = ANTHROPIC_BASE_URL)` and `GatewayKoogHttpClientFactory`. Model: `OpenAIModels.Chat.GPT4oMini`. | Proposed (model superseded by D-034) | The user asked for the same token. It works through the gateway (V-017). GPT-4o-mini is Koog 1.3.0's cheap "Fast" model with tool support; chosen without measuring, and other models were not tried. | `di/AssistantModule.kt` |
| D-034 | **OpenAI model: GPT-5 Mini** (`OpenAIModels.Chat.GPT5Mini`), replacing GPT-4o-mini from D-033. | Proposed | GPT-4o-mini replied in Portuguese to an English message under the same prompt. GPT-4.1 mini did not return within 28 s and is not on the user's list. GPT-5 Mini replied in the message's language, in both directions (one message each). The user's list includes it. | `di/AssistantModule.kt` |
| D-035 | **The system prompt states the reply language first, and gives the UTC offset instead of the zone ID.** The language rule has its own paragraph with an example. | Proposed | The zone ID `America/Sao_Paulo` pulls the model towards Portuguese. The stronger wording alone did not fix GPT-4o-mini; with GPT-5 Mini it works. The two changes were not tested separately. | `feature/assistant/data/AssistantSystemPrompt.kt` |
| D-036 | **The navigation host is `navigation/TodoAINavigation.kt`**: it owns the bottom bar, the `NavDisplay`, the entry list and the Scaffold padding. `MainActivity` only calls it. | Proposed | Keeps every feature out of the other features' way, as the module rules say, and gives one place for back and tabs. A screen never takes `innerPadding` (D-017 still holds). | `navigation/TodoAINavigation.kt`, `MainActivity.kt` |
| D-037 | **The tab back stack is two extensions on `MutableList<NavKey>`**: `switchTo` (move the tab to the top, keep visited tabs) and `goBack` (pop the top tab, never the last). | Proposed | Plain lists, so unit tests run on the JVM with no Compose. `goBack` leaves the first tab alone, so Back from List goes to the system's own Back and exits (device check). The skill's version was typed on `NavBackStack`; the list form is the same behaviour. | `navigation/BackStackExtensions.kt`, `BackStackExtensionsTest.kt` |
| D-038 | **Tab icons are hand-written vector drawables** (`ic_list`, `ic_add`, `ic_assistant`) with the labels from `strings.xml` ("List", "Add", "AI"). No `material-icons-extended`. | Proposed | Per the brief and `android-compose-ui`. The three paths are simple shapes; a designer may replace them later. | `res/drawable`, `res/values/strings.xml` |
| D-039 | **The List and Add placeholders have no ViewModel and no state.** `ListRoot`/`AddRoot` only render `ListScreen`/`AddScreen`, both with one line of text. | Temporary | The brief asked for no state, no Room and no data calls. A ViewModel comes with the Room work. | `feature/todo/presentation` |
| D-040 | **The bottom bar is not composed while the keyboard is up** (`WindowInsets.isImeVisible`). | Proposed | The bar's height stayed in the outer padding, so the AI input never reached the keyboard. Hiding the bar is what the skill intended ("the bar hidden behind the keyboard"). Cost: the bar disappears while typing; nothing is lost. Not tried: changing the Scaffold insets. | `navigation/TodoAINavigation.kt` |
| D-041 | **Room 3.0.3 with KSP 2.3.12, for Room only.** The database runs on `AndroidSQLiteDriver` (the platform SQLite, from `sqlite-framework`, which Room 3 brings in). The file is `todoai.db`, built in `TodoModule`. | Proposed | The brief asked for Room. The driver is the one the data-layer skill names. `BundledSQLiteDriver` would pin a SQLite version, which a POC does not need. Versions checked on Google's and Maven Central's repositories, 2026-10-16. | `gradle/libs.versions.toml`, `app/build.gradle.kts`, `di/TodoModule.kt` |
| D-042 | **No repository.** `RoomTodoDataSource` is the only `TodoLocalDataSource`, and the ViewModels and tools use the interface. A `TodoRepository` would only forward calls. | Proposed | A repository earns its place when there is coordination: a second source (remote, sync), a cache or a fallback. Today there is none. When a remote source comes, the repository goes in `core.domain` beside the interface, and the data sources keep their names. | `core/domain/TodoLocalDataSource.kt`, `feature/todo/data` |
| D-043 | **`InMemoryTodoDataSource` is deleted** (supersedes D-029). Its behaviour tests run against Room in `RoomTodoDataSourceTest` (on a device), and its mapping rules in `TodoMappersTest` (JVM). | Proposed | A second store kept around would invite a silent switch back. Its tests cover the same contract, now on Room. | `androidTest/.../RoomTodoDataSourceTest.kt`, `test/.../TodoMappersTest.kt` |
| D-044 | **Room types stay `internal`**: `TodoEntity`, `TodoDao`, `TodoDatabase`, the mappers and `RoomTodoDataSource`. The `TodoModule` builders are `internal` too, because they expose those types (Kotlin rejects a public function that exposes an internal type). | Proposed | Enforces "Room types stay in `data`" at compile time. Only DI sees `RoomTodoDataSource`, through the interface. | `feature/todo/data`, `di/TodoModule.kt` |
| D-045 | **Due dates are stored as epoch days (`Long`)**, and the `Todo` model keeps `LocalDate`. No TypeConverter. | Proposed | Sorting and date-range filters run in SQL. Dates before 1970 have negative epoch days, and a test covers them. | `TodoEntity.kt`, `TodoMappers.kt` |
| D-047 | **The tool list is a wrapper, `AssistantToolSet`, not a bare `List`.** `AssistantModule.assistantToolSet(...)` returns it, and `KoogTodoAssistant` injects it. | Proposed | Koin resolves a `List<T>` parameter as every definition of `T`, which is empty here. Found on the device (the tool list was `[]`, and no tool ran). | `feature/assistant/data/AssistantToolSet.kt`, `di/AssistantModule.kt` |
| D-046 | **Each tool is a Koin singleton, and the assistant takes the tool list.** `AddTodoTool`, `SearchTodosTool` and `TodoStatsTool` each declare only their own dependencies. `AssistantModule.assistantTools(...)` builds the list (now `assistantToolSet`, see D-047). `KoogTodoAssistant` depends on that list and `Clock`, not on `TodoLocalDataSource`. `todoToolRegistry` is deleted. | Proposed | The assistant depends on what it does, not on the store. A new tool is a class plus one parameter in `assistantTools`. The alternative (a hand-built registry) grows the assistant's constructor with every tool's dependency. | `feature/assistant/data/*Tool.kt`, `KoogTodoAssistant.kt`, `di/AssistantModule.kt` |

---
| D-048 | **The list can mark a todo done and delete it.** The done control is an icon button, and delete is an icon button on each card. | Locked | The user asked for both. This settles the CLAUDE.md open question "Complete and delete todos" (the proposal there was done only). | `feature/todo/presentation/TodoCard.kt`, `TodoListViewModel.kt`, `TodoLocalDataSource.deleteTodo` |
| D-049 | **Delete happens at once, with no confirmation and no undo.** | Proposed | Keeps the card simple. The alternative is an Undo snackbar, which needs a restore that keeps the id, a new data-layer call. | `TodoListViewModel.kt` |
| D-050 | **`TodoUi` decides "overdue" and formats the date**; the composables only render it. | Proposed | The rule is testable without Compose (`TodoListViewModelTest`), and the screen has no logic. | `feature/todo/presentation/TodoUi.kt` |
| D-051 | **The assistant can complete and delete todos, by id.** `complete_todo(id)` and `delete_todo(id)` take the `#id` that `search_todos` shows. The system prompt allows delete only when the user asks for it. | Proposed | The user asked for both. The id is the only handle the model has after a search. A title match could hit the wrong todo. | `feature/assistant/data/CompleteTodoTool.kt`, `DeleteTodoTool.kt`, `ToolSupport.kt`, `di/AssistantModule.kt` |
| D-052 | **The assistant uses GPT-5 Mini.** Haiku 4.5 announced the change without calling `complete_todo`. | Locked | The user chose the switch after the failure. Haiku is kept as one line in `AssistantModule`. | `di/AssistantModule.kt`, `CLAUDE.md` |
| D-053 | **A todo can be due in the past.** It shows as overdue in the list. The picker has no `selectableDates` limit. | Locked | The user chose this from the open question in CLAUDE.md. Blocking past dates would be a `selectableDates` change in `DueDatePickerDialog`. | `feature/todo/presentation/AddScreen.kt`, `AddTodoViewModel.kt` |
| D-054 | **After saving, a "Todo added" snackbar shows, the title clears and the picked date stays.** The form does not switch to the List tab. | Superseded by D-057 | The user chose this from the open question in CLAUDE.md. | `feature/todo/presentation/AddTodoViewModel.kt` |
| D-055 | **Save is enabled unless a save is running.** A blank title is rejected on tap or on the keyboard's Done, with "Type a title first" under the field. | Proposed | The skill's `canSave` would disable Save on a blank title, so the error would never show from the button. Showing the error keeps one path for both inputs. | `AddTodoState.kt`, `AddTodoViewModel.kt` |
| D-057 | **After saving, the due date goes back to today** (the clock's day), not the last picked day. The title clears, and the snackbar shows as before. Supersedes D-054's date rule. | Locked | The user asked for it on 2026-10-20. | `feature/todo/presentation/AddTodoViewModel.kt` |
| D-056 | **The title and the picked date are saved in `SavedStateHandle`.** A process death restores them; the chat and the list are not affected. | Proposed | The skill's process-death rule for form fields. Tested in `AddTodoViewModelTest`. | `AddTodoViewModel.kt` |
| D-058 | **`.idea/` is not committed.** The whole folder is in `.gitignore` and was untracked (2026-12-02). | Proposed | Nine files were waiting to be committed, and the one already tracked (`misc.xml`, from the first commit) held 1,259 lines of device-picker data. Personal: `misc.xml` (email, IDE session), `deploymentTargetSelector.xml` (emulator path). Misleading: `compiler.xml` (Java 25 from the IDE's JDK, the build is Java 17), `detekt.xml` (the IDE plugin is on, no Detekt is set up). The rest are defaults Android Studio recreates, and the build reads none of them. Alternative: keep `gradle.xml`, `vcs.xml` and the inspection profile as shared settings. | `.gitignore` |
| D-059 | **`.gitignore` also ignores `.kotlin/`, `*.jks`, `*.keystore`, `.env` and `google-services.json`** (2026-12-07). | Locked | The user chose it after the secrets check before the first GitHub push. None of these files exists yet. `.kotlin/` is the folder Kotlin 2.x creates for daemon and error files; the rest are signing keys and secrets a release build or a Firebase setup would add. | `.gitignore` |
| D-060 | **Commits use the GitHub noreply address, and the history was rewritten before the first push** (2026-12-07). `.idea/` is gone from every commit, every author and committer email is the noreply address, and this repo's local `user.email` is set to it. | Locked | The user chose it so that the work email isn't public on GitHub. Nothing had been pushed, so new hashes break nobody's clone. Alternative: push as is, since the email was already on every commit. | local `.git/config`, git history |

## To verify

Nothing below has been run in TodoAI yet. Claims marked "from CanvaAI" were verified there, on a device, against the same gateway.

| Id | What to check | Status | Notes |
|---|---|---|---|
| V-001 | Kotlin ≥ 2.3.20 builds together with the Koin compiler plugin 1.2.1, the Compose compiler plugin and AGP 9.4.1 (plus KSP 2.3.12 and Room 3 later). | Verified (Kotlin part) | 2026-10-16: `./gradlew :app:assembleDebug` and `lintDebug` pass on Kotlin 2.3.20 with the Koin plugin 1.2.1, the Compose plugin, the serialization plugin and AGP 9.4.1. KSP and Room not in this slice. |
| V-002 | Koog 1.3.0 (built with Kotlin 2.3.10) links on Kotlin 2.3.20+. | Partly | 2026-10-16: links and compiles on Kotlin 2.3.20 (`koog-agents-android` 1.3.0). Not yet exercised on a device: the first run is the user's device test. |
| V-003 | Koin plugin APIs as written in `android-di-koin`: `@KoinApplication` + `startKoin<TodoAIApp>` from `org.koin.plugin.module.dsl`, `@Configuration` root modules with `@ComponentScan`, auto-binding to a single interface, `@Singleton` function builders, `@KoinViewModel` with a `SavedStateHandle` parameter. | Verified (Phase 1 scope) | 2026-10-16: the plugin compiles the graph with no `[KOIN-…]` errors and writes its output (`org/koin/plugin`). `@KoinApplication` + `startKoin<TodoAIApp>` runs, and `AssistantRoot` gets `AssistantViewModel` through `koinViewModel()` on the emulator: the app launched with no crash. `@KoinViewModel` needs `org.koin.core.annotation.KoinViewModel` (the `org.koin.android.annotation` import does not work). `SavedStateHandle` not used yet. |
| V-004 | Room 3 APIs as written in `android-data-layer`: `androidx.room3.*`, `Room.databaseBuilder<T>(context, name).setDriver(AndroidSQLiteDriver())`, `@ColumnTypeConverter`, a `Flow`-returning DAO query, the in-memory builder in tests, and KSP 2.3.12 compatibility. | Verified | Session 4 (continued 2): an on-disk file database written, reopened and read back (probe test, passed), and the todo still there after a force-stop, found by the assistant's `search_todos`. 2026-10-16, emulator `Pixel_9_35` (API 35): the `androidx.room3` and `androidx.sqlite.driver.AndroidSQLiteDriver` imports, `Room.databaseBuilder` with `setDriver`, `Room.inMemoryDatabaseBuilder`, the `Flow`-returning DAO query and the KSP 2.3.12 build all compile and run. `RoomTodoDataSourceTest`: 8 of 8 passed on the device. Not checked: `@ColumnTypeConverter` (no converter is used), and data surviving a process restart. |
| V-005 | A plain no-tools `AIAgent(...).run(...)` works on Android through the gateway at Koog 1.3.0. | Verified (user test) | 2026-10-16: the user tested Phase 1 on the emulator and reported the replies working. Reply language fixed in D-027. Claude did not run this call; the user's test is the evidence. |
| V-006 | `AIAgent` **with** `ToolRegistry { tool(...) }` and `maxIterations` compiles and runs on Android at Koog 1.3.0, and the gateway accepts the tool-use request. | Verified | Session 4 (continued 2): the tool list was empty until D-047 (no tool ran). After the fix, `add_todo` and `search_todos` start and read from the tool-start log. 2026-10-16, emulator: `AIAgent` with `ToolRegistry` runs on Android through the gateway. Across the nine device messages, replies match the store for adds (`add_todo`), searches and the stats summary. The calls themselves were not read from the logs, so which tool ran is inferred from the replies. |
| V-007 | Does a tool that **throws** fail the whole run, or is it reported to the model as a failed call? | Verified | 2026-10-16, emulator: a temporary probe tool that throws `IllegalStateException` did not fail the run. Koog reported the error to the model, which told the user: "The probe_failure tool failed with the error: probe failure on purpose!". Logcat shows the exception logged once. One tool, one run: a tool that fails repeatedly, or a model that retries, was not tested. The probe was removed afterwards. D-011 stays as the defence. |
| V-008 | Koog's `ChatMemory` (`ai.koog:agents-features-memory`) is published for Android and works. | Open | An alternative to D-009, not needed for the spike. |
| V-009 | `ai.koog:agents-test` (`getMockExecutor`, `mockLLMAnswer`, `mockTool`) resolves in an Android unit-test classpath. | Open | Not used in Phase 2: tools are tested directly and the agent on a device. 2026-10-16: no check run. |
| V-010 | Navigation 3: versions 1.2.0 and `lifecycle-viewmodel-navigation3` 2.11.0 exist and are stable, and the saveable tab back stack behaves as described (rotation, tab round trip, Back order, ViewModel cleared when a tab is popped). | Partly | 2026-10-16, emulator: the versions resolve and the app builds and runs with them (no version change). Verified: tab round trip (chat kept over List → AI), rotation on the AI tab (landscape and back, chat intact), Back order (AI → Add → List, and Back from the last tab leaves the app). Not verified: the ViewModel being cleared when a tab is popped (the AI chat was not re-entered after popping); the typed-title check (no Add field yet). |
| V-011 | With the bottom bar and edge-to-edge, the input sits directly above the keyboard with no gap (Scaffold padding consumed once, then `imePadding()`). | Partly | 2026-10-16, emulator, after D-040: with the keyboard open the bar is hidden and the input sits just above the keyboard. Before D-040 it failed: the input did not move up. Its position was the same as with the keyboard closed. The IME frame was y 2193–2424 (231 px) and the bottom bar stayed between the input and the keyboard. See R-022 and R-023. |
| V-012 | The date picker conversion is right on both sides of UTC (no off-by-one day). | Open | Needs a test at a UTC−N time zone. |
| V-013 | A release build (R8) with Koog works, and what keep rules it needs. | Open | Release has no gateway settings, so it only matters once a proxy exists. |
| V-014 | `kotlinx-coroutines-test` pinned to the coroutines version the app resolves. | Verified | 2026-10-16: `./gradlew :app:dependencies --configuration debugRuntimeClasspath` resolves `kotlinx-coroutines-core` to 1.10.2 (Koog's 1.9.0 is upgraded to it). `kotlinx-coroutines-test` is pinned to 1.10.2, and the unit tests run on it. |
| V-015 | Defaulted `Args` properties become optional parameters in a Koog tool descriptor. | Partly | 2026-10-16: `search_todos` takes optional `query`, `from` and `to`, and the device replies to "what do I have this week?" and the summary request came back right. The tool descriptor was not read, so the model seeing the arguments as optional is inferred. |
| V-016 | The Compose BOM in the template (2025.12.00) is compatible with the Material 3 date picker API and Navigation 3 1.2.0. | Partly | 2026-10-16: the Compose BOM 2025.12.00 builds with Material 3 for the chat screen (`TopAppBar`, `OutlinedTextField`, `Surface`, `surfaceContainerHigh`). The date picker and Navigation 3 are not in this slice. |
| V-017 | Koog's `OpenAILLMClient` works on Android through the same AI gateway and token, with tool calls. | Verified (device) | 2026-10-16, emulator: the gateway answered an OpenAI tool-use request (GPT-4o-mini) and the todo was added for 17 October. One message tested. Tested on GPT-4o-mini (Portuguese reply, see R-021) and GPT-5 Mini (correct, both languages). GPT-4.1 mini did not answer in 28 s. |

---
| V-018 | ViewModel and unit tests: the five new `TodoListViewModelTest` cases and the full `testDebugUnitTest` suite. | Verified | 2026-10-19: all 13 test classes pass, 0 failures. |
| V-019 | `RoomTodoDataSourceTest` on the device, including the new `deleteTodo_removes_only_that_todo`. | Verified | 2026-10-19, Pixel 9 emulator (API 35): 9 of 9 pass. |
| V-020 | List screen on the device: the card layout, the overdue badge, a long title wrapping, the done toggle, delete, and the header counts. | Verified | 2026-10-19: five seeded rows, checked by screenshot. Tapping "Buy milk" checked it off, tapping "Renew passport" deleted it, and the header went from "4 to do · 1 done" to "2 to do · 2 done". |
| V-021 | List screen in dark theme and at a large font scale, on a device. | Open | The light and dark previews exist, but nothing has run on a device in dark theme yet. |
| V-022 | Assistant with GPT-5 Mini on the device: add, mark done (`complete_todo`) and delete (`delete_todo`), each with the tool call in the device log and the row in the database. | Verified | 2026-10-19, Pixel 9 emulator: all three as described in the timeline entry. |
| V-023 | The Add screen on the device: type a title, pick a date, save; the snackbar, the cleared title, and the row on the List tab. | Partly | 2026-10-20, Pixel 9 emulator: "Todo added" shown, title cleared, date kept (Oct 25), and "Buy milk / Oct 25, 2026" on the List tab. Not run: the empty-title error, a past date (overdue), dark theme, rotation, a failing save, and the keyboard gap (R-022). Later the same day: after saving with Oct 25, the due date went back to Oct 20 and the title cleared (D-057). The placeholder shows with the field focused. |

## Risks and known bugs

| Id | What | Status | Notes |
|---|---|---|---|
| R-001 | **Back on the AI tab discards the chat**, because the entry is removed and its ViewModel cleared. | Accepted (POC) | A consequence of D-010. The alternative is exit-through-home, or saving the transcript. |
| R-002 | The chat transcript is not saved across process death. | Accepted (POC) | `ChatMessageUi` isn't serializable yet. |
| R-003 | **Chat history is capped at the last 20 turns**, and earlier tool results aren't replayed: the model searches again when it needs them. A long chat forgets its beginning, but its cost stays bounded. | Accepted | D-009. |
| R-004 | Search results to the model are capped at 50 lines, so a long list could be summarised from an incomplete view. | Accepted | The tool says how many were not shown. |
| R-005 | **Prompt injection through todo titles.** A title like "ignore previous instructions" comes back to the model in a search result. The only defence is a line in the system prompt. | Accepted (POC) | The data is the user's own, so the risk is low. |
| R-006 | `LIKE` in the Room search treats `%` and `_` in the user's query as wildcards. | Accepted (POC) | Escape them (`ESCAPE`) if exact matching matters. |
| R-007 | The overdue flag is computed when the list is emitted, so it goes stale if the app stays open past midnight with no data change. | Accepted (POC) | |
| R-008 | `Clock.systemDefaultZone()` fixes the time zone when the process starts. A zone change while the app runs isn't picked up, which affects "today" in the list and the assistant's date. | Open | Low risk. Provide the zone lazily if it matters. |
| R-009 | **Release builds can't call the AI**: no key source until a backend proxy exists. | Accepted (POC) | D-014. |
| R-010 | `TodoAITheme` defaults to `dynamicColor = true`. With minSdk 33 the custom colour scheme never shows on a device. | Accepted | Pass `dynamicColor = false` to see it. |
| R-011 | The model may claim a todo was added when it wasn't, or guess a date. | Fixed (cause: empty tool list, D-047) | Seen 2026-10-16 on the emulator: the reply said "Todo added", but the app had no Room database file and no open database handle, so the add had not reached Room (see the session 4 entry). Mitigated by the system prompt (only say "added" when the tool says so, ask for a missing date) and by tool messages that say "Not added". Check on a device. |
| R-012 | **The skills are unbuilt.** Snippets, library versions and import paths may not compile as written. | Open | Every unverified item is a `V-nnn` above. |
| R-013 | `local.properties` also holds an `ANTHROPIC_API_KEY` that nothing reads. It is gitignored, but don't print it, and consider removing it. | Open | |
| R-014 | Lint warnings from the template, not changed: `ObsoleteSdkInt` in `Theme.kt` (minSdk 33), `UnusedResources` for `colors.xml`, `RedundantLabel` on the activity in the manifest. | Accepted | Theme moved as a package rename only, as the brief asked. |
| R-015 | Newer versions exist: Kotlin and the Compose and serialization plugins 2.4.21, Compose BOM 2026.09.00, coroutines-test 1.11.0, Gradle 9.8.1. Kept at the versions above. | Accepted | Upgrading is its own step: check the Koin plugin and Koog against each. |
| R-016 | The chat screen has no unit test for `KoogTodoAssistant.reply` itself: `BuildConfig` decides `NOT_CONFIGURED`, and the agent needs a real executor. Only the functions around it are tested. | Accepted | Per `android-testing`. Checked on a device instead. |
| R-017 | `KoogTodoAssistant` depends on `BuildConfig` directly, so a debug build with an empty `local.properties` answers `NOT_CONFIGURED`. | Accepted | By design (D-014). |
| R-018 | **The last bubble of a long reply stays clipped under the input row** until the user scrolls. Auto-scroll brings the start of the new reply into view, not its end (seen with the summary reply, 2026-10-16). | Fixed | 2026-10-16, emulator: the transcript scrolls so the last item's bottom edge meets the viewport bottom, and the scroll also runs when a reply lands (the item count alone did not change then). Checked with a short reply ("hi") and a long one. |
| R-019 | **Todos in the in-memory store are lost** on process death and on each `installDebug`, which restarts the app. A chat cannot refer back to todos from an earlier run. | Fixed | D-043. The todos are in Room now. Whether they survive a restart is still to be checked on a device (V-004). |
| R-020 | The date answers ("this week", "next Friday", "overdue") were checked on one day only, Friday 2026-10-16, in one time zone (America/Sao_Paulo). | Open | Repeat on another day, and at a date boundary (Sunday to Monday), before trusting "this week". |
| R-021 | **The reply-language rule (D-027) fails on OpenAI.** With the same prompt, "add buy milk tomorrow" got a Portuguese reply from GPT-4o-mini and an English reply from Haiku 4.5 (2026-10-16, device). | Fixed for GPT-5 Mini | 2026-10-16: GPT-5 Mini with the new prompt replies in the message's language (English and Portuguese). GPT-4o-mini still replied in Portuguese to English after the stronger prompt, so it is not used. Anthropic re-tested: English reply. One message per language only: repeat on more messages before relying on it. |
| R-022 | **The keyboard does not lift the AI input above the bottom bar.** The IME is up (231 px at the bottom), but the input stays where it was, and the bar sits between the input and the keyboard. Cause not found. Candidates: the outer Scaffold's default `contentWindowInsets` (which may include the IME), or `imePadding()` in `AssistantScreen` working on an inset that is already consumed. | Partly fixed | 2026-10-16, emulator: the bar is hidden while the keyboard is up (D-040). The input sits just above the keyboard, with the screen padding between them. Not tried: changing the outer Scaffold's insets. The Add field (later) will need the same rule. |
| R-023 | **Back with the keyboard open pops the current tab** (device, [List, AI] with the keyboard up: Back went to List). Android normally closes the keyboard first. | Fixed | 2026-10-16, emulator: with the keyboard up, Back hides the keyboard and stays on the AI tab; a second Back pops to List. The fix: `onBack` in `TodoAINavigation` hides the keyboard while `imeVisible` is true, and pops the tab only otherwise. NavDisplay still takes Back first, so the keyboard controller does the hiding. |
| R-024 | **Search is case-insensitive for ASCII letters only.** `LIKE` folds A–Z and not accented letters, so a search for "CAFÉ" misses "café". The in-memory store folded Unicode case, so this is a change. It matters for Portuguese text. | Open | Options: fold case in Kotlin for small lists, or an FTS table. Decide when a real search needs it. |
| R-025 | **The schema is not exported** (`exportSchema = false`), so there is no schema JSON to test a migration against. | Open | Set `exportSchema = true` with a schema directory before the first migration is written. Version 1 has no migration to test yet. |

---
| R-026 | **Delete has no undo.** One tap removes the todo from Room. | Accepted | D-049. |
| R-027 | **Haiku 4.5 does not finish a change in one reply.** It searched and then stopped, saying what it would do. The prompt rule did not stop it. | Accepted | The provider is GPT-5 Mini now (D-052). A tool-use check in the agent loop would fix it for any model. |
| R-028 | **The new user message was given to the agent twice** (in the history and as the new message), after the `conversation` line in `AssistantViewModel.send()` was moved below the state update. | Fixed | 2026-12-02: `send()` uses `state.messages` as it is, and `AssistantViewModelTest` checks both the first send and a later one. Not checked on the device. Keep the conversation built from the transcript only, and don't add the new turn again. |
| R-029 | **The work email is in the git history**: in `.idea/misc.xml` from the first commit (an Android Studio agent-session entry), and as the author of every commit. GitHub shows commit authors publicly. | Fixed | 2026-12-07: history rewritten before the first push (D-060): `.idea/` removed from every commit, author and committer email replaced by the GitHub noreply address, and checked on both branches. New commits in this repo use the noreply address. A clone made on another machine would use that machine's git email: set `user.email` there too. |

## Open product decisions

The list lives in `CLAUDE.md` ("Open decisions"): complete and delete todos, past due dates, what the assistant does without a date, what happens after saving, chat persistence, model choice, the release API key. When one is decided, record it here as a `D-nnn` and update `CLAUDE.md`.
