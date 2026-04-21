package com.codex.iskraworlds.engine

internal object ScoreRules {
    const val BASE_TILE_SCORE = 60
    const val FROST_LAYER_SCORE = 35
    const val COLLECTIBLE_SCORE = 450
    const val SPECIAL_TRIGGER_SCORE = 180
    const val SHUFFLE_PENALTY = 120

    fun comboMultiplierValue(multiplier: Int): Float = 1f + ((multiplier - 1) * 0.35f)
}
