package com.slatenote.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object AuroraPalette {
    val DeepNightTop = Color(0xFF0A1429)
    val DeepNightMid = Color(0xFF102344)
    val DeepNightBottom = Color(0xFF0D1833)

    val CyanGlow = Color(0xFF38BDF8)
    val AquaGlow = Color(0xFF2DD4BF)
    val VioletGlow = Color(0xFF8B5CF6)
    val LavenderMist = Color(0xFFC4B5FD)
    val CobaltDeep = Color(0xFF1D4ED8)

    val GlassBaseDark = Color(0x9E142342)
    val GlassFillTop = Color(0x30FFFFFF)
    val GlassFillBottom = Color(0x12FFFFFF)
    val ActivePillTop = Color(0x4AFFFFFF)
    val ActivePillBottom = Color(0x1F93C5FD)

    val SpecularRimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.44f),
            Color.White.copy(alpha = 0.14f),
            Color(0xFF7DD3FC).copy(alpha = 0.28f)
        )
    )

    val SubtleRimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.30f),
            Color.White.copy(alpha = 0.09f),
            Color(0xFF93C5FD).copy(alpha = 0.22f)
        )
    )
}

/**
 * Pure vector Compose Canvas rendering the signature diagonal twilight aurora
 * lighting ribbons & radial luminescence behind all liquid-glass panels.
 */
@Composable
fun AuroraBackdropCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    AuroraPalette.DeepNightTop,
                    AuroraPalette.DeepNightMid,
                    Color(0xFF142A52),
                    AuroraPalette.DeepNightBottom
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // Top-left violet-indigo nebula bloom behind the floating sidebar
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF5B45B0).copy(alpha = 0.42f),
                    Color(0xFF3A4EA8).copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = Offset(w * 0.08f, h * 0.72f),
                radius = maxOf(w, h) * 0.58f
            ),
            center = Offset(w * 0.08f, h * 0.72f),
            radius = maxOf(w, h) * 0.58f
        )

        // Center-top cyan-teal luminous aurora bloom behind search & notebooks
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF28A4C8).copy(alpha = 0.46f),
                    Color(0xFF1F6DA8).copy(alpha = 0.20f),
                    Color.Transparent
                ),
                center = Offset(w * 0.56f, h * 0.34f),
                radius = maxOf(w, h) * 0.54f
            ),
            center = Offset(w * 0.56f, h * 0.34f),
            radius = maxOf(w, h) * 0.54f
        )

        // Right-edge lavender-indigo shimmer wave
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF7E66D4).copy(alpha = 0.36f),
                    Color(0xFF4338CA).copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(w * 0.90f, h * 0.52f),
                radius = maxOf(w, h) * 0.46f
            ),
            center = Offset(w * 0.90f, h * 0.52f),
            radius = maxOf(w, h) * 0.46f
        )

        // Diagonal sweeping aurora silk ribbon 1 (cyan-teal crest)
        val ribbon1 = Path().apply {
            moveTo(-w * 0.1f, h * 0.85f)
            cubicTo(
                w * 0.26f, h * 0.62f,
                w * 0.52f, h * 0.18f,
                w * 1.12f, h * 0.08f
            )
            lineTo(w * 1.12f, h * 0.34f)
            cubicTo(
                w * 0.62f, h * 0.38f,
                w * 0.30f, h * 0.78f,
                -w * 0.1f, h * 1.02f
            )
            close()
        }
        drawPath(
            path = ribbon1,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF60A5FA).copy(alpha = 0.06f),
                    Color(0xFF38BDF8).copy(alpha = 0.22f),
                    Color(0xFF5EEAD4).copy(alpha = 0.16f),
                    Color(0xFFA78BFA).copy(alpha = 0.12f)
                ),
                start = Offset(0f, h),
                end = Offset(w, 0f)
            )
        )

        // Diagonal silk ribbon 2 (iridescent violet-cyan highlight veil)
        val ribbon2 = Path().apply {
            moveTo(w * 0.05f, h * 0.58f)
            cubicTo(
                w * 0.35f, h * 0.44f,
                w * 0.65f, h * 0.34f,
                w * 1.08f, h * 0.48f
            )
            lineTo(w * 1.08f, h * 0.70f)
            cubicTo(
                w * 0.68f, h * 0.50f,
                w * 0.34f, h * 0.62f,
                w * 0.02f, h * 0.76f
            )
            close()
        }
        drawPath(
            path = ribbon2,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF818CF8).copy(alpha = 0.10f),
                    Color(0xFFC4B5FD).copy(alpha = 0.24f),
                    Color(0xFF38BDF8).copy(alpha = 0.18f),
                    Color(0xFF6366F1).copy(alpha = 0.10f)
                ),
                start = Offset(0f, h * 0.65f),
                end = Offset(w, h * 0.45f)
            )
        )
    }
}

