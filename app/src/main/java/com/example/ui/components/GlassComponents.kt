package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LogoFontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.GlassFillBottom
import com.example.ui.theme.GlassFillTop
import com.example.ui.theme.LightBackground
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonElectricBlue
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonViolet

object GlassTokens {
    val neonCtaBrush = Brush.horizontalGradient(
        colors = listOf(NeonCyan, NeonElectricBlue, NeonViolet)
    )
    val cyanVioletBorder = Brush.linearGradient(
        colors = listOf(
            NeonCyan.copy(alpha = 0.75f),
            NeonElectricBlue.copy(alpha = 0.30f),
            NeonViolet.copy(alpha = 0.70f)
        )
    )
    val cyanBorder = Brush.linearGradient(
        colors = listOf(
            NeonCyan.copy(alpha = 0.80f),
            NeonElectricBlue.copy(alpha = 0.35f),
            Color.White.copy(alpha = 0.16f)
        )
    )
    val violetBorder = Brush.linearGradient(
        colors = listOf(
            NeonPurple.copy(alpha = 0.80f),
            NeonElectricBlue.copy(alpha = 0.35f),
            NeonCyan.copy(alpha = 0.25f)
        )
    )
    val subtleGlassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.22f),
            NeonCyan.copy(alpha = 0.18f),
            NeonViolet.copy(alpha = 0.22f)
        )
    )
    val glassFillBrush = Brush.verticalGradient(
        colors = listOf(GlassFillTop, GlassFillBottom)
    )
    val lightGlassBorder = Brush.linearGradient(
        colors = listOf(
            Color(0xFF38BDF8).copy(alpha = 0.45f),
            Color(0xFF818CF8).copy(alpha = 0.35f)
        )
    )
}

/**
 * Ambient liquid aurora glow backdrop — deep midnight indigo with flowing
 * neon cyan, electric blue, and violet ribbons. Drawn purely on GPU Canvas.
 */
@Composable
fun AuroraGlassBackground(
    isDark: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) DarkBackground else LightBackground)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (isDark) {
                // Top-left cyan liquid nebula
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonCyan.copy(alpha = 0.26f), Color.Transparent),
                        center = Offset(w * 0.12f, h * 0.10f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.12f, h * 0.10f)
                )
                // Upper-right vivid violet nebula
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonViolet.copy(alpha = 0.32f), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.16f),
                        radius = w * 0.80f
                    ),
                    radius = w * 0.80f,
                    center = Offset(w * 0.92f, h * 0.16f)
                )
                // Mid-left electric blue glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonElectricBlue.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w * 0.08f, h * 0.56f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.08f, h * 0.56f)
                )
                // Bottom-right magenta/cyan glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonMagenta.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.82f),
                        radius = w * 0.70f
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.88f, h * 0.82f)
                )
                // Flowing liquid light ribbon wave
                val ribbon = Path().apply {
                    moveTo(-w * 0.1f, h * 0.28f)
                    cubicTo(w * 0.25f, h * 0.12f, w * 0.62f, h * 0.42f, w * 1.1f, h * 0.20f)
                }
                drawPath(
                    path = ribbon,
                    brush = Brush.horizontalGradient(
                        listOf(
                            NeonCyan.copy(alpha = 0.24f),
                            NeonElectricBlue.copy(alpha = 0.16f),
                            NeonViolet.copy(alpha = 0.26f)
                        )
                    ),
                    style = Stroke(width = w * 0.14f)
                )
            } else {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(w * 0.10f, h * 0.08f),
                        radius = w * 0.70f
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.10f, h * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFA78BFA).copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.18f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.92f, h * 0.18f)
                )
            }
        }
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            content()
        }
    }
}

/**
 * Frosted liquid-glass card with gradient neon border and subtle specular sheen.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    borderBrush: Brush = GlassTokens.cyanVioletBorder,
    borderWidth: Dp = 1.15.dp,
    fillBrushOverride: Brush? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val fillBrush = fillBrushOverride ?: if (isDark) {
        GlassTokens.glassFillBrush
    } else {
        Brush.verticalGradient(listOf(Color(0xE8FFFFFF), Color(0xD6F4F8FF)))
    }
    val effectiveBorder = if (isDark) borderBrush else GlassTokens.lightGlassBorder

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier = modifier
                .clip(shape)
                .background(brush = fillBrush, shape = shape)
                .border(width = borderWidth, brush = effectiveBorder, shape = shape)
                .then(
                    if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
                ),
            content = content
        )
    }
}

/**
 * Circular frosted icon button matching the neon glass reference top bar.
 */
@Composable
fun GlassIconCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        modifier = modifier
            .size(42.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, GlassTokens.subtleGlassBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Glowing gradient icon squircle badge for Bento dashboard tiles.
 */
@Composable
fun NeonGradientIconBadge(
    icon: ImageVector,
    startColor: Color = NeonCyan,
    endColor: Color = NeonElectricBlue,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(14.dp), ambientColor = startColor, spotColor = endColor)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(listOf(startColor.copy(alpha = 0.30f), endColor.copy(alpha = 0.22f)))
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(startColor.copy(alpha = 0.85f), endColor.copy(alpha = 0.45f))),
                shape = RoundedCornerShape(14.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = startColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Signature Cyan → Electric Blue → Violet neon gradient pill button (like "Print Now >").
 */
@Composable
fun NeonGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 54.dp
) {
    val bgBrush = if (enabled) {
        GlassTokens.neonCtaBrush
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
    }
    Box(
        modifier = modifier
            .height(height)
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = 14.dp,
                        shape = RoundedCornerShape(999.dp),
                        ambientColor = NeonCyan,
                        spotColor = NeonViolet
                    )
                } else Modifier
            )
            .clip(RoundedCornerShape(999.dp))
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (enabled) 0.35f else 0.10f),
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (enabled) 1f else 0.55f),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = if (enabled) 1f else 0.55f)
            )
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (enabled) 1f else 0.55f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Small emerald/cyan/violet status pill matching "Connected • Ready" aesthetic.
 */
@Composable
fun GlassStatusPill(
    text: String,
    dotColor: Color = NeonEmerald
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = dotColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = dotColor
            )
        }
    }
}

/**
 * SMART PRINT neon wordmark (white "SMART" + cyan→violet gradient "PRINT").
 */
@Composable
fun NeonSmartPrintWordmark() {
    val text = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = LogoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic
            )
        ) {
            append("SMART ")
        }
        withStyle(
            SpanStyle(
                brush = GlassTokens.neonCtaBrush,
                fontFamily = LogoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic
            )
        ) {
            append("PRINT")
        }
    }
    Text(
        text = text,
        fontSize = 18.sp,
        letterSpacing = 1.0.sp
    )
}
