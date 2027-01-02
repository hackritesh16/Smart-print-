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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LightBackground
import com.example.ui.theme.LogoFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonElectricBlue
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.StudioNavy

object GlassTokens {
    // Glossy Liquid Glass button sweep (Royal Blue → Ice Blue → Soft Violet)
    val neonCtaBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xFF38BDF8), Color(0xFF3B82F6), Color(0xFF8B5CF6))
    )

    // True diagonal specular glass bezel rim (bright white top-left & bottom-right, soft middle)
    val specularRim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.78f),
            Color.White.copy(alpha = 0.16f),
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.56f)
        )
    )
    val cyanVioletBorder = specularRim
    val cyanBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.82f),
            Color(0xFF93C5FD).copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.10f),
            Color.White.copy(alpha = 0.58f)
        )
    )
    val violetBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.80f),
            Color(0xFFC4B5FD).copy(alpha = 0.26f),
            Color.White.copy(alpha = 0.10f),
            Color.White.copy(alpha = 0.54f)
        )
    )
    val subtleGlassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.52f),
            Color.White.copy(alpha = 0.12f),
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.36f)
        )
    )
    val lightGlassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.95f),
            Color(0xFF93C5FD).copy(alpha = 0.40f),
            Color.White.copy(alpha = 0.80f)
        )
    )

    // Ultra-translucent liquid crystal tint so silk waves shine cleanly through every card!
    val darkLiquidFill = Brush.linearGradient(
        colors = listOf(
            Color(0x3DFFFFFF),
            Color(0x1E0D173E),
            Color(0x1609102C),
            Color(0x28A78BFA)
        )
    )
    val lightLiquidFill = Brush.linearGradient(
        colors = listOf(
            Color(0xB8FFFFFF),
            Color(0x88EBF2FF),
            Color(0x9CFFFFFF)
        )
    )
    val glassFillBrush = darkLiquidFill
}

@Composable
fun isDarkGlassScheme(): Boolean =
    MaterialTheme.colorScheme.background == DarkBackground

@Composable
fun adaptiveGlassAccent(): Color =
    if (isDarkGlassScheme()) NeonCyan else StudioNavy

