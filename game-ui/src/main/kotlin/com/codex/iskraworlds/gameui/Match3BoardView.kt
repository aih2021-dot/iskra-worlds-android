package com.codex.iskraworlds.gameui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.animation.doOnEnd
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withRotation
import androidx.core.graphics.withSave
import com.codex.iskraworlds.engine.BoardEvent
import com.codex.iskraworlds.engine.CellSnapshot
import com.codex.iskraworlds.engine.GameSnapshot
import com.codex.iskraworlds.engine.GemColor
import com.codex.iskraworlds.engine.Position
import com.codex.iskraworlds.engine.SpecialActivation
import com.codex.iskraworlds.engine.SpecialType
import com.codex.iskraworlds.engine.Tile
import com.codex.iskraworlds.engine.TurnResolution
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.min
import kotlin.math.roundToInt

class Match3BoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    private data class RenderTile(
        var tile: Tile,
        var row: Float,
        var column: Float,
        var alpha: Float = 1f,
        var scale: Float = 1f,
    )

    private data class OverlayEffect(
        val activation: SpecialActivation,
        var progress: Float = 0f,
        var alpha: Float = 1f,
    )

    private data class Burst(
        val position: Position,
        val color: Int,
        var progress: Float = 0f,
    )

    private val viewScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val renderTiles = linkedMapOf<Long, RenderTile>()
    private val overlayEffects = mutableListOf<OverlayEffect>()
    private val bursts = mutableListOf<Burst>()

    private var boardSnapshot: GameSnapshot? = null
    private var boardSkin: BoardSkin? = null
    private var atlasBitmap: Bitmap? = null
    private var animationJob: Job? = null
    private var isAnimating = false

    private val boardRect = RectF()
    private val sourceRect = Rect()
    private val destinationRect = RectF()
    private val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        maskFilter = BlurMaskFilter(18f, BlurMaskFilter.Blur.NORMAL)
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.resources.displayMetrics.density * 2.4f
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = context.resources.displayMetrics.density * 4f
        pathEffect = CornerPathEffect(context.resources.displayMetrics.density * 12f)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(80, 8, 12, 20)
    }

    var onSwapRequested: ((Position, Position) -> Unit)? = null
    private var touchAnchor: Position? = null

    fun bind(snapshot: GameSnapshot, skin: BoardSkin, resolution: TurnResolution? = null) {
        boardSnapshot = snapshot
        if (boardSkin != skin || atlasBitmap == null) {
            boardSkin = skin
            atlasBitmap = loadAtlasBitmap(skin.atlasResId)
        }

        if (renderTiles.isEmpty()) {
            syncTiles(snapshot)
        }

        if (resolution != null) {
            playResolution(resolution)
        } else if (!isAnimating) {
            syncTiles(snapshot)
        }

        invalidate()
    }

    fun clearAnimations() {
        animationJob?.cancel()
        isAnimating = false
        overlayEffects.clear()
        bursts.clear()
        boardSnapshot?.let(::syncTiles)
        invalidate()
    }

    override fun onDetachedFromWindow() {
        animationJob?.cancel()
        viewScope.cancel()
        atlasBitmap?.recycle()
        atlasBitmap = null
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desired = (resources.displayMetrics.density * 340f).roundToInt()
        val width = resolveSize(desired, widthMeasureSpec)
        val height = resolveSize(desired, heightMeasureSpec)
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val snapshot = boardSnapshot ?: return
        val skin = boardSkin ?: return
        val atlas = atlasBitmap ?: return

        val boardSize = snapshot.boardSize
        val padding = resources.displayMetrics.density * 18f
        val available = min(width.toFloat(), height.toFloat()) - (padding * 2f)
        val left = (width - available) / 2f
        val top = (height - available) / 2f
        boardRect.set(left, top, left + available, top + available)
        val cellSize = available / boardSize
        val corner = cellSize * 0.2f

        boardPaint.shader = LinearGradient(
            boardRect.left,
            boardRect.top,
            boardRect.right,
            boardRect.bottom,
            skin.backgroundColor,
            Color.argb(235, Color.red(skin.backgroundColor), Color.green(skin.backgroundColor), Color.blue(skin.backgroundColor)),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(boardRect, corner * 1.2f, corner * 1.2f, boardPaint)

        strokePaint.color = skin.strokeColor
        canvas.drawRoundRect(boardRect, corner * 1.2f, corner * 1.2f, strokePaint)

        for (row in 0 until boardSize) {
            for (column in 0 until boardSize) {
                val cell = snapshot.board[row][column]
                destinationRect.set(
                    boardRect.left + (column * cellSize) + cellSize * 0.08f,
                    boardRect.top + (row * cellSize) + cellSize * 0.08f,
                    boardRect.left + ((column + 1) * cellSize) - cellSize * 0.08f,
                    boardRect.top + ((row + 1) * cellSize) - cellSize * 0.08f,
                )
                cellPaint.color = skin.cellColor
                canvas.drawRoundRect(destinationRect, corner, corner, cellPaint)
                if (cell.frostLayers > 0) {
                    drawFrost(canvas, destinationRect, cell.frostLayers, skin)
                }
            }
        }

        renderTiles.values.forEach { tile ->
            drawTile(canvas, atlas, tile, skin, boardRect, cellSize, corner)
        }

        bursts.forEach { burst ->
            drawBurst(canvas, burst, boardRect, cellSize)
        }
        overlayEffects.forEach { effect ->
            drawOverlay(canvas, effect, boardRect, cellSize, skin)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val snapshot = boardSnapshot ?: return false
        if (isAnimating || snapshot.playState != com.codex.iskraworlds.engine.PlayState.READY) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchAnchor = resolvePosition(event.x, event.y, snapshot.boardSize)
                return touchAnchor != null
            }

            MotionEvent.ACTION_UP -> {
                val start = touchAnchor
                val end = resolvePosition(event.x, event.y, snapshot.boardSize)
                touchAnchor = null
                if (start != null && end != null && start.isAdjacentTo(end)) {
                    onSwapRequested?.invoke(start, end)
                    return true
                }
            }

            MotionEvent.ACTION_CANCEL -> touchAnchor = null
        }
        return super.onTouchEvent(event)
    }

    private fun resolvePosition(x: Float, y: Float, boardSize: Int): Position? {
        if (!boardRect.contains(x, y)) return null
        val cellSize = boardRect.width() / boardSize
        val row = ((y - boardRect.top) / cellSize).toInt()
        val column = ((x - boardRect.left) / cellSize).toInt()
        return if (row in 0 until boardSize && column in 0 until boardSize) {
            Position(row, column)
        } else {
            null
        }
    }

    private fun syncTiles(snapshot: GameSnapshot) {
        renderTiles.clear()
        snapshot.board.flatten().forEach { cell ->
            cell.tile?.let { tile ->
                renderTiles[tile.id] = RenderTile(
                    tile = tile,
                    row = cell.position.row.toFloat(),
                    column = cell.position.column.toFloat(),
                )
            }
        }
    }

    private fun playResolution(resolution: TurnResolution) {
        animationJob?.cancel()
        animationJob = viewScope.launch {
            isAnimating = true
            for (event in resolution.events) {
                when (event) {
                    is BoardEvent.Swap -> animateSwap(event.from, event.to, rejected = false)
                    is BoardEvent.SwapRejected -> animateSwap(event.from, event.to, rejected = true)
                    is BoardEvent.SpecialCreated -> {
                        val tile = tileAt(event.position) ?: continue
                        tile.tile = tile.tile.copy(special = event.specialType, color = event.color ?: tile.tile.color)
                        invalidate()
                    }
                    is BoardEvent.TilesCleared -> animateClear(event)
                    is BoardEvent.SpecialTriggered -> animateSpecial(event.activation)
                    is BoardEvent.TilesDropped -> animateDrops(event.movements, event.spawns)
                    is BoardEvent.Reshuffled -> animateReshuffle()
                    else -> Unit
                }
            }
            boardSnapshot = resolution.snapshot
            syncTiles(resolution.snapshot)
            overlayEffects.clear()
            bursts.clear()
            isAnimating = false
            invalidate()
        }
    }

    private suspend fun animateSwap(from: Position, to: Position, rejected: Boolean) {
        val first = tileAt(from) ?: return
        val second = tileAt(to) ?: return
        val firstStartRow = first.row
        val firstStartColumn = first.column
        val secondStartRow = second.row
        val secondStartColumn = second.column

        tween(120L) { progress ->
            first.row = lerp(firstStartRow, to.row.toFloat(), progress)
            first.column = lerp(firstStartColumn, to.column.toFloat(), progress)
            second.row = lerp(secondStartRow, from.row.toFloat(), progress)
            second.column = lerp(secondStartColumn, from.column.toFloat(), progress)
        }

        if (rejected) {
            tween(110L) { progress ->
                first.row = lerp(to.row.toFloat(), firstStartRow, progress)
                first.column = lerp(to.column.toFloat(), firstStartColumn, progress)
                second.row = lerp(from.row.toFloat(), secondStartRow, progress)
                second.column = lerp(from.column.toFloat(), secondStartColumn, progress)
            }
        }

        first.row = if (rejected) firstStartRow else to.row.toFloat()
        first.column = if (rejected) firstStartColumn else to.column.toFloat()
        second.row = if (rejected) secondStartRow else from.row.toFloat()
        second.column = if (rejected) secondStartColumn else from.column.toFloat()
        invalidate()
    }

    private suspend fun animateClear(event: BoardEvent.TilesCleared) {
        val affectedTiles = event.positions.mapNotNull { tileAt(it) }
        event.positions.forEach {
            val color = tileAt(it)?.tile?.color?.let(::themeColor) ?: Color.WHITE
            bursts += Burst(position = it, color = color)
        }

        tween(170L) { progress ->
            affectedTiles.forEach { tile ->
                tile.alpha = 1f - progress
                tile.scale = 1f + (0.18f * progress)
            }
            bursts.forEach { burst -> burst.progress = progress }
        }

        affectedTiles.forEach { tile ->
            renderTiles.remove(tile.tile.id)
        }
        bursts.clear()
        invalidate()
    }

    private suspend fun animateSpecial(activation: SpecialActivation) {
        val overlay = OverlayEffect(activation)
        overlayEffects += overlay
        tween(220L) { progress ->
            overlay.progress = progress
            overlay.alpha = 1f - (progress * 0.7f)
        }
        overlayEffects.remove(overlay)
        invalidate()
    }

    private suspend fun animateDrops(
        movements: List<com.codex.iskraworlds.engine.TileMovement>,
        spawns: List<com.codex.iskraworlds.engine.TileSpawn>,
    ) {
        val animated = mutableListOf<RenderTile>()
        movements.forEach { movement ->
            val tile = renderTiles[movement.tileId] ?: return@forEach
            tile.row = movement.from.row.toFloat()
            tile.column = movement.from.column.toFloat()
            animated += tile
        }

        spawns.forEach { spawn ->
            val tile = RenderTile(
                tile = spawn.tile,
                row = spawn.position.row - spawn.spawnOffsetRows.toFloat(),
                column = spawn.position.column.toFloat(),
                alpha = 0f,
                scale = 0.86f,
            )
            renderTiles[spawn.tile.id] = tile
            animated += tile
        }

        tween(230L) { progress ->
            movements.forEach { movement ->
                renderTiles[movement.tileId]?.let { tile ->
                    tile.row = lerp(movement.from.row.toFloat(), movement.to.row.toFloat(), progress)
                    tile.column = movement.to.column.toFloat()
                    tile.alpha = 1f
                    tile.scale = 1f
                }
            }
            spawns.forEach { spawn ->
                renderTiles[spawn.tile.id]?.let { tile ->
                    tile.row = lerp(
                        spawn.position.row - spawn.spawnOffsetRows.toFloat(),
                        spawn.position.row.toFloat(),
                        progress,
                    )
                    tile.alpha = lerp(0.2f, 1f, progress)
                    tile.scale = lerp(0.86f, 1f, progress)
                }
            }
        }

        animated.forEach {
            it.alpha = 1f
            it.scale = 1f
        }
        invalidate()
    }

    private suspend fun animateReshuffle() {
        tween(180L) { progress ->
            renderTiles.values.forEach { tile ->
                tile.scale = 1f + (0.12f * kotlin.math.sin(progress * Math.PI).toFloat())
            }
        }
        renderTiles.values.forEach { it.scale = 1f }
        invalidate()
    }

    private fun drawTile(
        canvas: Canvas,
        atlas: Bitmap,
        renderTile: RenderTile,
        skin: BoardSkin,
        boardRect: RectF,
        cellSize: Float,
        corner: Float,
    ) {
        val left = boardRect.left + (renderTile.column * cellSize) + cellSize * 0.06f
        val top = boardRect.top + (renderTile.row * cellSize) + cellSize * 0.06f
        destinationRect.set(left, top, left + cellSize * 0.88f, top + cellSize * 0.88f)
        val tileRect = RectF(destinationRect)
        canvas.withSave {
            translate(tileRect.centerX(), tileRect.centerY())
            scale(renderTile.scale, renderTile.scale)
            tileRect.offset(-tileRect.centerX(), -tileRect.centerY())

            shadowPaint.alpha = (80 * renderTile.alpha).toInt()
            drawRoundRect(tileRect, corner, corner, shadowPaint)

            tilePaint.alpha = (255 * renderTile.alpha).toInt()
            glowPaint.color = Color.argb((renderTile.alpha * 80).toInt(), Color.red(skin.glowColor), Color.green(skin.glowColor), Color.blue(skin.glowColor))
            drawRoundRect(tileRect, corner, corner, glowPaint)

            val index = atlasIndexFor(renderTile.tile)
            val sourceWidth = atlas.width / 4
            val sourceHeight = atlas.height / 2
            val srcColumn = index % 4
            val srcRow = index / 4
            sourceRect.set(
                srcColumn * sourceWidth,
                srcRow * sourceHeight,
                (srcColumn + 1) * sourceWidth,
                (srcRow + 1) * sourceHeight,
            )
            drawBitmap(atlas, sourceRect, tileRect, tilePaint)
            drawSpecialOverlay(this, tileRect, renderTile.tile, skin, renderTile.alpha)
        }
    }

    private fun drawSpecialOverlay(canvas: Canvas, rect: RectF, tile: Tile, skin: BoardSkin, alpha: Float) {
        if (tile.special == SpecialType.NONE) return

        fillPaint.color = Color.argb((alpha * 120).toInt(), Color.red(skin.accentColor), Color.green(skin.accentColor), Color.blue(skin.accentColor))
        accentPaint.color = Color.argb((alpha * 245).toInt(), 255, 255, 255)
        val inset = rect.width() * 0.18f
        when (tile.special) {
            SpecialType.HORIZONTAL -> canvas.drawRoundRect(
                RectF(rect.left + inset * 0.35f, rect.centerY() - inset * 0.35f, rect.right - inset * 0.35f, rect.centerY() + inset * 0.35f),
                inset,
                inset,
                fillPaint,
            )

            SpecialType.VERTICAL -> canvas.drawRoundRect(
                RectF(rect.centerX() - inset * 0.35f, rect.top + inset * 0.35f, rect.centerX() + inset * 0.35f, rect.bottom - inset * 0.35f),
                inset,
                inset,
                fillPaint,
            )

            SpecialType.BOMB -> {
                canvas.drawCircle(rect.centerX(), rect.centerY(), rect.width() * 0.18f, fillPaint)
                accentPaint.style = Paint.Style.STROKE
                canvas.drawCircle(rect.centerX(), rect.centerY(), rect.width() * 0.26f, accentPaint)
            }

            SpecialType.COLOR_BOMB -> {
                accentPaint.style = Paint.Style.STROKE
                for (rotation in 0 until 360 step 45) {
                    canvas.withRotation(rotation.toFloat(), rect.centerX(), rect.centerY()) {
                        canvas.drawLine(rect.centerX(), rect.centerY() - inset * 0.9f, rect.centerX(), rect.centerY() - inset * 1.4f, accentPaint)
                    }
                }
                canvas.drawCircle(rect.centerX(), rect.centerY(), rect.width() * 0.14f, fillPaint)
            }

            SpecialType.CROSS -> {
                accentPaint.style = Paint.Style.STROKE
                canvas.drawLine(rect.left + inset, rect.centerY(), rect.right - inset, rect.centerY(), accentPaint)
                canvas.drawLine(rect.centerX(), rect.top + inset, rect.centerX(), rect.bottom - inset, accentPaint)
            }

            SpecialType.LIGHTNING -> {
                val path = Path().apply {
                    moveTo(rect.left + inset, rect.top + inset)
                    lineTo(rect.centerX(), rect.centerY() - inset * 0.4f)
                    lineTo(rect.centerX() - inset * 0.2f, rect.centerY() + inset * 0.25f)
                    lineTo(rect.right - inset, rect.bottom - inset)
                }
                accentPaint.style = Paint.Style.STROKE
                canvas.drawPath(path, accentPaint)
            }

            SpecialType.NONE -> Unit
        }
    }

    private fun drawOverlay(
        canvas: Canvas,
        overlay: OverlayEffect,
        boardRect: RectF,
        cellSize: Float,
        skin: BoardSkin,
    ) {
        when (overlay.activation.specialType) {
            SpecialType.HORIZONTAL, SpecialType.VERTICAL, SpecialType.CROSS -> {
                accentPaint.color = Color.argb((overlay.alpha * 255).toInt(), Color.red(skin.glowColor), Color.green(skin.glowColor), Color.blue(skin.glowColor))
                accentPaint.strokeWidth = cellSize * 0.18f
                overlay.activation.affected.forEach { position ->
                    val centerX = boardRect.left + (position.column + 0.5f) * cellSize
                    val centerY = boardRect.top + (position.row + 0.5f) * cellSize
                    canvas.drawCircle(centerX, centerY, (cellSize * 0.1f) + (overlay.progress * cellSize * 0.12f), accentPaint)
                }
            }

            SpecialType.BOMB -> {
                val centerX = boardRect.left + (overlay.activation.origin.column + 0.5f) * cellSize
                val centerY = boardRect.top + (overlay.activation.origin.row + 0.5f) * cellSize
                fillPaint.shader = RadialGradient(
                    centerX,
                    centerY,
                    cellSize * (0.2f + overlay.progress * 1.6f),
                    Color.argb((overlay.alpha * 180).toInt(), 255, 215, 120),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(centerX, centerY, cellSize * (0.2f + overlay.progress * 1.5f), fillPaint)
                fillPaint.shader = null
            }

            SpecialType.COLOR_BOMB -> {
                fillPaint.color = Color.argb((overlay.alpha * 80).toInt(), 255, 255, 255)
                canvas.drawRoundRect(boardRect, cellSize * 0.22f, cellSize * 0.22f, fillPaint)
            }

            SpecialType.LIGHTNING -> {
                val path = Path()
                overlay.activation.trail.forEachIndexed { index, position ->
                    val x = boardRect.left + (position.column + 0.5f) * cellSize
                    val y = boardRect.top + (position.row + 0.5f) * cellSize
                    if (index == 0) {
                        path.moveTo(x, y)
                    } else {
                        path.lineTo(x, y)
                    }
                }
                accentPaint.color = Color.argb((overlay.alpha * 255).toInt(), 180, 235, 255)
                accentPaint.strokeWidth = cellSize * 0.11f
                canvas.drawPath(path, accentPaint)
            }

            else -> Unit
        }
    }

    private fun drawBurst(canvas: Canvas, burst: Burst, boardRect: RectF, cellSize: Float) {
        val centerX = boardRect.left + (burst.position.column + 0.5f) * cellSize
        val centerY = boardRect.top + (burst.position.row + 0.5f) * cellSize
        fillPaint.color = Color.argb(((1f - burst.progress) * 180).toInt(), Color.red(burst.color), Color.green(burst.color), Color.blue(burst.color))
        for (index in 0 until 5) {
            val angle = (index / 5f) * (Math.PI * 2f)
            val radius = (burst.progress * cellSize * 0.42f)
            val dotX = centerX + (kotlin.math.cos(angle).toFloat() * radius)
            val dotY = centerY + (kotlin.math.sin(angle).toFloat() * radius)
            canvas.drawCircle(dotX, dotY, cellSize * (0.04f + ((1f - burst.progress) * 0.05f)), fillPaint)
        }
    }

    private fun drawFrost(canvas: Canvas, rect: RectF, frostLayers: Int, skin: BoardSkin) {
        fillPaint.shader = LinearGradient(
            rect.left,
            rect.top,
            rect.right,
            rect.bottom,
            Color.argb(170, 240, 250, 255),
            Color.argb(90, 135, 210, 255),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(rect, rect.width() * 0.18f, rect.width() * 0.18f, fillPaint)
        fillPaint.shader = null
        if (frostLayers > 1) {
            strokePaint.color = Color.argb(220, 255, 255, 255)
            canvas.drawRoundRect(rect.insetCopy(rect.width() * 0.1f), rect.width() * 0.16f, rect.width() * 0.16f, strokePaint)
        }
    }

    private fun atlasIndexFor(tile: Tile): Int {
        if (tile.isCollectible) return 7
        return when (tile.color ?: GemColor.CRIMSON) {
            GemColor.CRIMSON -> 0
            GemColor.AZURE -> 1
            GemColor.EMERALD -> 2
            GemColor.GOLD -> 3
            GemColor.VIOLET -> 4
            GemColor.AMBER -> 5
            GemColor.CYAN -> 6
        }
    }

    private fun themeColor(color: GemColor): Int = when (color) {
        GemColor.CRIMSON -> Color.parseColor("#FF5A78")
        GemColor.AZURE -> Color.parseColor("#55C8FF")
        GemColor.EMERALD -> Color.parseColor("#69F0B1")
        GemColor.GOLD -> Color.parseColor("#FFD05A")
        GemColor.VIOLET -> Color.parseColor("#BA8CFF")
        GemColor.AMBER -> Color.parseColor("#FF9D54")
        GemColor.CYAN -> Color.parseColor("#5AF3FF")
    }

    private fun tileAt(position: Position): RenderTile? = renderTiles.values.firstOrNull {
        it.row.roundToInt() == position.row && it.column.roundToInt() == position.column
    }

    private suspend fun tween(durationMillis: Long, onUpdate: (Float) -> Unit) {
        suspendCancellableCoroutine { continuation ->
            val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = durationMillis
                addUpdateListener {
                    onUpdate(it.animatedValue as Float)
                    invalidate()
                }
                doOnEnd {
                    if (continuation.isActive) continuation.resume(Unit)
                }
            }
            continuation.invokeOnCancellation { animator.cancel() }
            animator.start()
        }
    }

    private fun lerp(start: Float, end: Float, progress: Float): Float = start + ((end - start) * progress)

    private fun RectF.insetCopy(inset: Float): RectF = RectF(left + inset, top + inset, right - inset, bottom - inset)

    private fun loadAtlasBitmap(resId: Int): Bitmap? {
        val drawable = ResourcesCompat.getDrawable(resources, resId, context.theme) ?: return BitmapFactory.decodeResource(resources, resId)
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 1024
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 512
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
        }
    }
}