/**
 * Iridescent crystal droplet icon matching the sidebar header emblem.
 */
@Composable
fun AuroraDropletLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val dropPath = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            cubicTo(w * 0.80f, h * 0.42f, w * 0.90f, h * 0.60f, w * 0.86f, h * 0.74f)
            cubicTo(w * 0.82f, h * 0.90f, w * 0.66f, h * 0.96f, w * 0.50f, h * 0.96f)
            cubicTo(w * 0.34f, h * 0.96f, w * 0.18f, h * 0.90f, w * 0.14f, h * 0.74f)
            cubicTo(w * 0.10f, h * 0.60f, w * 0.20f, h * 0.42f, w * 0.50f, h * 0.06f)
            close()
        }
        drawPath(
            path = dropPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFBAE6FD),
                    Color(0xFF67E8F9),
                    Color(0xFFA78BFA),
                    Color(0xFFF0ABFC)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
        // Specular highlight arc inside teardrop
        drawPath(
            path = dropPath,
            color = Color.White.copy(alpha = 0.55f),
            style = Stroke(width = 1.6f)
        )
        val sheen = Path().apply {
            moveTo(w * 0.36f, h * 0.48f)
            quadraticTo(w * 0.26f, h * 0.66f, w * 0.34f, h * 0.80f)
        }
        drawPath(
            path = sheen,
            color = Color.White.copy(alpha = 0.72f),
            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
        )
    }
}

fun Modifier.auroraGlassSurface(
    shape: Shape,
    highlighted: Boolean = false,
    darkGlass: Boolean = true,
    strongBorder: Boolean = true
): Modifier {
    val fillBrush = if (highlighted) {
        Brush.linearGradient(
            colors = listOf(
                AuroraPalette.ActivePillTop,
                AuroraPalette.ActivePillBottom
            )
        )
    } else if (darkGlass) {
        Brush.linearGradient(
            colors = listOf(
                Color(0x88182C50),
                Color(0x70111F3B),
                Color(0x801A2D54)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                AuroraPalette.GlassFillTop,
                AuroraPalette.GlassFillBottom
            )
        )
    }
    val rimBrush = if (highlighted || strongBorder) AuroraPalette.SpecularRimBrush else AuroraPalette.SubtleRimBrush
    return this
        .clip(shape)
        .background(fillBrush)
        .border(width = if (highlighted) 1.25.dp else 1.dp, brush = rimBrush, shape = shape)
}

@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    highlighted: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .auroraGlassSurface(shape = CircleShape, highlighted = highlighted, darkGlass = false)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Glowing aurora orb floating action button inspired by the lower-right orb
 * in the reference design, featuring a vector 4-point sparkle/plus glint.
 */
@Composable
fun AuroraFloatingOrb(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = modifier
            .size(58.dp)
            .shadow(14.dp, CircleShape, ambientColor = Color(0xFF38BDF8), spotColor = Color(0xFF8B5CF6))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF93C5FD).copy(alpha = 0.72f),
                            Color(0xFF38BDF8).copy(alpha = 0.48f),
                            Color(0xFF6366F1).copy(alpha = 0.62f),
                            Color(0xFF1E293B).copy(alpha = 0.85f)
                        )
                    )
                )
                .border(
                    width = 1.4.dp,
                    brush = AuroraPalette.SpecularRimBrush,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(28.dp)) {
                val cx = this.size.width * 0.5f
                val cy = this.size.height * 0.5f
                val rOuter = this.size.minDimension * 0.46f
                val rInner = rOuter * 0.24f
                val sparkle = Path().apply {
                    moveTo(cx, cy - rOuter)
                    quadraticTo(cx + rInner * 0.45f, cy - rInner * 0.45f, cx + rOuter, cy)
                    quadraticTo(cx + rInner * 0.45f, cy + rInner * 0.45f, cx, cy + rOuter)
                    quadraticTo(cx - rInner * 0.45f, cy + rInner * 0.45f, cx - rOuter, cy)
                    quadraticTo(cx - rInner * 0.45f, cy - rInner * 0.45f, cx, cy - rOuter)
                    close()
                }
                drawPath(
                    path = sparkle,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White, Color(0xFFBAE6FD), Color(0xFFE9D5FF))
                    )
                )
            }
        }
    }
}
