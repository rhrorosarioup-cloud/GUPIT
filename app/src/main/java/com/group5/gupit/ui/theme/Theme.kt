package com.group5.gupit.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val GupitDarkColorScheme = darkColorScheme(
    primary = GupitWhite,
    onPrimary = GupitBlack,
    primaryContainer = GupitSurfaceVariant,
    onPrimaryContainer = GupitWhite,
    secondary = GupitSoftWhite,
    onSecondary = GupitBlack,
    secondaryContainer = GupitSurfaceVariant,
    onSecondaryContainer = GupitSoftWhite,
    tertiary = GupitMutedText,
    onTertiary = GupitBlack,
    background = GupitBlack,
    onBackground = GupitWhite,
    surface = GupitSurface,
    onSurface = GupitWhite,
    surfaceVariant = GupitSurfaceVariant,
    onSurfaceVariant = GupitMutedText,
    surfaceContainerLowest = GupitBlack,
    surfaceContainerLow = GupitSurface,
    surfaceContainer = GupitSurface,
    surfaceContainerHigh = GupitSurfaceVariant,
    surfaceContainerHighest = GupitSurfaceElevated,
    outline = GupitBorder,
    outlineVariant = GupitBorder
)

@Composable
fun GUPITTheme(
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        GupitDarkColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
