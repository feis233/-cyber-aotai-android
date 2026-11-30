package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AlpineDarkColorScheme = darkColorScheme(
    primary = RescueOrange,
    onPrimary = SnowWhite,
    primaryContainer = RescueOrangeDark,
    onPrimaryContainer = SnowWhite,
    secondary = GlacierCyan,
    onSecondary = AlpineObsidian,
    secondaryContainer = AlpineElevated,
    onSecondaryContainer = GlacierIce,
    tertiary = MossEmerald,
    onTertiary = AlpineObsidian,
    background = AlpineObsidian,
    onBackground = SnowWhite,
    surface = AlpineSlate,
    onSurface = SnowWhite,
    surfaceVariant = AlpineElevated,
    onSurfaceVariant = MistGray,
    outline = AlpineBorder,
    error = HypothermiaCrimson,
    onError = SnowWhite,
)

@Composable
fun CyberAoTaiTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AlpineDarkColorScheme,
        typography = Typography,
        content = content,
    )
}