/**
 * Sculpted royal-cobalt, indigo, and soft lavender silk wave backdrop
 * inspired by the user's Liquid Glass reference images.
 * Pure GPU Canvas rendering — silky 60fps on every Android device.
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
            .background(
                if (isDark) {
                    Brush.verticalGradient(
                        listOf(Color(0xFF070C28), Color(0xFF0B143D), Color(0xFF080D2B))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color(0xFFE5EEFF), Color(0xFFF3EFFE), Color(0xFFE2EEFF))
                    )
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (isDark) {
                // Deep royal blue luminous core (bottom-left)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2563EB).copy(alpha = 0.88f), Color(0xFF1D4ED8).copy(alpha = 0.36f), Color.Transparent),
                        center = Offset(w * 0.16f, h * 0.72f),
                        radius = w * 0.95f
                    ),
                    radius = w * 0.95f,
                    center = Offset(w * 0.16f, h * 0.72f)
                )
                // Vivid indigo-violet silk plume (top-right)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF7C3AED).copy(alpha = 0.78f), Color(0xFF4F46E5).copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.28f),
                        radius = w * 0.90f
                    ),
                    radius = w * 0.90f,
                    center = Offset(w * 0.88f, h * 0.28f)
                )
                // Sculpted silk wave 1 (upper sweeping curve with luminous rim)
                val wave1 = Path().apply {
                    moveTo(-w * 0.1f, h * 0.0f)
                    lineTo(w * 1.1f, h * 0.0f)
                    lineTo(w * 1.1f, h * 0.48f)
                    cubicTo(w * 0.72f, h * 0.62f, w * 0.50f, h * 0.18f, w * 0.12f, h * 0.34f)
                    cubicTo(-w * 0.02f, h * 0.40f, -w * 0.08f, h * 0.32f, -w * 0.1f, h * 0.26f)
                    close()
                }
                drawPath(
                    path = wave1,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0A1138).copy(alpha = 0.90f),
                            Color(0xFF1E3A8A).copy(alpha = 0.68f),
                            Color(0xFF6366F1).copy(alpha = 0.55f),
                            Color(0xFFC4B5FD).copy(alpha = 0.52f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h * 0.52f)
                    )
                )
                // Crisp luminous silk ridge highlight 1
                val ridge1 = Path().apply {
                    moveTo(-w * 0.08f, h * 0.28f)
                    cubicTo(w * 0.18f, h * 0.36f, w * 0.48f, h * 0.14f, w * 0.72f, h * 0.52f)
                    cubicTo(w * 0.86f, h * 0.62f, w * 1.0f, h * 0.52f, w * 1.1f, h * 0.46f)
                }
                drawPath(
                    path = ridge1,
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color(0xFF93C5FD).copy(alpha = 0.15f),
                            Color(0xFFE0E7FF).copy(alpha = 0.48f),
                            Color(0xFFC4B5FD).copy(alpha = 0.55f),
                            Color(0xFF8B5CF6).copy(alpha = 0.20f)
                        )
                    ),
                    style = Stroke(width = w * 0.055f)
                )
                // Lower sculpted silk wave 2 (soft periwinkle fold at bottom-right)
                val wave2 = Path().apply {
                    moveTo(-w * 0.1f, h * 1.05f)
                    lineTo(-w * 0.1f, h * 0.78f)
                    cubicTo(w * 0.22f, h * 0.60f, w * 0.52f, h * 0.88f, w * 1.1f, h * 0.54f)
                    lineTo(w * 1.1f, h * 1.05f)
                    close()
                }
                drawPath(
                    path = wave2,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF1D4ED8).copy(alpha = 0.70f),
                            Color(0xFF4338CA).copy(alpha = 0.76f),
                            Color(0xFFA78BFA).copy(alpha = 0.52f)
                        ),
                        start = Offset(0f, h),
                        end = Offset(w, h * 0.55f)
                    )
                )
                // Soft warm rose-lavender internal refraction bloom (just like reference #2 center!)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFF5D0FE).copy(alpha = 0.30f), Color(0xFF818CF8).copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(w * 0.44f, h * 0.42f),
                        radius = w * 0.42f
                    ),
                    radius = w * 0.42f,
                    center = Offset(w * 0.44f, h * 0.42f)
                )
                // Gentle readability scrim so crisp white text stays >= 4.5:1 everywhere
                drawRect(color = Color(0x3605091F))
            } else {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF93C5FD).copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.16f),
                        radius = w * 0.82f
                    ),
                    radius = w * 0.82f,
                    center = Offset(w * 0.15f, h * 0.16f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFC4B5FD).copy(alpha = 0.60f), Color.Transparent),
                        center = Offset(w * 0.86f, h * 0.42f),
                        radius = w * 0.82f
                    ),
                    radius = w * 0.82f,
                    center = Offset(w * 0.86f, h * 0.42f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFBFDBFE).copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(w * 0.25f, h * 0.85f),
                        radius = w * 0.80f
                    ),
                    radius = w * 0.80f,
                    center = Offset(w * 0.25f, h * 0.85f)
                )
            }
        }
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            content()
        }
    }
}

/**
 * True Liquid Glass card: ultra-translucent tinted body, diagonal gloss sheen,
 * inner top-left specular refraction glow, and crisp diagonal bright-white bevel rim.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    borderBrush: Brush = GlassTokens.specularRim,
    borderWidth: Dp = 1.15.dp,
    fillBrushOverride: Brush? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val fillBrush = fillBrushOverride ?: if (isDark) GlassTokens.darkLiquidFill else GlassTokens.lightLiquidFill
    val effectiveBorder = if (isDark) borderBrush else GlassTokens.lightGlassBorder

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier = modifier
                .clip(shape)
                .background(brush = fillBrush, shape = shape)
                .drawWithContent {
                    drawContent()
                    if (isDark) {
                        // Subtle top-left liquid glass specular highlight sheen
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.14f),
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.06f)
                                ),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            )
                        )
                    }
                }
                .border(width = borderWidth, brush = effectiveBorder, shape = shape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            content = content
        )
    }
}

/**
 * Circular crystal glass icon button with diagonal white specular rim.
 */
