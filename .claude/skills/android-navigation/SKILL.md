---
name: android-navigation
description: |
  Navigation 3 setup for the TodoAI Android app — the three @Serializable NavKey routes (list, add, assistant), the bottom NavigationBar, a saveable back stack that keeps every visited tab alive, NavDisplay with entry decorators, wiring Koin ViewModels to entries, and the catalog entries. This is the project layer on top of the global `navigation-3` skill. Use this skill whenever adding or changing a route, a tab, the bottom bar, the NavDisplay, back behaviour, or when a screen needs to navigate somewhere or return a result. Trigger on phrases like "add a route", "add a tab", "NavKey", "NavDisplay", "entryProvider", "back stack", "bottom navigation", "bottom bar", "navigate to", "Navigation 3", or "nav3".
---

# TodoAI — Navigation (Navigation 3)

The general API, recipes and migration notes live in the global **navigation-3** skill (`~/.claude/skills/navigation-3`). This skill records only what TodoAI chose. When you need something this skill doesn't cover (deep links, dialogs, bottom sheets, results, a sub-route per tab), read the matching recipe there first.

## Project Context

- Three top-level destinations behind a bottom `NavigationBar`, in this order: **List**, **Add**, **AI**. List is the start destination.
- No sub-routes, no arguments and no deep links today. Each screen is one `NavKey`.
- Single `:app` module. Navigation code lives in the `navigation` package (`com.mat.todoai.navigation`) and is the **only** place that knows every feature's Root composable. Features never navigate to each other directly. See **android-module-structure**.
- Plain Nav3 `entryProvider`. We do not use `koin-compose-navigation3`: a Root resolves its ViewModel with `koinViewModel()` (see **android-di-koin**).

## Dependencies

```toml
# gradle/libs.versions.toml
[versions]
navigation3 = "1.2.0"
lifecycleViewmodelNavigation3 = "2.11.0"

[libraries]
androidx-navigation3-runtime = { group = "androidx.navigation3", name = "navigation3-runtime", version.ref = "navigation3" }
androidx-navigation3-ui = { group = "androidx.navigation3", name = "navigation3-ui", version.ref = "navigation3" }
androidx-lifecycle-viewmodel-navigation3 = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-navigation3", version.ref = "lifecycleViewmodelNavigation3" }
```

```kotlin
// app/build.gradle.kts
plugins {
    alias(libs.plugins.kotlin.serialization)   // NavKey routes are @Serializable (Koog needs the plugin too)
}
dependencies {
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}
```

Check these versions against the current stable releases when the build is first set up. `lifecycle-viewmodel-navigation3` is what makes `koinViewModel()` give each entry its own ViewModel.

## Routes

```kotlin
// navigation/Routes.kt
@Serializable data object TodoListRoute : NavKey
@Serializable data object AddTodoRoute : NavKey
@Serializable data object AssistantRoute : NavKey

enum class TopLevelDestination(
    val route: NavKey,
    @param:DrawableRes val iconRes: Int,
    @param:StringRes val labelRes: Int,
) {
    List(TodoListRoute, R.drawable.ic_list, R.string.nav_list),
    Add(AddTodoRoute, R.drawable.ic_add, R.string.nav_add),
    Assistant(AssistantRoute, R.drawable.ic_assistant, R.string.nav_assistant),
}
```

- A route is a `@Serializable` `data object` (no arguments) or `data class` (with arguments) that implements `NavKey`. Keep arguments to ids and primitives, never domain objects.
- The enum's declaration order is the bar's order.

## Back Stack: Switching Tabs

Use the saveable back stack from `rememberNavBackStack`, so the current tab survives rotation and process death. A tab switch moves that tab's key to the end of the stack. A tab visited before keeps its entry (and so its ViewModel, scroll position and form state) while it sits lower in the stack:

```kotlin
// navigation/BackStackExtensions.kt
fun MutableList<NavKey>.switchTo(route: NavKey) {
    if (lastOrNull() == route) return
    remove(route)       // already visited: move it to the end
    add(route)
}

fun MutableList<NavKey>.goBack() {
    if (size > 1) removeAt(lastIndex)   // the first tab is never popped: Back then leaves the app
}
```

Behaviour that follows from it:

- **Chat survives tab switches.** `AssistantViewModel` holds the transcript, so leaving the AI tab and coming back must not rebuild it. Every visited tab stays on the stack, so it does not.
- **Back pops tabs in the order they were visited**, then exits the app from the last one. That drops the tab you leave: pressing Back on the AI tab discards the chat (its entry is removed and its ViewModel cleared). That's intentional for a POC.
- To always exit through List instead, or to give a tab its own sub-routes, move to the `multiple-backstacks` recipe in the global skill. It keeps one `NavBackStack` per tab. Its "exit through home" mode drops the other tab's entries when you switch away, which would clear the chat on every tab switch: keep entries alive if you adopt it.
- This differs from the `common-ui` recipe, whose `TopLevelBackStack` is built with `remember` and so forgets the selected tab on rotation. We need no per-tab stacks while tabs have no sub-routes.

