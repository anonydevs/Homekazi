package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = TerracottaSecondaryContainer,
    onSecondaryContainer = TerracottaOnSecondaryContainer,
    tertiary = CobaltTertiary,
    onTertiary = CobaltOnTertiary,
    tertiaryContainer = CobaltTertiaryContainer,
    onTertiaryContainer = CobaltOnTertiaryContainer,
    background = WarmBackground,
    onBackground = CharcoalOnBackground,
    surface = WarmSurface,
    onSurface = CharcoalOnBackground,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = MutedOnSurfaceVariant,
    surfaceContainer = WarmSurfaceContainer,
    outline = WarmOutline,
    error = ErrorCrimson,
    onError = TealOnPrimary
)

private val DarkColors = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = DarkTealOnPrimary,
    primaryContainer = DarkTealPrimaryContainer,
    onPrimaryContainer = DarkTealOnPrimaryContainer,
    secondary = DarkTerracottaSecondary,
    onSecondary = DarkTerracottaOnSecondary,
    secondaryContainer = DarkTerracottaSecondaryContainer,
    onSecondaryContainer = DarkTerracottaOnSecondaryContainer,
    tertiary = DarkCobaltTertiary,
    onTertiary = DarkCobaltOnTertiary,
    tertiaryContainer = DarkCobaltTertiaryContainer,
    onTertiaryContainer = DarkCobaltOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurfaceVariant,
    outline = DarkOutline
)

val HomeKaziShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HomeKaziTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isWorkerMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val baseScheme = if (darkTheme) DarkColors else LightColors
    // Visually distinguish Worker mode with warm Terracotta primary accent while keeping Employer Teal
    val roleScheme = if (isWorkerMode) {
        baseScheme.copy(
            primary = baseScheme.secondary,
            onPrimary = baseScheme.onSecondary,
            primaryContainer = baseScheme.secondaryContainer,
            onPrimaryContainer = baseScheme.onSecondaryContainer,
            secondary = baseScheme.primary,
            onSecondary = baseScheme.onPrimary,
            secondaryContainer = baseScheme.primaryContainer,
            onSecondaryContainer = baseScheme.onPrimaryContainer
        )
    } else {
        baseScheme
    }

    MaterialTheme(
        colorScheme = roleScheme,
        typography = HomeKaziTypography,
        shapes = HomeKaziShapes,
        content = content
    )
}
