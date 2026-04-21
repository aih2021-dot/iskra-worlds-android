package com.codex.iskraworlds.engine

import kotlin.math.min

object LevelFactory {
    private val palette = listOf(
        GemColor.CRIMSON,
        GemColor.AZURE,
        GemColor.EMERALD,
        GemColor.GOLD,
        GemColor.VIOLET,
        GemColor.AMBER,
        GemColor.CYAN,
    )

    fun createCampaign(levelCount: Int = 30): List<LevelDefinition> = (1..levelCount).map(::createLevel)

    fun createLevel(id: Int): LevelDefinition {
        val tension = id - 1
        val frostDepth = min(2, 1 + (tension / 10))
        val collectibleTarget = when {
            id < 4 -> 0
            id < 9 -> 1
            id < 16 -> 2
            else -> 3
        }
        val moves = when {
            id < 6 -> 24
            id < 14 -> 22
            id < 24 -> 20
            else -> 18
        }
        val targetScore = 5_000 + (id * 900)
        val starThresholds = listOf(targetScore, (targetScore * 1.35f).toInt(), (targetScore * 1.7f).toInt())
        return LevelDefinition(
            id = id,
            moves = moves,
            targetScore = targetScore,
            tilePalette = palette.take(if (id < 8) 6 else 7),
            frostLayout = buildFrostPattern(id, frostDepth),
            collectiblesToCollect = collectibleTarget,
            collectibleSpawnColumns = listOf(1, 3, 4, 6),
            maxActiveCollectibles = if (collectibleTarget == 0) 0 else 1,
            shuffleCharges = if (id < 12) 1 else 2,
            starThresholds = starThresholds,
        )
    }

    private fun buildFrostPattern(levelId: Int, depth: Int): Map<Position, Int> {
        val pattern = mutableMapOf<Position, Int>()
        if (levelId <= 1) return pattern

        for (row in 2..5) {
            for (column in 1..6) {
                if ((row + column + levelId) % 2 == 0) {
                    pattern[Position(row, column)] = depth
                }
            }
        }

        if (levelId % 3 == 0) {
            for (column in 0..7 step 2) {
                pattern[Position(1, column)] = depth
                pattern[Position(6, column)] = depth
            }
        }

        if (levelId >= 12) {
            for (row in 0..7) {
                if (row != 3 && row != 4) {
                    pattern[Position(row, 0)] = depth
                    pattern[Position(row, 7)] = depth
                }
            }
        }

        return pattern
    }
}
