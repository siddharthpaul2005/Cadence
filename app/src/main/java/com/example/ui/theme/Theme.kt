package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ElectricTeal,
    onPrimary = OnElectricTeal,
    primaryContainer = DeepTealContainer,
    onPrimaryContainer = OnDeepTealContainer,
    secondary = WarmAmber,
    onSecondary = OnWarmAmber,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = SoftIndigo,
    onTertiary = OnSoftIndigo,
    tertiaryContainer = IndigoContainer,
    onTertiaryContainer = OnIndigoContainer,
    error = CoralRose,
    onError = OnCoralRose,
    errorContainer = RoseContainer,
    onErrorContainer = OnRoseContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark
)

private val LightColorScheme = lightColorScheme(
    primary = DeepEmerald,
    onPrimary = Color.White,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = RichAmber,
    onSecondary = Color.White,
    secondaryContainer = LightAmberContainer,
    onSecondaryContainer = OnLightAmberContainer,
    tertiary = IndigoInk,
    onTertiary = Color.White,
    tertiaryContainer = LightIndigoContainer,
    onTertiaryContainer = OnLightIndigoContainer,
    error = LightRose,
    onError = Color.White,
    errorContainer = LightRoseContainer,
    onErrorContainer = OnLightRoseContainer,
    background = PaperBg,
    onBackground = TextPrimaryLight,
    surface = PaperSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = PaperSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = PaperBg,
    surfaceContainerLow = PaperSurface,
    surfaceContainer = PaperSurfaceHigh,
    surfaceContainerHigh = PaperSurfaceHighest,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight
)

val CadenceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CadenceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CadenceTypography,
        shapes = CadenceShapes,
        content = content
    )
}
