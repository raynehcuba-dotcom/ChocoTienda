package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ChocoExtendedColors(
    val accentBright: Color,
    val onAccentBright: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val surfaceLowest: Color,
    val surfaceLow: Color,
    val surfaceMid: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
)

val LocalChocoColors = staticCompositionLocalOf {
    ChocoExtendedColors(
        accentBright = CopperAccentBright,
        onAccentBright = CopperOnAccentBright,
        success = SuccessGreen,
        onSuccess = SuccessOnGreen,
        successContainer = SuccessContainer,
        onSuccessContainer = SuccessOnContainer,
        warning = WarningAmber,
        onWarning = WarningOnAmber,
        warningContainer = WarningContainer,
        onWarningContainer = WarningOnContainer,
        surfaceLowest = SurfaceLowest,
        surfaceLow = SurfaceLow,
        surfaceMid = SurfaceMid,
        surfaceHigh = SurfaceHigh,
        surfaceHighest = SurfaceHighest,
    )
}

private val ChocoLightColorScheme = lightColorScheme(
    primary = EspressoPrimary,
    onPrimary = EspressoOnPrimary,
    primaryContainer = EspressoPrimaryContainer,
    onPrimaryContainer = EspressoOnPrimaryContainer,
    secondary = CaramelSecondary,
    onSecondary = CaramelOnSecondary,
    secondaryContainer = CaramelSecondaryContainer,
    onSecondaryContainer = CaramelOnSecondaryContainer,
    tertiary = CharcoalTertiary,
    onTertiary = CharcoalOnTertiary,
    error = ErrorCrimson,
    onError = ErrorOnCrimson,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorOnContainer,
    background = BackgroundCanvas,
    onBackground = OnBackgroundText,
    surface = BackgroundCanvas,
    onSurface = OnBackgroundText,
    surfaceVariant = SurfaceVariantWarm,
    onSurfaceVariant = OnSurfaceVariantWarm,
    outline = OutlineNeutral,
    outlineVariant = OutlineHairline,
    surfaceContainerLowest = SurfaceLowest,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceMid,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHighest,
)

val MaterialTheme.chocoColors: ChocoExtendedColors
    @Composable get() = LocalChocoColors.current

@Composable
fun ChocoTiendaTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalChocoColors provides LocalChocoColors.current,
    ) {
        MaterialTheme(
            colorScheme = ChocoLightColorScheme,
            typography = ChocoTiendaTypography,
            shapes = ChocoTiendaShapes,
            content = content,
        )
    }
}
