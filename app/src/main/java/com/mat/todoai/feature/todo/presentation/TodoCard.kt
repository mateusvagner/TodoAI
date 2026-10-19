package com.mat.todoai.feature.todo.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.mat.todoai.R
import com.mat.todoai.core.ui.theme.TodoAIRadius
import com.mat.todoai.core.ui.theme.TodoAISpacing
import com.mat.todoai.core.ui.theme.TodoAITheme

/** One todo: a done button, the title and due date, and a delete button. */
@Composable
fun TodoCard(
    todo: TodoUi,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(TodoAIRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.padding(TodoAISpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TodoDoneButton(isDone = todo.isDone, onClick = onToggleDone)
            TodoTexts(todo = todo, modifier = Modifier.weight(1f))
            TodoDeleteButton(title = todo.title, onClick = onDelete)
        }
    }
}

@Composable
private fun TodoDoneButton(isDone: Boolean, onClick: () -> Unit) {
    val tint by animateColorAsState(
        targetValue = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        label = "doneTint",
    )
    val label = stringResource(if (isDone) R.string.todo_mark_not_done else R.string.todo_mark_done)
    val stateText = stringResource(if (isDone) R.string.todo_state_done else R.string.todo_state_open)
    IconButton(onClick = onClick, modifier = Modifier.semantics { stateDescription = stateText }) {
        Icon(
            painter = painterResource(if (isDone) R.drawable.ic_check_circle else R.drawable.ic_circle),
            contentDescription = label,
            tint = tint,
        )
    }
}

@Composable
private fun TodoTexts(todo: TodoUi, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(vertical = TodoAISpacing.sm)) {
        Text(
            text = todo.title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (todo.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (todo.isDone) TextDecoration.LineThrough else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(TodoAISpacing.xs))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TodoAISpacing.sm),
        ) {
            Text(
                text = todo.formattedDueDate,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (todo.isOverdue) OverdueBadge()
        }
    }
}

@Composable
private fun OverdueBadge() {
    Text(
        text = stringResource(R.string.todo_overdue),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier
            .padding(horizontal = TodoAISpacing.sm, vertical = TodoAISpacing.xs)
            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(TodoAIRadius.sm)),
    )
}

@Composable
private fun TodoDeleteButton(title: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painter = painterResource(R.drawable.ic_delete),
            contentDescription = stringResource(R.string.todo_delete_cd, title),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@PreviewLightDark
@Composable
private fun TodoCardPreview() {
    TodoAITheme {
        Column(Modifier.padding(TodoAISpacing.lg), verticalArrangement = Arrangement.spacedBy(TodoAISpacing.sm)) {
            TodoCard(TodoUi(1, "Buy milk", "Oct 17, 2026", isOverdue = true, isDone = false), {}, {})
            TodoCard(TodoUi(2, "Pay rent", "Oct 1, 2026", isOverdue = false, isDone = true), {}, {})
        }
    }
}
