package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val UltimateFootballColorScheme = darkColorScheme(
    primary = FloodlightEmerald,
    onPrimary = PitchObsidian,
    primaryContainer = EmeraldDim,
    onPrimaryContainer = TextPrimary,
    secondary = ChampionshipGold,
    onSecondary = PitchObsidian,
    secondaryContainer = CardSurfaceHigh,
    onSecondaryContainer = ChampionshipGold,
    tertiary = ElectricCyan,
    onTertiary = PitchObsidian,
    background = PitchObsidian,
    onBackground = TextPrimary,
    surface = StadiumSlate,
    onSurface = TextPrimary,
    surfaceVariant = CardSurface,
    onSurfaceVariant = TextSecondary,
    outline = DividerSubtle,
    error = BroadcastCrimson,
    onError = TextPrimary
)

private val UltimateShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun UltimateFootballTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = UltimateFootballColorScheme,
        typography = Typography,
        shapes = UltimateShapes,
        content = content
    )
}
