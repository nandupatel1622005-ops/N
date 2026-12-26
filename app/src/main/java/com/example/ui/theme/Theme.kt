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
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = AmberSecondary,
    onSecondary = AmberOnSecondary,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = SafeGreenTertiary,
    onTertiary = TealOnPrimary,
    tertiaryContainer = SafeGreenContainer,
    onTertiaryContainer = OnSafeGreenContainer,
    error = AlertCoral,
    onError = TealOnPrimary,
    errorContainer = AlertCoralContainer,
    onErrorContainer = OnAlertCoralContainer,
    background = AlabasterBg,
    onBackground = TextCharcoal,
    surface = SurfaceWhite,
    onSurface = TextCharcoal,
    surfaceVariant = SurfaceVariantSoft,
    onSurfaceVariant = TextMutedSage,
    outline = OutlineStrong,
    outlineVariant = OutlineSubtle,
)

private val DarkColors = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = DarkTealOnPrimary,
    primaryContainer = DarkMintContainer,
    onPrimaryContainer = DarkOnMintContainer,
    secondary = DarkAmberSecondary,
    onSecondary = DarkAmberOnSecondary,
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = DarkOnAmberContainer,
    tertiary = DarkSafeGreen,
    onTertiary = DarkTealOnPrimary,
    tertiaryContainer = DarkSafeGreenContainer,
    onTertiaryContainer = DarkOnSafeGreenContainer,
    error = DarkAlertCoral,
    onError = DarkTealOnPrimary,
    errorContainer = DarkAlertCoralContainer,
    onErrorContainer = DarkOnAlertCoralContainer,
    background = DarkForestBg,
    onBackground = DarkTextLight,
    surface = DarkSurfaceCard,
    onSurface = DarkTextLight,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkTextMuted,
    outlineVariant = DarkOutlineSubtle,
)

val SafeNestShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SafeNestTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = SafeNestTypography,
        shapes = SafeNestShapes,
        content = content,
    )
}
