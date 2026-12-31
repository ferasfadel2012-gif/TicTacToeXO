package com.example.tictactoexo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GameColors {
    val Background = Color(0xFFF8F5F0)       // Warm cotton paper
    val Surface = Color(0xFFFFFFFF)          // Crisp white cards & board
    val SurfaceMuted = Color(0xFFEDE8E0)     // Subtle chip/track surface
    val Ink = Color(0xFF23262F)              // Deep charcoal ink
    val InkMuted = Color(0xFF6E727C)         // Secondary label gray
    val GridLine = Color(0xFFD5CEC2)         // Tactile warm grid divider
    val XAccent = Color(0xFFD94E41)          // Classic terracotta red
    val XTint = Color(0xFFFBEDEB)
    val OAccent = Color(0xFF2B6CB0)          // Classic cobalt blue
    val OTint = Color(0xFFEAF2FA)
    val WinGold = Color(0xFFD99426)          // Warm amber strike-through
    val WinCellTint = Color(0xFFFDF4E3)      // Gentle winning cell highlight
    val DrawSlate = Color(0xFF5D6673)
}

private val TicTacToeColorScheme = lightColorScheme(
    primary = GameColors.Ink,
    onPrimary = Color.White,
    secondary = GameColors.XAccent,
    onSecondary = Color.White,
    tertiary = GameColors.OAccent,
    onTertiary = Color.White,
    background = GameColors.Background,
    onBackground = GameColors.Ink,
    surface = GameColors.Surface,
    onSurface = GameColors.Ink,
    surfaceVariant = GameColors.SurfaceMuted,
    onSurfaceVariant = GameColors.InkMuted,
    outline = GameColors.GridLine
)

@Composable
fun TicTacToeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TicTacToeColorScheme,
        content = content
    )
}
