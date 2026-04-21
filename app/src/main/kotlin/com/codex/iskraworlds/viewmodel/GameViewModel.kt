package com.codex.iskraworlds.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codex.iskraworlds.AppContainer
import com.codex.iskraworlds.engine.GameSnapshot
import com.codex.iskraworlds.engine.LevelDefinition
import com.codex.iskraworlds.engine.Match3Engine
import com.codex.iskraworlds.engine.PlayState
import com.codex.iskraworlds.engine.Position
import com.codex.iskraworlds.engine.TurnResolution
import com.codex.iskraworlds.model.GameTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AnimatedTurn(val id: Long, val resolution: TurnResolution)

data class GameUiState(
    val snapshot: GameSnapshot,
    val latestTurn: AnimatedTurn? = null,
    val resultRecorded: Boolean = false,
) {
    val levelComplete: Boolean get() = snapshot.playState == PlayState.WON
    val levelFailed: Boolean get() = snapshot.playState == PlayState.LOST
}

class GameViewModel(
    private val container: AppContainer,
    private val levelDefinition: LevelDefinition,
) : ViewModel() {
    private var engine = Match3Engine(levelDefinition)
    private var turnId = 0L

    private val _uiState = MutableStateFlow(GameUiState(snapshot = engine.snapshot()))
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    fun onSwap(from: Position, to: Position, theme: GameTheme) {
        val resolution = engine.trySwap(from, to)
        if (!resolution.accepted && resolution.events.isEmpty()) return
        publishResolution(resolution, theme)
    }

    fun onShuffle(theme: GameTheme) {
        val resolution = engine.useShufflePower()
        if (!resolution.accepted) return
        publishResolution(resolution, theme)
    }

    fun restart() {
        engine = Match3Engine(levelDefinition)
        turnId += 1
        _uiState.value = GameUiState(snapshot = engine.snapshot())
    }

    private fun publishResolution(resolution: TurnResolution, theme: GameTheme) {
        turnId += 1
        val nextState = GameUiState(
            snapshot = resolution.snapshot,
            latestTurn = AnimatedTurn(turnId, resolution),
        )
        _uiState.value = nextState
        recordIfNeeded(nextState, theme)
    }

    private fun recordIfNeeded(state: GameUiState, theme: GameTheme) {
        if (!state.levelComplete || state.resultRecorded) return
        viewModelScope.launch {
            val snapshot = state.snapshot
            val stars = snapshot.level.starThresholds.count { snapshot.score >= it }.coerceAtLeast(1)
            container.leaderboardRepository.recordResult(
                levelId = snapshot.level.id,
                score = snapshot.score,
                stars = stars,
                comboPeak = snapshot.peakComboMultiplier,
                theme = theme,
            )
            _uiState.value = _uiState.value.copy(resultRecorded = true)
        }
    }

    class Factory(
        private val container: AppContainer,
        private val levelId: Int,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val level = container.levels.first { it.id == levelId }
            return GameViewModel(container, level) as T
        }
    }
}
