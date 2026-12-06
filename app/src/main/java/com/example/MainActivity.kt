package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.BamelkDatabase
import com.example.data.BamelkRepository
import com.example.data.SessionPreferences
import com.example.ui.BamelkRootApp
import com.example.ui.theme.BamelkTheme
import com.example.viewmodel.BamelkViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = BamelkDatabase.getInstance(applicationContext)
        val preferences = SessionPreferences(applicationContext)
        val repository = BamelkRepository(
            context = applicationContext,
            dao = database.dao(),
            preferences = preferences
        )
        val factory = BamelkViewModel.Factory(repository)

        setContent {
            val viewModel: BamelkViewModel = viewModel(factory = factory)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            BamelkTheme(darkTheme = uiState.isDarkMode) {
                BamelkRootApp(
                    uiState = uiState,
                    viewModel = viewModel
                )
            }
        }
    }
}
