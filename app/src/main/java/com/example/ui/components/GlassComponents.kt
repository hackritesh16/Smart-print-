package com.example.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LogoFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonElectricBlue
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet

private class LiquidGlassBackdropState(
    val blurredLayer: GraphicsLayer,
    var originInRoot: Offset = Offset.Zero,
    var hasRecorded: Boolean = false
)

private val LocalLiquidGlassBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }

object GlassTokens {
    val neonCtaBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xFF38BDF8), Color(0xFF3B82F6), Color(0xFF8B5CF6))
    )

    // True diagonal specular glass bezel rim (bright top-left & bottom-right, soft middle)
    val specularRim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.85f),
            Color.White.copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.65f)
        )
    )
    // Subtle prism chromatic dispersion rim (Apple iOS 26 Liquid Glass signature edge!)
    val prismRim = Brush.linearGradient(
        colors = listOf(
            Color(0xFFE0F2FE).copy(alpha = 0.88f),
            Color(0xFF93C5FD).copy(alpha = 0.28f),
            Color(0xFFF5D0FE).copy(alpha = 0.20f),
            Color(0xFFC4B5FD).copy(alpha = 0.72f)
        )
    )
    val cyanVioletBorder = prismRim
    val cyanBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.90f),
            Color(0xFF7DD3FC).copy(alpha = 0.34f),
            Color.White.copy(alpha = 0.12f),
            Color(0xFFE0F2FE).copy(alpha = 0.65f)
        )
    )
    val violetBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.88f),
            Color(0xFFC4B5FD).copy(alpha = 0.34f),
            Color(0xFFF5D0FE).copy(alpha = 0.18f),
            Color.White.copy(alpha = 0.62f)
        )
    )
    val subtleGlassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.58f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.42f)
        )
    )
    val lightGlassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.96f),
            Color(0xFF93C5FD).copy(alpha = 0.45f),
            Color.White.copy(alpha = 0.84f)
        )
    )

    // Ultra-translucent crystal frost tint so the real blurred silk waves shine through
    val darkLiquidFill = Brush.linearGradient(
        colors = listOf(
            Color(0x2EFFFFFF),
            Color(0x160C163B),
            Color(0x1408102B),
            Color(0x22C4B5FD)
        )
    )
    val lightLiquidFill = Brush.linearGradient(
        colors = listOf(
            Color(0xB2FFFFFF),
            Color(0x80EBF2FF),
            Color(0x96FFFFFF)
        )
    )
    val glassFillBrush = darkLiquidFill
}

private fun DrawScope.drawSilkWaves(isDark: Boolean) {
    val w = size.width
    val h = size.height
    if (isDark) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF060B24), Color(0xFF0A143E), Color(0xFF070C2A))
            )
        )
        // Vivid royal cobalt luminous pool (lower left)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF2563EB).copy(alpha = 0.95f), Color(0xFF1D4ED8).copy(alpha = 0.42f), Color.Transparent),
                center = Offset(w * 0.14f, h * 0.72f),
                radius = w * 0.96f
            ),
            radius = w * 0.96f,
            center = Offset(w * 0.14f, h * 0.72f)
        )
        // Rich indigo-violet silk plume (upper right)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF7C3AED).copy(alpha = 0.85f), Color(0xFF4F46E5).copy(alpha = 0.42f), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.24f),
                radius = w * 0.92f
            ),
            radius = w * 0.92f,
            center = Offset(w * 0.88f, h * 0.24f)
        )
        // Sculpted sweeping silk fold 1
        val wave1 = Path().apply {
            moveTo(-w * 0.1f, 0f)
            lineTo(w * 1.1f, 0f)
            lineTo(w * 1.1f, h * 0.48f)
            cubicTo(w * 0.72f, h * 0.62f, w * 0.50f, h * 0.18f, w * 0.10f, h * 0.34f)
            cubicTo(-w * 0.04f, h * 0.40f, -w * 0.08f, h * 0.30f, -w * 0.1f, h * 0.26f)
            close()
        }
        drawPath(
            path = wave1,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0A1138).copy(alpha = 0.90f),
                    Color(0xFF1E3A8A).copy(alpha = 0.72f),
                    Color(0xFF6366F1).copy(alpha = 0.62f),
                    Color(0xFFC4B5FD).copy(alpha = 0.60f)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h * 0.52f)
            )
        )
        // Luminous pearlescent ridge highlight
        val ridge1 = Path().apply {
            moveTo(-w * 0.08f, h * 0.28f)
            cubicTo(w * 0.18f, h * 0.36f, w * 0.48f, h * 0.14f, w * 0.72f, h * 0.52f)
            cubicTo(w * 0.86f, h * 0.62f, w * 1.0f, h * 0.52f, w * 1.1f, h * 0.46f)
        }
        drawPath(
            path = ridge1,
            brush = Brush.horizontalGradient(
                listOf(
                    Color(0xFF93C5FD).copy(alpha = 0.18f),
                    Color(0xFFE0E7FF).copy(alpha = 0.58f),
                    Color(0xFFF5D0FE).copy(alpha = 0.60f),
                    Color(0xFF8B5CF6).copy(alpha = 0.22f)
                )
            ),
            style = Stroke(width = w * 0.06f)
        )
        // Lower flowing periwinkle silk fold
        val wave2 = Path().apply {
            moveTo(-w * 0.1f, h * 1.05f)
            lineTo(-w * 0.1f, h * 0.78f)
            cubicTo(w * 0.22f, h * 0.58f, w * 0.52f, h * 0.88f, w * 1.1f, h * 0.52f)
            lineTo(w * 1.1f, h * 1.05f)
            close()
        }
        drawPath(
            path = wave2,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF1D4ED8).copy(alpha = 0.75f),
                    Color(0xFF4338CA).copy(alpha = 0.80f),
                    Color(0xFFA78BFA).copy(alpha = 0.60f)
                ),
                start = Offset(0f, h),
                end = Offset(w, h * 0.55f)
            )
        )
        // Center warm rose-lavender internal bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF5D0FE).copy(alpha = 0.36f), Color(0xFF818CF8).copy(alpha = 0.18f), Color.Transparent),
                center = Offset(w * 0.44f, h * 0.42f),
                radius = w * 0.44f
            ),
            radius = w * 0.44f,
            center = Offset(w * 0.44f, h * 0.42f)
        )
        // Soft readability veil
        drawRect(color = Color(0x2804081D))
    } else {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFE5EEFF), Color(0xFFF3EFFE), Color(0xFFE2EEFF))
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF60A5FA).copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.15f, h * 0.16f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.15f, h * 0.16f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFA78BFA).copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.86f, h * 0.42f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.86f, h * 0.42f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF93C5FD).copy(alpha = 0.65f), Color.Transparent),
                center = Offset(w * 0.25f, h * 0.85f),
                radius = w * 0.82f
            ),
            radius = w * 0.82f,
            center = Offset(w * 0.25f, h * 0.85f)
        )
    }
}

