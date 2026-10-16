package com.mat.todoai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.mat.todoai.core.ui.theme.TodoAITheme
import com.mat.todoai.feature.assistant.presentation.AssistantRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TodoAITheme {
                // The host applies the window padding once. Screens add only what they need on top of it.
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AssistantRoot(
                        modifier = Modifier
                            .consumeWindowInsets(innerPadding)
                            .padding(innerPadding),
                    )
                }
            }
        }
    }
}
