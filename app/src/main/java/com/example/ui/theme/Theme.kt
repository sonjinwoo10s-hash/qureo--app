package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

@Composable
fun QureoEgTheme(
    accentHex: String = "#00E5FF",
    content: @Composable () -> Unit,
) {
    val parsedAccent = parseHexColor(accentHex, DefaultCyanAccent)
    val animatedAccent by animateColorAsState(
        targetValue = parsedAccent,
        animationSpec = tween(durationMillis = 450),
        label = "accent_color_anim",
    )
    val onAccent = if (animatedAccent.luminance() > 0.45f) ObsidianBg else Color.White

    val colorScheme = darkColorScheme(
        primary = animatedAccent,
        onPrimary = onAccent,
        primaryContainer = animatedAccent.copy(alpha = 0.16f),
        onPrimaryContainer = animatedAccent,
        secondary = VioletAccent,
        onSecondary = Color.White,
        secondaryContainer = VioletAccent.copy(alpha = 0.18f),
        onSecondaryContainer = Color(0xFFDDD6FE),
        tertiary = EmeraldSuccess,
        onTertiary = ObsidianBg,
        background = ObsidianBg,
        onBackground = TextPrimary,
        surface = ObsidianSurface,
        onSurface = TextPrimary,
        surfaceVariant = ObsidianSurfaceElevated,
        onSurfaceVariant = TextSecondary,
        outline = ObsidianBorder,
        outlineVariant = ObsidianBorder.copy(alpha = 0.6f),
        error = CrimsonDanger,
        onError = Color.White,
        errorContainer = CrimsonDanger.copy(alpha = 0.16f),
        onErrorContainer = Color(0xFFFDA4AF),
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = QureoTypography,
            content = content,
        )
    }
}