@Composable
fun GlassIconCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    Box(
        modifier = modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(
                if (isDark) {
                    Brush.linearGradient(listOf(Color(0x36FFFFFF), Color(0x14FFFFFF)))
                } else {
                    Brush.linearGradient(listOf(Color(0xCCFFFFFF), Color(0x99F1F5FF)))
                }
            )
            .border(
                width = 1.dp,
                brush = if (isDark) GlassTokens.specularRim else GlassTokens.lightGlassBorder,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Embedded frosted crystal squircle badge (matching reference #3's nested inner glass tiles).
 */
@Composable
fun NeonGradientIconBadge(
    icon: ImageVector,
    startColor: Color = NeonCyan,
    endColor: Color = NeonElectricBlue,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp
) {
    val isDark = isDarkGlassScheme()
    val badgeFill = if (isDark) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                startColor.copy(alpha = 0.22f),
                endColor.copy(alpha = 0.14f)
            )
        )
    } else {
        Brush.linearGradient(listOf(endColor.copy(alpha = 0.92f), startColor.copy(alpha = 0.85f)))
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(15.dp))
            .background(badgeFill)
            .border(
                width = 1.dp,
                brush = if (isDark) {
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.72f),
                            startColor.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.45f)
                        )
                    )
                } else {
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), endColor.copy(alpha = 0.35f)))
                },
                shape = RoundedCornerShape(15.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Glossy Liquid Glass pill CTA button ("Print Now >").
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
    val isDark = isDarkGlassScheme()
    val bgBrush = if (enabled) {
        GlassTokens.neonCtaBrush
    } else if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8)))
    }
    Box(
        modifier = modifier
            .height(height)
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(999.dp),
                        ambientColor = NeonElectricBlue,
                        spotColor = NeonViolet
                    )
                } else Modifier
            )
            .clip(RoundedCornerShape(999.dp))
            .background(bgBrush)
            .drawBehind {
                if (enabled) {
                    // Subtle curved glass top gloss reflection
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.55f
                        ),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }
            .border(
                width = 1.1.dp,
                brush = if (enabled) GlassTokens.specularRim else Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x11FFFFFF))),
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
 * Translucent glass status pill ("Active Sheet • Ready").
 */
@Composable
fun GlassStatusPill(
    text: String,
    dotColor: Color = NeonEmerald
) {
    val isDark = isDarkGlassScheme()
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isDark) Color.White.copy(alpha = 0.14f) else StudioNavy.copy(alpha = 0.10f),
        border = BorderStroke(
            0.9.dp,
            if (isDark) Color.White.copy(alpha = 0.36f) else StudioNavy.copy(alpha = 0.22f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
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
                color = if (isDark) Color.White else StudioNavy
            )
        }
    }
}

/**
 * SMART PRINT wordmark — Orbitron Bold Italic with crisp glass shimmer gradient.
 */
@Composable
fun NeonSmartPrintWordmark() {
    val text = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = LogoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic
            )
        ) {
            append("SMART ")
        }
        withStyle(
            SpanStyle(
                brush = if (isDarkGlassScheme()) Brush.horizontalGradient(listOf(Color(0xFFE0F2FE), Color(0xFF93C5FD), Color(0xFFC4B5FD))) else Brush.horizontalGradient(listOf(StudioNavy, NeonElectricBlue, NeonViolet)),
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
