package com.codex.iskraworlds.engine

sealed interface BoardEvent {
    data class Swap(val from: Position, val to: Position) : BoardEvent
    data class SwapRejected(val from: Position, val to: Position) : BoardEvent
    data class SpecialCreated(val position: Position, val specialType: SpecialType, val color: GemColor?) : BoardEvent
    data class TilesCleared(
        val positions: Set<Position>,
        val cascadeIndex: Int,
        val scoreAwarded: Int,
        val comboMultiplier: Int,
        val frostHitPositions: Set<Position>,
    ) : BoardEvent

    data class SpecialTriggered(val activation: SpecialActivation, val cascadeIndex: Int) : BoardEvent
    data class TilesDropped(val movements: List<TileMovement>, val spawns: List<TileSpawn>, val cascadeIndex: Int) : BoardEvent
    data class CollectibleProgress(val collectedCount: Int, val targetCount: Int) : BoardEvent
    data class ComboChanged(val comboMultiplier: Int) : BoardEvent
    data class Reshuffled(val positions: Set<Position>) : BoardEvent
    data class ShuffleChargeUsed(val remainingCharges: Int) : BoardEvent
    data class LevelEnded(val playState: PlayState) : BoardEvent
}
