package com.codex.iskraworlds.engine

enum class GemColor {
    CRIMSON,
    AZURE,
    EMERALD,
    GOLD,
    VIOLET,
    AMBER,
    CYAN,
}

enum class SpecialType {
    NONE,
    HORIZONTAL,
    VERTICAL,
    BOMB,
    COLOR_BOMB,
    CROSS,
    LIGHTNING,
}

enum class PlayState {
    READY,
    WON,
    LOST,
}

data class Tile(
    val id: Long,
    val color: GemColor?,
    val special: SpecialType = SpecialType.NONE,
    val collectibleKind: String? = null,
) {
    val isCollectible: Boolean get() = collectibleKind != null
    val isMatchable: Boolean get() = !isCollectible && color != null
    val isSwappable: Boolean get() = !isCollectible
}

data class CellSnapshot(
    val position: Position,
    val tile: Tile?,
    val frostLayers: Int,
)

data class ObjectiveProgress(
    val targetScore: Int,
    val currentScore: Int,
    val frostToClear: Int,
    val frostRemaining: Int,
    val collectiblesToCollect: Int,
    val collectiblesCollected: Int,
) {
    val scoreComplete: Boolean get() = currentScore >= targetScore
    val frostComplete: Boolean get() = frostToClear == 0 || frostRemaining == 0
    val collectiblesComplete: Boolean get() = collectiblesToCollect == 0 || collectiblesCollected >= collectiblesToCollect
    val allComplete: Boolean get() = scoreComplete && frostComplete && collectiblesComplete
}

data class LevelDefinition(
    val id: Int,
    val moves: Int,
    val targetScore: Int,
    val tilePalette: List<GemColor>,
    val frostLayout: Map<Position, Int>,
    val collectiblesToCollect: Int,
    val collectibleSpawnColumns: List<Int>,
    val maxActiveCollectibles: Int,
    val shuffleCharges: Int,
    val starThresholds: List<Int>,
)

data class GameSnapshot(
    val level: LevelDefinition,
    val boardSize: Int,
    val board: List<List<CellSnapshot>>,
    val score: Int,
    val movesRemaining: Int,
    val comboMultiplier: Int,
    val peakComboMultiplier: Int,
    val shuffleCharges: Int,
    val objectives: ObjectiveProgress,
    val playState: PlayState,
)

data class TileSpawn(
    val tile: Tile,
    val position: Position,
    val spawnOffsetRows: Int,
)

data class TileMovement(
    val tileId: Long,
    val from: Position,
    val to: Position,
)

data class SpecialActivation(
    val origin: Position,
    val specialType: SpecialType,
    val affected: Set<Position>,
    val trail: List<Position> = emptyList(),
)

data class TurnResolution(
    val accepted: Boolean,
    val snapshot: GameSnapshot,
    val events: List<BoardEvent>,
    val scoreDelta: Int,
)
