package com.codex.iskraworlds.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.view.HapticFeedbackConstants
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.codex.iskraworlds.AppContainer
import com.codex.iskraworlds.R
import com.codex.iskraworlds.data.LeaderboardEntry
import com.codex.iskraworlds.engine.LevelDefinition
import com.codex.iskraworlds.gameui.Match3BoardView
import com.codex.iskraworlds.model.AppLanguage
import com.codex.iskraworlds.model.GameTheme
import com.codex.iskraworlds.viewmodel.AppUiState
import com.codex.iskraworlds.viewmodel.AppViewModel
import com.codex.iskraworlds.viewmodel.GameUiState
import com.codex.iskraworlds.viewmodel.GameViewModel

private object Routes {
    const val Menu = "menu"
    const val Levels = "levels"
    const val Settings = "settings"
    const val Leaderboard = "leaderboard"
    const val Game = "game/{levelId}"

    fun game(levelId: Int) = "game/$levelId"
}

@Composable
fun IskraWorldsApp(
    container: AppContainer,
    appState: AppUiState,
    appViewModel: AppViewModel,
) {
    val navController = rememberNavController()

    LaunchedEffect(appState.settings.language) {
        val language = appState.settings.language
        AppCompatDelegate.setApplicationLocales(
            if (language == AppLanguage.SYSTEM) LocaleListCompat.getEmptyLocaleList()
            else LocaleListCompat.forLanguageTags(language.languageTag),
        )
    }

    IskraWorldsTheme(theme = appState.settings.theme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            NavHost(navController = navController, startDestination = Routes.Menu) {
                composable(Routes.Menu) {
                    MenuScreen(
                        theme = appState.settings.theme,
                        onPlay = { navController.navigate(Routes.Levels) },
                        onSettings = { navController.navigate(Routes.Settings) },
                        onLeaderboard = { navController.navigate(Routes.Leaderboard) },
                    )
                }
                composable(Routes.Levels) {
                    LevelSelectScreen(
                        levels = container.levels,
                        appState = appState,
                        onBack = { navController.popBackStack() },
                        onSelect = { navController.navigate(Routes.game(it.id)) },
                    )
                }
                composable(Routes.Settings) {
                    SettingsScreen(
                        appState = appState,
                        onBack = { navController.popBackStack() },
                        onThemeSelected = appViewModel::setTheme,
                        onLanguageSelected = appViewModel::setLanguage,
                        onSoundToggled = appViewModel::setSoundEnabled,
                    )
                }
                composable(Routes.Leaderboard) {
                    LeaderboardScreen(
                        appState = appState,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    route = Routes.Game,
                    arguments = listOf(navArgument("levelId") { type = NavType.IntType }),
                ) { entry ->
                    val levelId = entry.arguments?.getInt("levelId") ?: 1
                    val gameViewModel: GameViewModel = viewModel(
                        key = "level-$levelId",
                        factory = GameViewModel.Factory(container, levelId),
                    )
                    val state by gameViewModel.uiState.collectAsState()
                    GameScreen(
                        state = state,
                        theme = appState.settings.theme,
                        soundEnabled = appState.settings.soundEnabled,
                        onBack = { navController.popBackStack() },
                        onRestart = { gameViewModel.restart() },
                        onSwap = { from, to -> gameViewModel.onSwap(from, to, appState.settings.theme) },
                        onShuffle = { gameViewModel.onShuffle(appState.settings.theme) },
                        onNextLevel = {
                            val nextId = (levelId + 1).coerceAtMost(container.levels.last().id)
                            navController.navigate(Routes.game(nextId)) {
                                popUpTo(Routes.Game) { inclusive = true }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuScreen(
    theme: GameTheme,
    onPlay: () -> Unit,
    onSettings: () -> Unit,
    onLeaderboard: () -> Unit,
) {
    ScreenBackground(theme = theme) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                AssistChip(
                    onClick = {},
                    label = { Text(text = stringResource(R.string.no_ads_badge)) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        labelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.menu_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
                    shape = RoundedCornerShape(28.dp),
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.product_pitch_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = stringResource(R.string.product_pitch_body),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onPlay,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 18.dp),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Text(text = stringResource(R.string.play_now))
                }
                OutlinedButton(
                    onClick = onLeaderboard,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 18.dp),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Text(text = stringResource(R.string.leaderboard_title))
                }
                OutlinedButton(
                    onClick = onSettings,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 18.dp),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Text(text = stringResource(R.string.settings_title))
                }
            }
        }
    }
}

@Composable
private fun LevelSelectScreen(
    levels: List<LevelDefinition>,
    appState: AppUiState,
    onBack: () -> Unit,
    onSelect: (LevelDefinition) -> Unit,
) {
    ScreenScaffold(
        theme = appState.settings.theme,
        title = stringResource(R.string.level_select_title),
        onBack = onBack,
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(levels) { level ->
                val best = appState.leaderboard.bestForLevel(level.id)
                Card(
                    onClick = { onSelect(level) },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = level.id.toString(),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${level.moves} ${stringResource(R.string.moves_short)}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = "★".repeat(best?.stars ?: 0).ifBlank { "☆" },
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    appState: AppUiState,
    onBack: () -> Unit,
    onThemeSelected: (GameTheme) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onSoundToggled: (Boolean) -> Unit,
) {
    ScreenScaffold(
        theme = appState.settings.theme,
        title = stringResource(R.string.settings_title),
        onBack = onBack,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                SectionCard(title = stringResource(R.string.theme_select_title)) {
                    ThemeSelector(
                        selected = appState.settings.theme,
                        onSelected = onThemeSelected,
                    )
                }
            }
            item {
                SectionCard(title = stringResource(R.string.language_select_title)) {
                    ChipRow(
                        items = AppLanguage.entries,
                        selected = appState.settings.language,
                        label = { Text(text = stringResource(it.labelRes)) },
                        onSelected = onLanguageSelected,
                    )
                }
            }
            item {
                SectionCard(title = stringResource(R.string.sound_title)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.sound_description),
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = appState.settings.soundEnabled,
                            onCheckedChange = onSoundToggled,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardScreen(
    appState: AppUiState,
    onBack: () -> Unit,
) {
    ScreenScaffold(
        theme = appState.settings.theme,
        title = stringResource(R.string.leaderboard_title),
        onBack = onBack,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            if (appState.leaderboard.entries.isEmpty()) {
                item {
                    SectionCard(title = stringResource(R.string.leaderboard_empty_title)) {
                        Text(text = stringResource(R.string.leaderboard_empty_body))
                    }
                }
            } else {
                items(appState.leaderboard.entries.size) { index ->
                    val entry = appState.leaderboard.entries[index]
                    LeaderboardCard(rank = index + 1, entry = entry)
                }
            }
        }
    }
}

@Composable
private fun GameScreen(
    state: GameUiState,
    theme: GameTheme,
    soundEnabled: Boolean,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onSwap: (com.codex.iskraworlds.engine.Position, com.codex.iskraworlds.engine.Position) -> Unit,
    onShuffle: () -> Unit,
    onNextLevel: () -> Unit,
) {
    val lastTurnId = remember(state.snapshot.level.id) { mutableLongStateOf(-1L) }
    val objectives = state.snapshot.objectives
    val view = LocalView.current
    val feedback = remember { GameFeedback() }

    DisposableEffect(Unit) {
        onDispose { feedback.release() }
    }

    LaunchedEffect(soundEnabled, state.latestTurn?.id) {
        val latest = state.latestTurn ?: return@LaunchedEffect
        if (!soundEnabled) return@LaunchedEffect
        feedback.play(latest.resolution, state.snapshot.playState)
        if (latest.resolution.accepted) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    ScreenBackground(theme = theme) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = onBack, shape = RoundedCornerShape(18.dp)) {
                        Text(text = stringResource(R.string.back_action))
                    }
                    Text(
                        text = stringResource(R.string.level_title, state.snapshot.level.id),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(onClick = onRestart, shape = RoundedCornerShape(18.dp)) {
                        Text(text = stringResource(R.string.restart_action))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HudPill(
                        modifier = Modifier.weight(1f),
                        title = stringResource(R.string.score_label),
                        value = state.snapshot.score.toString(),
                    )
                    HudPill(
                        modifier = Modifier.weight(1f),
                        title = stringResource(R.string.moves_label),
                        value = state.snapshot.movesRemaining.toString(),
                    )
                    HudPill(
                        modifier = Modifier.weight(1f),
                        title = stringResource(R.string.combo_label),
                        value = "x${state.snapshot.peakComboMultiplier}",
                    )
                }

                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        ObjectiveItem(
                            title = stringResource(R.string.objective_score),
                            value = "${objectives.currentScore}/${objectives.targetScore}",
                        )
                        ObjectiveItem(
                            title = stringResource(R.string.objective_frost),
                            value = "${objectives.frostToClear - objectives.frostRemaining}/${objectives.frostToClear}",
                        )
                        ObjectiveItem(
                            title = stringResource(R.string.objective_collect),
                            value = "${objectives.collectiblesCollected}/${objectives.collectiblesToCollect}",
                        )
                    }
                }

                AndroidView(
                    factory = { context ->
                        Match3BoardView(context).apply {
                            onSwapRequested = onSwap
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    update = { view ->
                        view.onSwapRequested = onSwap
                        val resolution = state.latestTurn?.takeIf { it.id != lastTurnId.longValue }?.also {
                            lastTurnId.longValue = it.id
                        }?.resolution
                        view.bind(state.snapshot, theme.boardSkin, resolution)
                    },
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onShuffle,
                        enabled = state.snapshot.shuffleCharges > 0,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(text = stringResource(R.string.shuffle_action, state.snapshot.shuffleCharges))
                    }
                    OutlinedButton(
                        onClick = onRestart,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(text = stringResource(R.string.restart_action))
                    }
                }
            }

            if (state.levelComplete || state.levelFailed) {
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (state.levelComplete) stringResource(R.string.victory_title) else stringResource(R.string.defeat_title),
                            style = MaterialTheme.typography.displaySmall,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (state.levelComplete) stringResource(R.string.victory_body) else stringResource(R.string.defeat_body),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.final_score_label, state.snapshot.score),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = onRestart) {
                                Text(text = stringResource(R.string.restart_action))
                            }
                            Button(onClick = if (state.levelComplete) onNextLevel else onBack) {
                                Text(
                                    text = if (state.levelComplete) stringResource(R.string.next_level_action) else stringResource(R.string.level_select_title),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreenScaffold(
    theme: GameTheme,
    title: String,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    ScreenBackground(theme = theme) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(text = title) },
                    navigationIcon = {
                        OutlinedButton(onClick = onBack, shape = RoundedCornerShape(18.dp)) {
                            Text(text = stringResource(R.string.back_action))
                        }
                    },
                )
            },
        ) { padding -> content(padding) }
    }
}

@Composable
private fun ScreenBackground(
    theme: GameTheme,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(theme.backgroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x77000000), Color(0xCC02030A)),
                    ),
                ),
            content = content,
        )
    }
}

