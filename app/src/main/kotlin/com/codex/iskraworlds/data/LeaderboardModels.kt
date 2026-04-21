package com.codex.iskraworlds.data

import kotlinx.serialization.Serializable

@Serializable
data class LeaderboardEntry(
    val levelId: Int,
    val score: Int,
    val stars: Int,
    val comboPeak: Int,
    val playedAtEpochMillis: Long,
    val themeKey: String,
)

@Serializable
data class LevelBestRecord(
    val score: Int,
    val stars: Int,
    val comboPeak: Int,
)

@Serializable
data class LeaderboardState(
    val entries: List<LeaderboardEntry> = emptyList(),
    val bestByLevel: Map<Int, LevelBestRecord> = emptyMap(),
) {
    fun bestForLevel(levelId: Int): LevelBestRecord? = bestByLevel[levelId]
}

@Serializable
data class LeaderboardSyncPayload(
    val levelId: Int,
    val score: Int,
    val stars: Int,
    val comboPeak: Int,
    val playedAtEpochMillis: Long,
)
