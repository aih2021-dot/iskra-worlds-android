package com.codex.iskraworlds.data

import com.codex.iskraworlds.model.AppLanguage
import com.codex.iskraworlds.model.GameTheme

data class AppSettings(
    val theme: GameTheme = GameTheme.FANTASY,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val soundEnabled: Boolean = true,
)
