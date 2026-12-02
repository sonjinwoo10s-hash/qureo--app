package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCardBottom
import com.example.ui.theme.ObsidianCardTop
import com.example.ui.theme.TextPrimary

/**
 * Atmospheric 3D Dark Obsidian background with subtle cyber grid and accent radial glows.
 */
@Composable
fun Cyber3DBackground(
    accentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Top-right radial ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.16f),
                        accentColor.copy(alpha = 0.04f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.08f),
                    radius = size.maxDimension * 0.55f,
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.85f, size.height * 0.08f),
            )

            // Bottom-left deep counter glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF4F46E5).copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.88f),
                    radius = size.maxDimension * 0.50f,
                ),
                radius = size.maxDimension * 0.50f,
                center = Offset(size.width * 0.12f, size.height * 0.88f),
            )

            // Subtle cyber perspective grid
            val step = 36.dp.toPx()
            val gridColor = Color.White.copy(alpha = 0.025f)
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
        content()
    }
}

/**
 * Signature Elevated 3D Glassmorphic Card with bottom bevel shadow & glowing gradient border.
 */
@Composable
fun Elevated3DCard(
    modifier: Modifier = Modifier,
    glowColor: Color = MaterialTheme.colorScheme.primary,
    cornerRadius: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = glowColor.copy(alpha = 0.30f),
                spotColor = Color.Black.copy(alpha = 0.85f),
            )
            // 3D Bottom Bevel / Extrusion edge
            .background(
                color = Color(0xFF03060C),
                shape = shape,
            )
            .padding(bottom = 3.dp)
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        ObsidianCardTop.copy(alpha = 0.94f),
                        ObsidianCardBottom.copy(alpha = 0.97f),
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.42f),
                        Color.White.copy(alpha = 0.08f),
                        glowColor.copy(alpha = 0.14f),
                    )
                ),
                shape = shape,
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Tactile 3D Beveled Action Button with deep extrusion lip, glow shadow, and ripple feedback.
 */
@Composable
fun Tactile3DButton(
    text: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean = true,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val effectiveBg = if (enabled) containerColor else containerColor.copy(alpha = 0.28f)
    val effectiveFg = if (enabled) contentColor else contentColor.copy(alpha = 0.5f)
    val bevelColor = if (enabled) {
        Color(
            red = (containerColor.red * 0.52f).coerceIn(0f, 1f),
            green = (containerColor.green * 0.52f).coerceIn(0f, 1f),
            blue = (containerColor.blue * 0.52f).coerceIn(0f, 1f),
            alpha = 1f,
        )
    } else {
        Color(0xFF0A0F1A)
    }

    Box(
        modifier = modifier
            .height(56.dp)
            .shadow(
                elevation = if (enabled) 12.dp else 2.dp,
                shape = shape,
                ambientColor = effectiveBg.copy(alpha = 0.55f),
                spotColor = effectiveBg.copy(alpha = 0.55f),
            )
            .clip(shape)
            .background(bevelColor)
            .padding(bottom = if (enabled) 4.dp else 2.dp)
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        effectiveBg.copy(alpha = 1f),
                        effectiveBg.copy(alpha = 0.82f),
                    )
                )
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (enabled) 0.28f else 0.08f),
                shape = shape,
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.3f)),
                onClick = onClick,
            )
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = effectiveFg,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = effectiveFg,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Live Announcement Banner driven by Supabase app_config.banner_text.
 */
@Composable
fun GlobalAnnouncementBanner(
    bannerText: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    if (bannerText.isBlank()) return

    val pulse by rememberInfiniteTransition(label = "banner_pulse").animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "banner_dot_alpha",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = pulse))
            )
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = bannerText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 19.sp,
                ),
                modifier = Modifier.weight(1f),
            )
        }
    }
}
