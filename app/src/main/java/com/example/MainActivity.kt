package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.FirestoreBamelkRepository
import com.example.data.SessionPreferences
import com.example.ui.BamelkRootApp
import com.example.ui.theme.BamelkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val preferences = SessionPreferences(applicationContext)
        val repository = FirestoreBamelkRepository(
            context = applicationContext,
            preferences = preferences
        )

        setContent {
            BamelkTheme {
                BamelkRootApp(repository = repository)
            }
        }
    }
}