## Scaffold, Bar and NavDisplay

```kotlin
// navigation/TodoAINavigation.kt
@Composable
fun TodoAINavigation() {
    val backStack = rememberNavBackStack(TodoListRoute)
    val currentRoute = backStack.last()

    val imeVisible = WindowInsets.isImeVisible   // hide the bar while the keyboard is up (D-040)

    Scaffold(
        bottomBar = {
            if (!imeVisible) NavigationBar {
                TopLevelDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = destination.route == currentRoute,
                        onClick = { backStack.switchTo(destination.route) },
                        icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                        label = { Text(stringResource(destination.labelRes)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.goBack() },
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<TodoListRoute> { TodoListRoot() }
                entry<AddTodoRoute> { AddTodoRoot() }
                entry<AssistantRoute> { AssistantRoot() }
            },
        )
    }
}
```

```kotlin
// MainActivity.kt
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { TodoAITheme { TodoAINavigation() } }
}
```

The template's `MainActivity` uses `NavigationSuiteScaffold` and an `AppDestinations` enum. Replace both with the above. The spec is a bottom bar; `NavigationSuiteScaffold` would show a rail on wide screens, so go back to it only if that is wanted.

Why each piece is there:

- **`entryDecorators` are listed explicitly**, both of them. `rememberSaveableStateHolderNavEntryDecorator()` saves each entry's `rememberSaveable` state while it is off screen, and `rememberViewModelStoreNavEntryDecorator()` scopes ViewModels to the entry. Without the second one, `koinViewModel()` falls back to the Activity's store, so a ViewModel outlives its entry: Back from the AI tab would keep the chat alive instead of clearing it.
- **Insets.** The Scaffold's `innerPadding` is applied to `NavDisplay` and consumed there, so screens don't take it as a parameter. Each screen that has a text input adds `.imePadding()` itself (see **android-compose-ui**, "Edge-to-Edge & the Keyboard").
- **`last()` is the selected tab**: it is also the route `NavDisplay` shows.
- **Roots take no navigation callbacks** while the tabs don't navigate anywhere (see **android-presentation-mvi**).

## Adding a Screen to the Bar

- [ ] Add the `@Serializable` route to `Routes.kt` and a `TopLevelDestination` entry (icon and label from resources).
- [ ] Add an `entry<NewRoute> { NewScreenRoot() }` in `TodoAINavigation`.
- [ ] Nothing else: Koin resolves the ViewModel (see **android-di-koin**).

## Adding a Route That Is Not a Tab

A screen that is not in the bar (a todo's detail, a date picker page) needs the first sub-route, which this setup doesn't support yet: `switchTo` would treat it like a tab.

- [ ] Read the `multiple-backstacks` recipe in the global **navigation-3** skill and move to `NavigationState` + `Navigator`, with one saveable back stack per tab.
- [ ] Give the route's arguments as ids (`data class TodoDetailRoute(val id: Long) : NavKey`) and let its ViewModel load the todo. Pass the id with Koin's `parametersOf` / an assisted parameter, or read it from `SavedStateHandle`: check how the recipe in the global skill (`modular-koin.md`, `passingarguments.md`) does it, and update **android-di-koin**.
- [ ] Give the screen's Root a navigation callback (`onBack`, `onOpenTodo`) that the entry supplies. See **android-presentation-mvi**.

## Checks

- **Rotation:** switch to the AI tab, send a message, rotate. You must stay on the AI tab with the chat intact.
- **Tab round trip:** type a title on Add, go to List and back: the title is still there. Open the AI tab, send a message, go to Add and back: the chat is still there.
- **Back:** from AI after visiting List, Add, AI, Back goes to Add; from the last tab it leaves the app.
- **Keyboard:** the chat input and the Add field sit directly above the keyboard, with no gap and no overlap with the bottom bar.

**Device result (2026-10-16, emulator `Pixel_9_35`, Android 15):** tab round trip, rotation and Back order pass (V-010). The keyboard check now passes for the layout: the bar is hidden while the keyboard is up and the AI input sits above it (V-011, D-040). It was **failing** before: the bar stayed between the input and the keyboard (R-022). Back with the keyboard open hides the keyboard first and stays on the tab (R-023, fixed: `onBack` checks `imeVisible` and hides the keyboard with `LocalSoftwareKeyboardController`).

**Gotcha:** `entry<…> { … }` is a member of the `entryProvider` builder. It needs no import; importing it fails to compile.
