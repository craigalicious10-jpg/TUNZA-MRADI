// © 2026 Craig. All rights reserved.
package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BlackColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    primaryContainer = CharcoalElevated,
    onPrimaryContainer = PureWhite,
    secondary = SoftWhite,
    onSecondary = PureBlack,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = SoftWhite,
    tertiary = MutedGray,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = PureWhite,
    surface = PureBlack,
    onSurface = PureWhite,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = MutedGray,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = CharcoalElevated,
    surfaceContainerHighest = CharcoalElevated,
    outline = SubtleGray,
    outlineVariant = CharcoalBorder,
    error = DestructiveRed,
    onError = PureBlack,
    errorContainer = DestructiveContainer,
    onErrorContainer = DestructiveRed
)

val TunzaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TunzaMradiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BlackColorScheme,
        typography = Typography,
        shapes = TunzaShapes,
        content = content
    )
}
