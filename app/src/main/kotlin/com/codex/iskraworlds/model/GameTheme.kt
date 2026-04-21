package com.codex.iskraworlds.model

import android.graphics.Color
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.codex.iskraworlds.R
import com.codex.iskraworlds.gameui.BoardSkin

enum class GameTheme(
    val key: String,
    @StringRes val titleRes: Int,
    @DrawableRes val backgroundRes: Int,
    @DrawableRes val atlasRes: Int,
    val boardSkin: BoardSkin,
) {
    FANTASY(
        key = "fantasy",
        titleRes = R.string.theme_fantasy,
        backgroundRes = R.drawable.bg_fantasy,
        atlasRes = R.drawable.atlas_fantasy,
        boardSkin = BoardSkin(
            atlasResId = R.drawable.atlas_fantasy,
            backgroundColor = Color.parseColor("#A21F4B"),
            cellColor = Color.parseColor("#2C1838"),
            accentColor = Color.parseColor("#FFD57A"),
            glowColor = Color.parseColor("#FFB7D4"),
            strokeColor = Color.parseColor("#FFDA89"),
        ),
    ),
    CANDY(
        key = "candy",
        titleRes = R.string.theme_candy,
        backgroundRes = R.drawable.bg_candy,
        atlasRes = R.drawable.atlas_candy,
        boardSkin = BoardSkin(
            atlasResId = R.drawable.atlas_candy,
            backgroundColor = Color.parseColor("#FF7CAA"),
            cellColor = Color.parseColor("#7D285A"),
            accentColor = Color.parseColor("#FFF0A6"),
            glowColor = Color.parseColor("#FFD5F6"),
            strokeColor = Color.parseColor("#FFFFFF"),
        ),
    ),
    GEMS(
        key = "gems",
        titleRes = R.string.theme_gems,
        backgroundRes = R.drawable.bg_gems,
        atlasRes = R.drawable.atlas_gems,
        boardSkin = BoardSkin(
            atlasResId = R.drawable.atlas_gems,
            backgroundColor = Color.parseColor("#084F5A"),
            cellColor = Color.parseColor("#082A35"),
            accentColor = Color.parseColor("#9DF7FF"),
            glowColor = Color.parseColor("#86E9FF"),
            strokeColor = Color.parseColor("#A7F8FF"),
        ),
    ),
    ABSTRACT(
        key = "abstract",
        titleRes = R.string.theme_abstract,
        backgroundRes = R.drawable.bg_abstract,
        atlasRes = R.drawable.atlas_abstract,
        boardSkin = BoardSkin(
            atlasResId = R.drawable.atlas_abstract,
            backgroundColor = Color.parseColor("#1E244F"),
            cellColor = Color.parseColor("#12162E"),
            accentColor = Color.parseColor("#7EFFF1"),
            glowColor = Color.parseColor("#6EE1FF"),
            strokeColor = Color.parseColor("#CDEBFF"),
        ),
    );

    companion object {
        fun fromKey(key: String?): GameTheme = entries.firstOrNull { it.key == key } ?: FANTASY
    }
}
