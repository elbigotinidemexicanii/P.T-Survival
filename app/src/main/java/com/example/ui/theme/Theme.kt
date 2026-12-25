package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PT2DDarkColorScheme = darkColorScheme(
    primary = TungstenAmber,
    onPrimary = VoidBlack,
    primaryContainer = DamaskOlive,
    onPrimaryContainer = ParchmentBone,
    secondary = BathFluorescent,
    onSecondary = VoidBlack,
    secondaryContainer = PlasterSurface,
    onSecondaryContainer = BathGlow,
    tertiary = CrimsonPulse,
    onTertiary = ParchmentBone,
    background = VoidBlack,
    onBackground = ParchmentBone,
    surface = PlasterDark,
    onSurface = ParchmentBone,
    surfaceVariant = PlasterSurface,
    onSurfaceVariant = ParchmentSoft,
    outline = MutedAsh,
    error = CrimsonPulse,
    onError = ParchmentBone
)

private val PT2DShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp)
)

@Composable
fun PT2DTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PT2DDarkColorScheme,
        typography = PT2DTypography,
        shapes = PT2DShapes,
        content = content
    )
}
