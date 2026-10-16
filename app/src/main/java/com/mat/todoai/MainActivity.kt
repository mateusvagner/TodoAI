package com.mat.todoai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mat.todoai.core.ui.theme.TodoAITheme
import com.mat.todoai.navigation.TodoAINavigation

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TodoAITheme {
                TodoAINavigation()
            }
        }
    }
}
