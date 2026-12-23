package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val DaybookLightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = OnForestPrimary,
    primaryContainer = SagePrimaryContainer,
    onPrimaryContainer = OnSagePrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = OnTerracottaSecondary,
    secondaryContainer = ClaySecondaryContainer,
    onSecondaryContainer = OnClaySecondaryContainer,
    tertiary = BrassTertiary,
    onTertiary = OnBrassTertiary,
    tertiaryContainer = OchreTertiaryContainer,
    onTertiaryContainer = OnOchreTertiaryContainer,
    background = ParchmentBackground,
    onBackground = EspressoOnBackground,
    surface = ParchmentBackground,
    onSurface = EspressoOnBackground,
    surfaceVariant = OatSurface,
    onSurfaceVariant = WalnutOnSurfaceVariant,
    surfaceContainerLowest = CottonSurfaceLowest,
    surfaceContainerLow = LinenSurfaceLow,
    surfaceContainer = OatSurface,
    surfaceContainerHigh = WheatSurfaceHigh,
    surfaceContainerHighest = StoneSurfaceHighest,
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutlineVariant,
    error = CrimsonError,
    onError = OnCrimsonError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = OnCrimsonErrorContainer,
)

private val DaybookDarkColorScheme = darkColorScheme(
    primary = MoonlightSagePrimary,
    onPrimary = OnMoonlightSagePrimary,
    primaryContainer = DeepPinePrimaryContainer,
    onPrimaryContainer = OnDeepPinePrimaryContainer,
    secondary = CandleTerracottaSecondary,
    onSecondary = OnCandleTerracottaSecondary,
    secondaryContainer = AmberClaySecondaryContainer,
    onSecondaryContainer = OnAmberClaySecondaryContainer,
    tertiary = AntiqueGoldTertiary,
    onTertiary = OnAntiqueGoldTertiary,
    tertiaryContainer = BronzeTertiaryContainer,
    onTertiaryContainer = OnBronzeTertiaryContainer,
    background = WalnutBackground,
    onBackground = IvoryOnBackground,
    surface = WalnutBackground,
    onSurface = IvoryOnBackground,
    surfaceVariant = NightSurface,
    onSurfaceVariant = TaupeOnSurfaceVariant,
    surfaceContainerLowest = NightSurfaceLowest,
    surfaceContainerLow = NightSurfaceLow,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = NightSurfaceHighest,
    outline = NightOutline,
    outlineVariant = NightOutlineVariant,
    error = DarkError,
    onError = OnDarkError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = OnDarkErrorContainer,
)

val DaybookShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DaybookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DaybookDarkColorScheme else DaybookLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DaybookTypography,
        shapes = DaybookShapes,
        content = content
    )
}
