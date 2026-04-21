package com.codex.iskraworlds.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.codex.iskraworlds.model.GameTheme

@Composable
fun IskraWorldsTheme(
    theme: GameTheme,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = colorSchemeFor(theme),
        typography = Typography(
            displayLarge = TextStyle(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 42.sp,
                lineHeight = 46.sp,
            ),
            displaySmall = TextStyle(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
                lineHeight = 32.sp,
            ),
            titleLarge = TextStyle(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                lineHeight = 28.sp,
            ),
            bodyLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 16.sp,
                lineHeight = 23.sp,
            ),
            labelLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
            ),
        ),
        content = content,
    )
}

private fun colorSchemeFor(theme: GameTheme): ColorScheme = when (theme) {
    GameTheme.FANTASY -> darkColorScheme(
        primary = Color(0xFFFFD27A),
        onPrimary = Color(0xFF391536),
        secondary = Color(0xFFFF7BB8),
        tertiary = Color(0xFF75D8FF),
        background = Color(0xFF110816),
        surface = Color(0xCC25142B),
        surfaceVariant = Color(0xFF3A2244),
        onSurface = Color(0xFFF9F1FF),
        onSurfaceVariant = Color(0xFFE8BDE6),
    )

    GameTheme.CANDY -> darkColorScheme(
        primary = Color(0xFFFFF0AA),
        onPrimary = Color(0xFF6D1D4E),
        secondary = Color(0xFFFF92B8),
        tertiary = Color(0xFF93E4FF),
        background = Color(0xFF2B0E26),
        surface = Color(0xCC64264D),
        surfaceVariant = Color(0xFF8A3D66),
        onSurface = Color(0xFFFFF8FD),
        onSurfaceVariant = Color(0xFFFFD7EA),
    )

    GameTheme.GEMS -> darkColorScheme(
        primary = Color(0xFFA7F8FF),
        onPrimary = Color(0xFF07333D),
        secondary = Color(0xFF6EFFCF),
        tertiary = Color(0xFF8CA3FF),
        background = Color(0xFF06171C),
        surface = Color(0xCC0A2A30),
        surfaceVariant = Color(0xFF11404C),
        onSurface = Color(0xFFEFFFFF),
        onSurfaceVariant = Color(0xFFCAFBFF),
    )

    GameTheme.ABSTRACT -> darkColorScheme(
        primary = Color(0xFF95FFF5),
        onPrimary = Color(0xFF142242),
        secondary = Color(0xFF7CB6FF),
        tertiary = Color(0xFFFFA6E8),
        background = Color(0xFF0B1020),
        surface = Color(0xCC1A2140),
        surfaceVariant = Color(0xFF2B3667),
        onSurface = Color(0xFFF0F5FF),
        onSurfaceVariant = Color(0xFFD2E2FF),
    )
}
