package com.mat.todoai.navigation

import androidx.navigation3.runtime.NavKey
import assertk.assertThat
import assertk.assertions.containsExactly
import org.junit.Test

class BackStackExtensionsTest {

    private fun stackOf(vararg routes: NavKey): MutableList<NavKey> = mutableListOf(*routes)

    @Test
    fun `switching to a new tab puts it on top`() {
        val stack = stackOf(TodoListRoute)

        stack.switchTo(AddTodoRoute)

        assertThat(stack).containsExactly(TodoListRoute, AddTodoRoute)
    }

    @Test
    fun `switching to the tab already on top changes nothing`() {
        val stack = stackOf(TodoListRoute, AddTodoRoute)

        stack.switchTo(AddTodoRoute)

        assertThat(stack).containsExactly(TodoListRoute, AddTodoRoute)
    }

    @Test
    fun `switching back to a visited tab moves it to the top and keeps the others in visit order`() {
        val stack = stackOf(TodoListRoute, AddTodoRoute, AssistantRoute)

        stack.switchTo(TodoListRoute)

        assertThat(stack).containsExactly(AddTodoRoute, AssistantRoute, TodoListRoute)
    }

    @Test
    fun `visited tabs stay on the stack when the user moves between them`() {
        val stack = stackOf(TodoListRoute)

        stack.switchTo(AddTodoRoute)
        stack.switchTo(AssistantRoute)
        stack.switchTo(AddTodoRoute)

        assertThat(stack).containsExactly(TodoListRoute, AssistantRoute, AddTodoRoute)
    }

    @Test
    fun `back pops the top tab first`() {
        val stack = stackOf(TodoListRoute, AddTodoRoute, AssistantRoute)

        stack.goBack()

        assertThat(stack).containsExactly(TodoListRoute, AddTodoRoute)
    }

    @Test
    fun `back pops tabs in the order they were visited, then stops at the first tab`() {
        val stack = stackOf(TodoListRoute)
        stack.switchTo(AddTodoRoute)
        stack.switchTo(AssistantRoute)

        stack.goBack()
        assertThat(stack).containsExactly(TodoListRoute, AddTodoRoute)

        stack.goBack()
        assertThat(stack).containsExactly(TodoListRoute)

        stack.goBack()
        assertThat(stack).containsExactly(TodoListRoute)
    }

    @Test
    fun `back from the first tab leaves the stack alone so the app can exit`() {
        val stack = stackOf(TodoListRoute)

        stack.goBack()

        assertThat(stack).containsExactly(TodoListRoute)
    }

    @Test
    fun `the bar shows the tabs in the order List, Add, AI`() {
        assertThat(TopLevelDestination.entries.map { it.route })
            .containsExactly(TodoListRoute, AddTodoRoute, AssistantRoute)
    }
}
