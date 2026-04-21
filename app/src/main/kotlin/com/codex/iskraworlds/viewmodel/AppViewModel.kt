package com.codex.iskraworlds.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codex.iskraworlds.AppContainer
import com.codex.iskraworlds.data.AppSettings
import com.codex.iskraworlds.data.LeaderboardState
import com.codex.iskraworlds.model.AppLanguage
import com.codex.iskraworlds.model.GameTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppUiState(
    val settings: AppSettings = AppSettings(),
    val leaderboard: LeaderboardState = LeaderboardState(),
)

class AppViewModel(private val container: AppContainer) : ViewModel() {
    val levels = container.levels

    val uiState: StateFlow<AppUiState> = combine(
        container.settingsRepository.settings,
        container.leaderboardRepository.state,
    ) { settings, leaderboard ->
        AppUiState(settings = settings, leaderboard = leaderboard)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState(),
    )

    fun setTheme(theme: GameTheme) {
        viewModelScope.launch { container.settingsRepository.updateTheme(theme) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { container.settingsRepository.updateLanguage(language) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.updateSoundEnabled(enabled) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(container) as T
    }
}
