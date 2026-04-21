package com.codex.iskraworlds.gameui

import androidx.annotation.DrawableRes

data class BoardSkin(
    @DrawableRes val atlasResId: Int,
    val backgroundColor: Int,
    val cellColor: Int,
    val accentColor: Int,
    val glowColor: Int,
    val strokeColor: Int,
)
