package com.ghostworker.ghostdeckpro.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val GdBlack = Color(0xFF0B0A0A)
val GdSurface = Color(0xFF161112)
val GdCard = Color(0xFF1E1517)
val GdCrimson = Color(0xFF8E161E)
val GdCrimsonBright = Color(0xFFB91C28)
val GdGold = Color(0xFFC9A24B)
val GdGoldSoft = Color(0x33C9A24B)
val GdText = Color(0xFFF3EFEA)
val GdMuted = Color(0xFFA79F9A)

private val GhostDeckColorScheme = darkColorScheme(
    primary = GdCrimsonBright,
    secondary = GdGold,
    background = GdBlack,
    surface = GdSurface,
    surfaceVariant = GdCard,
    onPrimary = GdText,
    onSecondary = GdBlack,
    onBackground = GdText,
    onSurface = GdText,
    onSurfaceVariant = GdMuted
)

@Composable
fun GhostDeckProTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GhostDeckColorScheme,
        content = content
    )
}
