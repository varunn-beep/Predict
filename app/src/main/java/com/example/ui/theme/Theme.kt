package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class BigSmallSemanticColors(
    val big: Color,
    val onBig: Color,
    val bigContainer: Color,
    val onBigContainer: Color,
    val small: Color,
    val onSmall: Color,
    val smallContainer: Color,
    val onSmallContainer: Color,
    val aiAccent: Color,
    val aiContainer: Color,
    val onAiContainer: Color
)

private val DarkSemanticColors = BigSmallSemanticColors(
    big = BigEmerald,
    onBig = OnBigEmerald,
    bigContainer = BigEmeraldContainer,
    onBigContainer = OnBigEmeraldContainer,
    small = SmallAmber,
    onSmall = OnSmallAmber,
    smallContainer = SmallAmberContainer,
    onSmallContainer = OnSmallAmberContainer,
    aiAccent = AiCyan,
    aiContainer = AiCyanContainer,
    onAiContainer = OnAiCyanContainer
)

private val LightSemanticColors = BigSmallSemanticColors(
    big = BigEmeraldLight,
    onBig = Color.White,
    bigContainer = BigEmeraldContainerLight,
    onBigContainer = OnBigEmeraldContainerLight,
    small = SmallAmberLight,
    onSmall = Color.White,
    smallContainer = SmallAmberContainerLight,
    onSmallContainer = OnSmallAmberContainerLight,
    aiAccent = AiSkyLight,
    aiContainer = AiSkyContainerLight,
    onAiContainer = OnAiSkyContainerLight
)

val LocalBigSmallColors = staticCompositionLocalOf { DarkSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = AiCyan,
    onPrimary = OnAiCyan,
    primaryContainer = AiCyanContainer,
    onPrimaryContainer = OnAiCyanContainer,
    secondary = BigEmerald,
    onSecondary = OnBigEmerald,
    secondaryContainer = BigEmeraldContainer,
    onSecondaryContainer = OnBigEmeraldContainer,
    tertiary = SmallAmber,
    onTertiary = OnSmallAmber,
    tertiaryContainer = SmallAmberContainer,
    onTertiaryContainer = OnSmallAmberContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = SlateOutline,
    error = ErrorRedDark
)

private val LightColorScheme = lightColorScheme(
    primary = AiSkyLight,
    onPrimary = Color.White,
    primaryContainer = AiSkyContainerLight,
    onPrimaryContainer = OnAiSkyContainerLight,
    secondary = BigEmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = BigEmeraldContainerLight,
    onSecondaryContainer = OnBigEmeraldContainerLight,
    tertiary = SmallAmberLight,
    onTertiary = Color.White,
    tertiaryContainer = SmallAmberContainerLight,
    onTertiaryContainer = OnSmallAmberContainerLight,
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = DaylightOutline,
    error = ErrorRedLight
)

@Composable
fun BigSmallTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalBigSmallColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