@Composable
private fun ThemeSelector(selected: GameTheme, onSelected: (GameTheme) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(280.dp)) {
        items(GameTheme.entries.size) { index ->
            val theme = GameTheme.entries[index]
            Card(
                onClick = { onSelected(theme) },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected == theme) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(theme.backgroundRes),
                        contentDescription = null,
                        modifier = Modifier
                            .width(88.dp)
                            .height(58.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = stringResource(theme.titleRes), style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (selected == theme) stringResource(R.string.selected_label) else stringResource(R.string.tap_to_select),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipRow(
    items: List<T>,
    selected: T,
    label: @Composable (T) -> Unit,
    onSelected: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = 2,
    ) {
        items.forEach { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onSelected(item) },
                label = { label(item) },
            )
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                content()
            },
        )
    }
}

@Composable
private fun HudPill(modifier: Modifier, title: String, value: String) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            Text(text = value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun ObjectiveItem(title: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
        Text(text = value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun LeaderboardCard(rank: Int, entry: LeaderboardEntry) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(text = "#$rank", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text(text = stringResource(R.string.level_title, entry.levelId))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = entry.score.toString(), style = MaterialTheme.typography.titleLarge)
                Text(
                    text = stringResource(R.string.stars_combo_summary, entry.stars, entry.comboPeak),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
