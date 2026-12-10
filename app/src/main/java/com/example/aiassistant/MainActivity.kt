package com.example.aiassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.aiassistant.ui.navigation.AppNavGraph
import com.example.aiassistant.ui.theme.AiAssistantTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as MyApplication).container

        setContent {
            AiAssistantTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavGraph(container = container)
                }
            }
        }
    }
}
