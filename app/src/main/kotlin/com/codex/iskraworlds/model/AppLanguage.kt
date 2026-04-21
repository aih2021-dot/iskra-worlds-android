package com.codex.iskraworlds.model

import androidx.annotation.StringRes
import com.codex.iskraworlds.R

enum class AppLanguage(
    val key: String,
    @StringRes val labelRes: Int,
    val languageTag: String?,
) {
    SYSTEM("system", R.string.language_system, null),
    ENGLISH("en", R.string.language_english, "en"),
    RUSSIAN("ru", R.string.language_russian, "ru"),
    TURKISH("tr", R.string.language_turkish, "tr"),
    ;

    companion object {
        fun fromKey(key: String?): AppLanguage = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}
