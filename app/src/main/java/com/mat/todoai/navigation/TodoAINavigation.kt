package com.mat.todoai.navigation

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.mat.todoai.feature.assistant.presentation.AssistantRoot
import com.mat.todoai.feature.todo.presentation.AddRoot
import com.mat.todoai.feature.todo.presentation.ListRoot

/**
 * The only place that knows every screen. The Scaffold applies the window and bar padding once,
 * and NavDisplay consumes it, so no screen takes innerPadding.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodoAINavigation() {
    val backStack = rememberNavBackStack(TodoListRoute)
    val currentRoute = backStack.last()
    // While the keyboard is up the bar is hidden, so the input sits on the keyboard with no gap.
    val imeVisible = WindowInsets.isImeVisible
    val keyboard = LocalSoftwareKeyboardController.current

    Scaffold(
        bottomBar = {
            if (!imeVisible) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = destination.route == currentRoute,
                            onClick = { backStack.switchTo(destination.route) },
                            icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            // NavDisplay takes Back before the keyboard does. With the keyboard up, Back only hides it.
            onBack = {
                if (imeVisible) keyboard?.hide() else backStack.goBack()
            },
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<TodoListRoute> { ListRoot() }
                entry<AddTodoRoute> { AddRoot() }
                entry<AssistantRoute> { AssistantRoot() }
            },
        )
    }
}
