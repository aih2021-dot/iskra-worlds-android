package com.codex.iskraworlds.data

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.codex.iskraworlds.model.GameTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.leaderboardDataStore by preferencesDataStore(name = "iskra_leaderboard")

class LeaderboardRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    private val leaderboardKey = stringPreferencesKey("leaderboard_state")

    val state: Flow<LeaderboardState> = context.leaderboardDataStore.data.map { preferences ->
        preferences[leaderboardKey]?.let {
            runCatching { json.decodeFromString<LeaderboardState>(it) }.getOrDefault(LeaderboardState())
        } ?: LeaderboardState()
    }

    suspend fun recordResult(levelId: Int, score: Int, stars: Int, comboPeak: Int, theme: GameTheme) {
        context.leaderboardDataStore.edit { preferences ->
            val current = preferences[leaderboardKey]?.let {
                runCatching { json.decodeFromString<LeaderboardState>(it) }.getOrDefault(LeaderboardState())
            } ?: LeaderboardState()

            val entry = LeaderboardEntry(
                levelId = levelId,
                score = score,
                stars = stars,
                comboPeak = comboPeak,
                playedAtEpochMillis = System.currentTimeMillis(),
                themeKey = theme.key,
            )
            val entries = (current.entries + entry)
                .sortedByDescending { it.score }
                .take(20)

            val bestRecord = current.bestByLevel[levelId]
            val mergedBest = if (bestRecord == null || score >= bestRecord.score) {
                current.bestByLevel + (levelId to LevelBestRecord(score = score, stars = stars, comboPeak = comboPeak))
            } else {
                current.bestByLevel
            }

            preferences[leaderboardKey] = json.encodeToString(
                LeaderboardState.serializer(),
                LeaderboardState(entries = entries, bestByLevel = mergedBest),
            )
        }
    }
}
