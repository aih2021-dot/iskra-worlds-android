package com.codex.iskraworlds.engine

data class Position(val row: Int, val column: Int) {
    fun isAdjacentTo(other: Position): Boolean {
        val rowDistance = kotlin.math.abs(row - other.row)
        val columnDistance = kotlin.math.abs(column - other.column)
        return rowDistance + columnDistance == 1
    }
}

enum class Axis {
    HORIZONTAL,
    VERTICAL,
}
