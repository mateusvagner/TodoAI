package com.mat.todoai.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Moves a tab to the top of the stack. A tab visited before keeps its entry (and so its ViewModel
 * and state) while it sits lower in the stack. Switching to the tab already on top does nothing.
 */
fun MutableList<NavKey>.switchTo(route: NavKey) {
    if (lastOrNull() == route) return
    remove(route)
    add(route)
}

/** Pops the top tab. The last tab left is never popped, so Back then leaves the app. */
fun MutableList<NavKey>.goBack() {
    if (size > 1) removeAt(lastIndex)
}
