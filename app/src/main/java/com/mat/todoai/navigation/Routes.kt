package com.mat.todoai.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import com.mat.todoai.R
import kotlinx.serialization.Serializable

@Serializable data object TodoListRoute : NavKey
@Serializable data object AddTodoRoute : NavKey
@Serializable data object AssistantRoute : NavKey

/** The three tabs in the bottom bar. The declaration order is the bar's order. */
enum class TopLevelDestination(
    val route: NavKey,
    @param:DrawableRes val iconRes: Int,
    @param:StringRes val labelRes: Int,
) {
    List(TodoListRoute, R.drawable.ic_list, R.string.nav_list),
    Add(AddTodoRoute, R.drawable.ic_add, R.string.nav_add),
    Assistant(AssistantRoute, R.drawable.ic_assistant, R.string.nav_assistant),
}