/**
 * Full-screen Liquid Glass backdrop. On Android 12+ (API 31+), records a single-pass
 * hardware-blurred GraphicsLayer of the silk waves so every GlassCard & pill inside
 * displays genuine real-time optical frosted blur at its exact scrolled position!
 */
@Composable
fun AuroraGlassBackground(
    isDark: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val blurredLayer = rememberGraphicsLayer()
    val backdropState = remember(blurredLayer) { LiquidGlassBackdropState(blurredLayer) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                backdropState.originInRoot = coords.positionInRoot()
            }
            .drawBehind {
                // Draw sharp waves directly on screen
                drawSilkWaves(isDark)
                // Record once into hardware-blurred layer for child GlassCards
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    blurredLayer.renderEffect = AndroidRenderEffect
                        .createBlurEffect(68f, 68f, Shader.TileMode.MIRROR)
                        .asComposeRenderEffect()
                }
                blurredLayer.record {
                    drawSilkWaves(isDark)
                }
                backdropState.hasRecorded = true
            }
    ) {
        CompositionLocalProvider(
            LocalLiquidGlassBackdrop provides backdropState,
            LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {
            content()
        }
    }
}

/**
 * True optical Liquid Glass card:
 * - Real Android 12+ RenderEffect backdrop blur sampled from the exact scrolled position behind the card
 * - Ultra-translucent crystal frost tint
 * - Curved top-left specular gloss sweep
 * - Chromatic prism diagonal bevel rim (iOS 26 Liquid Glass signature look!)
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    borderBrush: Brush = GlassTokens.prismRim,
    borderWidth: Dp = 1.2.dp,
    fillBrushOverride: Brush? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val backdropState = LocalLiquidGlassBackdrop.current
    var cardPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var hasPos by remember { mutableStateOf(false) }

    val fillBrush = fillBrushOverride ?: if (isDark) GlassTokens.darkLiquidFill else GlassTokens.lightLiquidFill
    val effectiveBorder = if (isDark) borderBrush else GlassTokens.lightGlassBorder

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier = modifier
                .onGloballyPositioned { coords ->
                    cardPosInRoot = coords.positionInRoot()
                    hasPos = true
                }
                .clip(shape)
                .drawBehind {
                    // 1. Sample exact hardware-blurred slice of the silk waves behind this card!
                    if (hasPos && backdropState != null && backdropState.hasRecorded) {
                        val dx = backdropState.originInRoot.x - cardPosInRoot.x
                        val dy = backdropState.originInRoot.y - cardPosInRoot.y
                        translate(left = dx, top = dy) {
                            drawLayer(backdropState.blurredLayer)
                        }
                    }
                    // 2. Translucent crystal frost tint
                    drawRect(brush = fillBrush)
                }
                .drawWithContent {
                    drawContent()
                    // 3. Curved specular top-left gloss sheen + subtle bottom glass thickness
                    if (isDark) {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.16f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.08f),
                                    Color.White.copy(alpha = 0.08f)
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
 * Circular crystal glass icon button with real diagonal specular bevel rim.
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
            .size(42.dp)
            .clip(CircleShape)
            .background(
                if (isDark) {
                    Brush.linearGradient(listOf(Color(0x3EFFFFFF), Color(0x16FFFFFF)))
                } else {
                    Brush.linearGradient(listOf(Color(0xD8FFFFFF), Color(0xA6F1F5FF)))
                }
            )
            .border(
                width = 1.05.dp,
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
 * Embedded frosted crystal squircle badge (nested inner glass tile style).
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
            .clip(RoundedCornerShape(15.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.26f),
                        startColor.copy(alpha = 0.24f),
                        endColor.copy(alpha = 0.16f)
                    )
                )
            )
            .border(
                width = 1.05.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.80f),
                        startColor.copy(alpha = 0.30f),
                        Color.White.copy(alpha = 0.50f)
                    )
                ),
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
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.32f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.55f
                        ),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }
            .border(
                width = 1.15.dp,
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
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.White.copy(alpha = 0.16f),
        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.42f))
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
                color = Color.White
            )
        }
    }
}

/**
 * SMART PRINT wordmark — Orbitron ExtraBold Italic with pearlescent liquid glass shimmer.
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
                brush = Brush.horizontalGradient(listOf(Color(0xFFE0F2FE), Color(0xFF93C5FD), Color(0xFFF5D0FE))),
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
