package com.codex.iskraworlds.engine

import kotlin.math.abs
import kotlin.random.Random

class Match3Engine(
    private val level: LevelDefinition,
    seed: Int = level.id * 2_023,
) {
    private data class Cell(var tile: Tile?, var frostLayers: Int)

    private data class MatchGroup(val axis: Axis, val positions: Set<Position>)

    private data class MatchComponent(
        val positions: Set<Position>,
        val horizontalGroups: List<MatchGroup>,
        val verticalGroups: List<MatchGroup>,
    )

    private data class SpecialCreation(
        val position: Position,
        val specialType: SpecialType,
        val color: GemColor?,
    )

    private data class ActivationRequest(
        val position: Position,
        val tile: Tile,
        val targetColor: GemColor? = null,
    )

    private val random = Random(seed)
    private val boardSize = 8
    private val board: Array<Array<Cell>> = Array(boardSize) { row ->
        Array(boardSize) { column ->
            Cell(tile = null, frostLayers = level.frostLayout[Position(row, column)] ?: 0)
        }
    }

    private var nextTileId = 1L
    private var movesRemaining = level.moves
    private var score = 0
    private var comboMultiplier = 1
    private var peakComboMultiplier = 1
    private var collectiblesCollected = 0
    private var collectiblesRemainingToSpawn = level.collectiblesToCollect
    private var shuffleCharges = level.shuffleCharges
    private var playState = PlayState.READY

    init {
        fillFreshBoard()
    }

    fun snapshot(): GameSnapshot = GameSnapshot(
        level = level,
        boardSize = boardSize,
        board = List(boardSize) { row ->
            List(boardSize) { column ->
                CellSnapshot(
                    position = Position(row, column),
                    tile = board[row][column].tile?.copy(),
                    frostLayers = board[row][column].frostLayers,
                )
            }
        },
        score = score,
        movesRemaining = movesRemaining,
        comboMultiplier = comboMultiplier,
        peakComboMultiplier = peakComboMultiplier,
        shuffleCharges = shuffleCharges,
        objectives = ObjectiveProgress(
            targetScore = level.targetScore,
            currentScore = score,
            frostToClear = level.frostLayout.values.sum(),
            frostRemaining = board.sumOf { row -> row.sumOf { cell -> cell.frostLayers } },
            collectiblesToCollect = level.collectiblesToCollect,
            collectiblesCollected = collectiblesCollected,
        ),
        playState = playState,
    )

    fun useShufflePower(): TurnResolution {
        val events = mutableListOf<BoardEvent>()
        if (playState != PlayState.READY || shuffleCharges <= 0) {
            return TurnResolution(false, snapshot(), events, 0)
        }

        shuffleCharges -= 1
        score = (score - ScoreRules.SHUFFLE_PENALTY).coerceAtLeast(0)
        reshuffleMovableTiles(events)
        events += BoardEvent.ShuffleChargeUsed(shuffleCharges)
        return TurnResolution(true, snapshot(), events, -ScoreRules.SHUFFLE_PENALTY)
    }

    fun trySwap(from: Position, to: Position): TurnResolution {
        val events = mutableListOf<BoardEvent>()
        val startingScore = score
        if (playState != PlayState.READY || movesRemaining <= 0 || !from.isAdjacentTo(to)) {
            return TurnResolution(false, snapshot(), events, 0)
        }

        val fromCell = cellAt(from)
        val toCell = cellAt(to)
        val fromTile = fromCell.tile
        val toTile = toCell.tile
        if (fromTile == null || toTile == null || !fromTile.isSwappable || !toTile.isSwappable) {
            events += BoardEvent.SwapRejected(from, to)
            return TurnResolution(false, snapshot(), events, 0)
        }

        swapCells(from, to)
        events += BoardEvent.Swap(from, to)

        val forcedActivations = buildForcedActivations(from, to, fromTile, toTile)
        val matchesExist = forcedActivations.isNotEmpty() || findMatchGroups().isNotEmpty()
        if (!matchesExist) {
            swapCells(from, to)
            events += BoardEvent.SwapRejected(from, to)
            return TurnResolution(false, snapshot(), events, 0)
        }

        movesRemaining -= 1
        comboMultiplier = 1
        resolveBoard(events, forcedActivations, preferredAnchor = to)

        if (playState == PlayState.READY) {
            if (!hasPossibleMove()) {
                reshuffleMovableTiles(events)
            }
            updatePlayState(events)
        }

        return TurnResolution(true, snapshot(), events, score - startingScore)
    }

    private fun updatePlayState(events: MutableList<BoardEvent>) {
        val objectives = snapshot().objectives
        playState = when {
            objectives.allComplete -> PlayState.WON
            movesRemaining <= 0 -> PlayState.LOST
            else -> PlayState.READY
        }
        if (playState != PlayState.READY) {
            events += BoardEvent.LevelEnded(playState)
        }
    }

    private fun resolveBoard(
        events: MutableList<BoardEvent>,
        initialForcedActivations: List<ActivationRequest>,
        preferredAnchor: Position,
    ) {
        var cascadeIndex = 0
        var forcedActivations = initialForcedActivations

        while (true) {
            val matchGroups = findMatchGroups()
            if (matchGroups.isEmpty() && forcedActivations.isEmpty()) {
                comboMultiplier = 1
                break
            }

            cascadeIndex += 1
            comboMultiplier = cascadeIndex
            peakComboMultiplier = maxOf(peakComboMultiplier, comboMultiplier)
            events += BoardEvent.ComboChanged(comboMultiplier)

            val components = buildComponents(matchGroups)
            val specialCreations = components.mapNotNull { determineSpecialCreation(it, preferredAnchor) }
            val pendingActivations = ArrayDeque<ActivationRequest>()
            val queuedActivations = mutableSetOf<Position>()
            val clearedPositions = mutableSetOf<Position>()

            components.forEach { component ->
                clearedPositions += component.positions
            }
            specialCreations.forEach { clearedPositions.remove(it.position) }
            forcedActivations.forEach { activation ->
                if (queuedActivations.add(activation.position)) {
                    pendingActivations += activation
                }
            }

            clearedPositions.toList().forEach { position ->
                board[position.row][position.column].tile?.let { tile ->
                    if (tile.special != SpecialType.NONE && queuedActivations.add(position)) {
                        pendingActivations += ActivationRequest(position = position, tile = tile)
                    }
                }
            }

            val activatedOrigins = mutableSetOf<Position>()
            while (pendingActivations.isNotEmpty()) {
                val activation = pendingActivations.removeFirst()
                if (!activatedOrigins.add(activation.position)) continue
                val effect = activateSpecial(activation)
                if (effect.affected.isEmpty()) continue

                events += BoardEvent.SpecialTriggered(effect, cascadeIndex)
                score += (ScoreRules.SPECIAL_TRIGGER_SCORE * ScoreRules.comboMultiplierValue(comboMultiplier)).toInt()

                effect.affected.forEach { affected ->
                    val tile = board[affected.row][affected.column].tile
                    if (tile?.special != null &&
                        tile.special != SpecialType.NONE &&
                        affected !in activatedOrigins &&
                        queuedActivations.add(affected)
                    ) {
                        pendingActivations += ActivationRequest(affected, tile)
                    }
                }
                clearedPositions += effect.affected
            }

            specialCreations.forEach { creation ->
                val existing = board[creation.position.row][creation.position.column].tile
                board[creation.position.row][creation.position.column].tile = Tile(
                    id = existing?.id ?: nextTileId++,
                    color = creation.color,
                    special = creation.specialType,
                )
                events += BoardEvent.SpecialCreated(creation.position, creation.specialType, creation.color)
            }

            val actualClears = clearedPositions.filterTo(mutableSetOf()) { pos ->
                val tile = board[pos.row][pos.column].tile
                tile != null && !tile.isCollectible
            }

            val frostHits = mutableSetOf<Position>()
            actualClears.forEach { position ->
                board[position.row][position.column].tile = null
                val cell = cellAt(position)
                if (cell.frostLayers > 0) {
                    frostHits += position
                    score += (ScoreRules.FROST_LAYER_SCORE * ScoreRules.comboMultiplierValue(comboMultiplier)).toInt()
                    cell.frostLayers -= 1
                }
            }

            val tileScore = (actualClears.size * ScoreRules.BASE_TILE_SCORE * ScoreRules.comboMultiplierValue(comboMultiplier)).toInt()
            score += tileScore
            events += BoardEvent.TilesCleared(
                positions = actualClears,
                cascadeIndex = cascadeIndex,
                scoreAwarded = tileScore,
                comboMultiplier = comboMultiplier,
                frostHitPositions = frostHits,
            )

            collectBottomRelics(events)
            val drops = collapseAndRefill(cascadeIndex)
            if (drops.movements.isNotEmpty() || drops.spawns.isNotEmpty()) {
                events += BoardEvent.TilesDropped(drops.movements, drops.spawns, cascadeIndex)
            }
            collectBottomRelics(events)
            forcedActivations = emptyList()
        }
    }

    private data class DropResult(val movements: List<TileMovement>, val spawns: List<TileSpawn>)

    private fun collapseAndRefill(cascadeIndex: Int): DropResult {
        val movements = mutableListOf<TileMovement>()
        val spawns = mutableListOf<TileSpawn>()

        for (column in 0 until boardSize) {
            var writeRow = boardSize - 1
            for (row in boardSize - 1 downTo 0) {
                val tile = board[row][column].tile ?: continue
                if (row != writeRow) {
                    board[writeRow][column].tile = tile
                    board[row][column].tile = null
                    movements += TileMovement(tile.id, Position(row, column), Position(writeRow, column))
                }
                writeRow -= 1
            }

            var spawnOffset = 1
            while (writeRow >= 0) {
                val tile = createSpawnTile(column)
                board[writeRow][column].tile = tile
                spawns += TileSpawn(tile, Position(writeRow, column), spawnOffset)
                writeRow -= 1
                spawnOffset += 1
            }
        }

        return DropResult(movements, spawns)
    }

    private fun collectBottomRelics(events: MutableList<BoardEvent>) {
        var collectedThisPass = 0
        for (column in 0 until boardSize) {
            val tile = board[boardSize - 1][column].tile ?: continue
            if (tile.isCollectible) {
                board[boardSize - 1][column].tile = null
                collectiblesCollected += 1
                score += ScoreRules.COLLECTIBLE_SCORE
                collectedThisPass += 1
            }
        }
        if (collectedThisPass > 0) {
            events += BoardEvent.CollectibleProgress(collectiblesCollected, level.collectiblesToCollect)
            val followUp = collapseAndRefill(cascadeIndex = 0)
            if (followUp.movements.isNotEmpty() || followUp.spawns.isNotEmpty()) {
                events += BoardEvent.TilesDropped(followUp.movements, followUp.spawns, cascadeIndex = 0)
            }
        }
    }

    private fun buildForcedActivations(
        from: Position,
        to: Position,
        fromTile: Tile,
        toTile: Tile,
    ): List<ActivationRequest> {
        val result = mutableListOf<ActivationRequest>()

        if (fromTile.special == SpecialType.NONE && toTile.special == SpecialType.NONE) return result

        when {
            fromTile.special == SpecialType.COLOR_BOMB && toTile.special == SpecialType.COLOR_BOMB -> {
                result += ActivationRequest(to, board[to.row][to.column].tile!!, null)
                result += ActivationRequest(from, board[from.row][from.column].tile!!, null)
            }

            fromTile.special == SpecialType.COLOR_BOMB -> {
                result += ActivationRequest(from, board[from.row][from.column].tile!!, toTile.color)
            }

            toTile.special == SpecialType.COLOR_BOMB -> {
                result += ActivationRequest(to, board[to.row][to.column].tile!!, fromTile.color)
            }

            else -> {
                result += ActivationRequest(from, board[from.row][from.column].tile!!)
                result += ActivationRequest(to, board[to.row][to.column].tile!!)
            }
        }
        return result
    }

    private fun activateSpecial(request: ActivationRequest): SpecialActivation {
        val position = request.position
        val tile = cellAt(position).tile ?: return SpecialActivation(position, request.tile.special, emptySet())

        val affected = when (tile.special) {
            SpecialType.NONE -> emptySet()
            SpecialType.HORIZONTAL -> (0 until boardSize).mapTo(mutableSetOf()) { Position(position.row, it) }
            SpecialType.VERTICAL -> (0 until boardSize).mapTo(mutableSetOf()) { Position(it, position.column) }
            SpecialType.BOMB -> buildRadiusSet(position, radius = 1)
            SpecialType.CROSS -> {
                val row = (0 until boardSize).map { Position(position.row, it) }
                val column = (0 until boardSize).map { Position(it, position.column) }
                (row + column).toMutableSet()
            }
            SpecialType.COLOR_BOMB -> {
                val target = request.targetColor ?: mostCommonColor()
                board.indices.flatMap { row ->
                    board.indices.mapNotNull { column ->
                        val targetTile = board[row][column].tile
                        if (targetTile?.color == target) Position(row, column) else null
                    }
                }.toMutableSet()
            }
            SpecialType.LIGHTNING -> {
                val baseColor = tile.color ?: mostCommonColor()
                val targets = board.indices.flatMap { row ->
                    board.indices.mapNotNull { column ->
                        val candidate = board[row][column].tile
                        if (candidate?.color == baseColor && candidate.id != tile.id) Position(row, column) else null
                    }
                }.sortedBy { abs(it.row - position.row) + abs(it.column - position.column) }
                (targets.take(8) + position).toMutableSet()
            }
        }

        return SpecialActivation(
            origin = position,
            specialType = tile.special,
            affected = affected,
            trail = if (tile.special == SpecialType.LIGHTNING) affected.sortedBy { it.row * 10 + it.column } else emptyList(),
        )
    }

    private fun buildRadiusSet(center: Position, radius: Int): Set<Position> {
        val positions = mutableSetOf<Position>()
        for (row in (center.row - radius)..(center.row + radius)) {
            for (column in (center.column - radius)..(center.column + radius)) {
                if (row in 0 until boardSize && column in 0 until boardSize) {
                    positions += Position(row, column)
                }
            }
        }
        return positions
    }

    private fun determineSpecialCreation(component: MatchComponent, preferredAnchor: Position): SpecialCreation? {
        val anchor = when {
            preferredAnchor in component.positions -> preferredAnchor
            component.horizontalGroups.isNotEmpty() && component.verticalGroups.isNotEmpty() ->
                component.positions.firstOrNull { position ->
                    component.horizontalGroups.any { position in it.positions } &&
                        component.verticalGroups.any { position in it.positions }
                }
            else -> component.positions.sortedWith(compareBy<Position> { it.row }.thenBy { it.column }).firstOrNull()
        } ?: return null

        val tile = board[anchor.row][anchor.column].tile ?: return null
        if (tile.isCollectible) return null

        val specialType = when {
            component.horizontalGroups.isNotEmpty() && component.verticalGroups.isNotEmpty() -> {
                val longestHorizontal = component.horizontalGroups.maxOf { it.positions.size }
                val longestVertical = component.verticalGroups.maxOf { it.positions.size }
                if (longestHorizontal >= 4 && longestVertical >= 4) {
                    SpecialType.CROSS
                } else {
                    SpecialType.BOMB
                }
            }

            component.positions.size >= 6 -> SpecialType.LIGHTNING
            component.positions.size >= 5 -> SpecialType.COLOR_BOMB
            component.positions.size == 4 -> {
                if (component.horizontalGroups.isNotEmpty()) SpecialType.HORIZONTAL else SpecialType.VERTICAL
            }

            else -> SpecialType.NONE
        }

        return if (specialType == SpecialType.NONE) {
            null
        } else {
            SpecialCreation(anchor, specialType, if (specialType == SpecialType.COLOR_BOMB) null else tile.color)
        }
    }

    private fun findMatchGroups(): List<MatchGroup> {
        val groups = mutableListOf<MatchGroup>()

        for (row in 0 until boardSize) {
            var column = 0
            while (column < boardSize) {
                val startTile = board[row][column].tile
                if (startTile?.isMatchable != true) {
                    column += 1
                    continue
                }

                var end = column + 1
                while (end < boardSize && board[row][end].tile?.color == startTile.color) {
                    end += 1
                }

                if (end - column >= 3) {
                    groups += MatchGroup(
                        axis = Axis.HORIZONTAL,
                        positions = (column until end).mapTo(mutableSetOf()) { Position(row, it) },
                    )
                }
                column = end
            }
        }

        for (column in 0 until boardSize) {
            var row = 0
            while (row < boardSize) {
                val startTile = board[row][column].tile
                if (startTile?.isMatchable != true) {
                    row += 1
                    continue
                }

                var end = row + 1
                while (end < boardSize && board[end][column].tile?.color == startTile.color) {
                    end += 1
                }

                if (end - row >= 3) {
                    groups += MatchGroup(
                        axis = Axis.VERTICAL,
                        positions = (row until end).mapTo(mutableSetOf()) { Position(it, column) },
                    )
                }
                row = end
            }
        }

        return groups
    }

    private fun buildComponents(groups: List<MatchGroup>): List<MatchComponent> {
        if (groups.isEmpty()) return emptyList()

        val positionGroups = mutableMapOf<Position, MutableList<MatchGroup>>()
        groups.forEach { group ->
            group.positions.forEach { position ->
                positionGroups.getOrPut(position) { mutableListOf() } += group
            }
        }

        val visited = mutableSetOf<Position>()
        val components = mutableListOf<MatchComponent>()

        positionGroups.keys.forEach { start ->
            if (!visited.add(start)) return@forEach
            val queue = ArrayDeque<Position>()
            val componentPositions = mutableSetOf<Position>()
            val componentGroups = mutableSetOf<MatchGroup>()
            queue += start

            while (queue.isNotEmpty()) {
                val position = queue.removeFirst()
                componentPositions += position
                positionGroups[position].orEmpty().forEach { group ->
                    if (componentGroups.add(group)) {
                        group.positions.forEach { member ->
                            if (visited.add(member)) {
                                queue += member
                            }
                        }
                    }
                }
            }

            components += MatchComponent(
                positions = componentPositions,
                horizontalGroups = componentGroups.filter { it.axis == Axis.HORIZONTAL },
                verticalGroups = componentGroups.filter { it.axis == Axis.VERTICAL },
            )
        }

        return components
    }

    private fun fillFreshBoard() {
        do {
            for (row in 0 until boardSize) {
                for (column in 0 until boardSize) {
                    board[row][column].tile = null
                }
            }

            for (row in 0 until boardSize) {
                for (column in 0 until boardSize) {
                    board[row][column].tile = createSafeTile(row, column)
                }
            }
        } while (findMatchGroups().isNotEmpty() || !hasPossibleMove())
    }

    private fun createSafeTile(row: Int, column: Int): Tile {
        val validColors = level.tilePalette.shuffled(random).filter { color ->
            !(column >= 2 &&
                board[row][column - 1].tile?.color == color &&
                board[row][column - 2].tile?.color == color) &&
                !(row >= 2 &&
                    board[row - 1][column].tile?.color == color &&
                    board[row - 2][column].tile?.color == color)
        }
        val color = validColors.firstOrNull() ?: level.tilePalette.random(random)
        return Tile(id = nextTileId++, color = color)
    }

    private fun createSpawnTile(column: Int): Tile {
        val activeCollectibles = board.sumOf { row -> row.count { it.tile?.isCollectible == true } }
        if (collectiblesRemainingToSpawn > 0 &&
            level.maxActiveCollectibles > 0 &&
            activeCollectibles < level.maxActiveCollectibles &&
            column in level.collectibleSpawnColumns &&
            random.nextInt(100) < 32
        ) {
            collectiblesRemainingToSpawn -= 1
            return Tile(
                id = nextTileId++,
                color = null,
                collectibleKind = "relic",
            )
        }

        return Tile(
            id = nextTileId++,
            color = level.tilePalette.random(random),
        )
    }

    private fun hasPossibleMove(): Boolean {
        for (row in 0 until boardSize) {
            for (column in 0 until boardSize) {
                val current = Position(row, column)
                val tile = board[row][column].tile ?: continue
                if (tile.special != SpecialType.NONE) return true

                listOf(Position(row + 1, column), Position(row, column + 1))
                    .filter { it.row in 0 until boardSize && it.column in 0 until boardSize }
                    .forEach { other ->
                        val otherTile = board[other.row][other.column].tile ?: return@forEach
                        if (!tile.isSwappable || !otherTile.isSwappable) return@forEach

                        swapCells(current, other)
                        val hasMatch = findMatchGroups().isNotEmpty()
                        swapCells(current, other)
                        if (hasMatch) return true
                    }
            }
        }
        return false
    }

    private fun reshuffleMovableTiles(events: MutableList<BoardEvent>) {
        val movableTiles = mutableListOf<Tile>()
        val positions = mutableListOf<Position>()
        for (row in 0 until boardSize) {
            for (column in 0 until boardSize) {
                val tile = board[row][column].tile ?: continue
                if (tile.isCollectible) continue
                movableTiles += tile.copy(id = tile.id)
                positions += Position(row, column)
                board[row][column].tile = null
            }
        }

        do {
            movableTiles.shuffle(random)
            positions.forEachIndexed { index, position ->
                board[position.row][position.column].tile = movableTiles[index]
            }
        } while (findMatchGroups().isNotEmpty() || !hasPossibleMove())

        events += BoardEvent.Reshuffled(positions.toSet())
    }

    private fun mostCommonColor(): GemColor {
        return board.asSequence()
            .flatMap { row -> row.asSequence() }
            .mapNotNull { it.tile?.color }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?: level.tilePalette.first()
    }

    private fun swapCells(a: Position, b: Position) {
        val temp = board[a.row][a.column].tile
        board[a.row][a.column].tile = board[b.row][b.column].tile
        board[b.row][b.column].tile = temp
    }

    private fun cellAt(position: Position): Cell = board[position.row][position.column]
}
