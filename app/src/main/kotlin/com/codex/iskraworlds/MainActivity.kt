package com.codex.iskraworlds

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codex.iskraworlds.ui.IskraWorldsApp
import com.codex.iskraworlds.viewmodel.AppViewModel

class MainActivity : AppCompatActivity() {
    private val container by lazy { AppContainer(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appViewModel: AppViewModel = viewModel(factory = AppViewModel.Factory(container))
            val state by appViewModel.uiState.collectAsState()
            IskraWorldsApp(
                container = container,
                appState = state,
                appViewModel = appViewModel,
            )
        }
    }
}
