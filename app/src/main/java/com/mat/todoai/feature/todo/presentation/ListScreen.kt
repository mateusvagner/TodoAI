package com.mat.todoai.feature.todo.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.mat.todoai.R
import com.mat.todoai.core.ui.theme.TodoAITheme

// Placeholder: no state yet, so no ViewModel. Add one with koinViewModel() when the list has data.
@Composable
fun ListRoot(modifier: Modifier = Modifier) {
    ListScreen(modifier = modifier)
}

@Composable
fun ListScreen(modifier: Modifier = Modifier) {
    PlaceholderText(text = stringResource(R.string.list_placeholder), modifier = modifier)
}

@PreviewLightDark
@Composable
private fun ListScreenPreview() {
    TodoAITheme {
        ListScreen()
    }
}
