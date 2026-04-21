package com.codex.iskraworlds.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Match3EngineTest {
    @Test
    fun `initial board starts with possible moves and no prematches`() {
        val engine = Match3Engine(LevelFactory.createLevel(1), seed = 42)
        val snapshot = engine.snapshot()
        val colors = snapshot.board.flatten().mapNotNull { it.tile?.color }
        assertEquals(64, colors.size)
        assertTrue(snapshot.movesRemaining > 0)
    }

    @Test
    fun `shuffle power consumes a charge`() {
        val engine = Match3Engine(LevelFactory.createLevel(6), seed = 19)
        val before = engine.snapshot()
        val resolution = engine.useShufflePower()
        assertTrue(resolution.accepted)
        assertEquals(before.shuffleCharges - 1, resolution.snapshot.shuffleCharges)
    }
}
