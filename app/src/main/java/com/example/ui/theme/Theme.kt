package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalTometoPalette = staticCompositionLocalOf { TometoPalettes.TometoNoir }

private val TometoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun TometoMusicTheme(
    palette: TometoPalette = TometoPalettes.TometoNoir,
    content: @Composable () -> Unit
) {
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent5,
            onPrimary = palette.onAccent,
            primaryContainer = palette.primary20,
            onPrimaryContainer = palette.onPrimary,
            secondary = palette.secondary10,
            onSecondary = palette.onSecondary,
            secondaryContainer = palette.secondary10,
            onSecondaryContainer = palette.text15,
            tertiary = palette.primary20,
            onTertiary = palette.onPrimary,
            background = palette.background50,
            onBackground = palette.text15,
            surface = palette.background50,
            onSurface = palette.text15,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textMuted,
            surfaceContainerLowest = palette.background50,
            surfaceContainerLow = palette.surfaceElevated,
            surfaceContainer = palette.surfaceElevated,
            surfaceContainerHigh = palette.secondary10,
            outline = palette.outlineSubtle,
            outlineVariant = palette.outlineSubtle
        )
    } else {
        lightColorScheme(
            primary = palette.accent5,
            onPrimary = palette.onAccent,
            primaryContainer = palette.primary20,
            onPrimaryContainer = palette.onPrimary,
            secondary = palette.secondary10,
            onSecondary = palette.onSecondary,
            secondaryContainer = palette.secondary10,
            onSecondaryContainer = palette.text15,
            tertiary = palette.primary20,
            onTertiary = palette.onPrimary,
            background = palette.background50,
            onBackground = palette.text15,
            surface = palette.background50,
            onSurface = palette.text15,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textMuted,
            surfaceContainerLowest = palette.background50,
            surfaceContainerLow = palette.surfaceElevated,
            surfaceContainer = palette.surfaceElevated,
            surfaceContainerHigh = palette.secondary10,
            outline = palette.outlineSubtle,
            outlineVariant = palette.outlineSubtle
        )
    }

    CompositionLocalProvider(LocalTometoPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TometoTypography,
            shapes = TometoShapes,
            content = content
        )
    }
}
