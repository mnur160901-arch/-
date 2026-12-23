package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorDividerLight = androidx.compose.ui.graphics.Color(0xFFEAE6DA)

private val LightColors = lightColorScheme(
    primary = Emerald900,
    onPrimary = PureWhite,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald950,
    secondary = Gold600,
    onSecondary = PureWhite,
    secondaryContainer = Gold50,
    onSecondaryContainer = Gold700,
    tertiary = Emerald600,
    onTertiary = PureWhite,
    tertiaryContainer = Emerald50,
    onTertiaryContainer = Emerald900,
    background = IvoryBg,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = SoftCream,
    onSurfaceVariant = InkMuted,
    outline = OutlineStone,
    outlineVariant = ColorDividerLight,
    error = StatusDanger,
    onError = PureWhite,
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDanger
)

private val DarkColors = darkColorScheme(
    primary = Emerald600,
    onPrimary = PureWhite,
    primaryContainer = Emerald900,
    onPrimaryContainer = Emerald100,
    secondary = Gold500,
    onSecondary = Emerald950,
    secondaryContainer = Gold700,
    onSecondaryContainer = Gold50,
    tertiary = Emerald100,
    onTertiary = Emerald950,
    background = DarkBg,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = androidx.compose.ui.graphics.Color(0xFFF2B8B5),
    onError = androidx.compose.ui.graphics.Color(0xFF601410)
)

val RimutShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyRimutTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = RimutTypography,
        shapes = RimutShapes,
        content = content
    )
}
