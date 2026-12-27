package com.slatenote.app.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slatenote.app.model.CoverStyle

data class VeloThemePreset(
    val id: String,
    val name: String,
    val shortName: String,
    val isDark: Boolean,
    val accentStart: Color,
    val accentMid: Color,
    val accentEnd: Color,
    val surface: Color,
    val cardSurface: Color,
    val text: Color,
    val mutedText: Color,
    val border: Color,
    val omniboxBg: Color,
    val buttonBg: Color,
    val buttonHover: Color,
    val tabInactive: Color,
    val tabActive: Color,
    val highlight: Color,
    val highlightEnd: Color,
    val canvasDeskArgb: Int
)

object VeloThemes {
    val StudioBone = VeloThemePreset(
        id = "studio-bone",
        name = "Studio Bone (Gradient)",
        shortName = "BONE",
        isDark = false,
        accentStart = Color(0xFFF4F3EE),
        accentMid = Color(0xFFEFECE3),
        accentEnd = Color(0xFFF8DFD4),
        surface = Color(0xFFF4F3EE),
        cardSurface = Color(0xFFFAF9F5),
        text = Color(0xFF111111),
        mutedText = Color(0xFF57534E),
        border = Color(0xFFC9C5B8),
        omniboxBg = Color(0xFFFFFFFF),
        buttonBg = Color(0xFFE9E6DC),
        buttonHover = Color(0xFFDDD9CC),
        tabInactive = Color(0xFFEAE7DD),
        tabActive = Color(0xFFFFFFFF),
        highlight = Color(0xFFF24E1E),
        highlightEnd = Color(0xFFEA580C),
        canvasDeskArgb = 0xFFE8E4D9.toInt()
    )

    val StudioVermilion = VeloThemePreset(
        id = "studio-vermilion",
        name = "Studio Vermilion Sunset",
        shortName = "SUNSET",
        isDark = false,
        accentStart = Color(0xFFF4F3EE),
        accentMid = Color(0xFFFCE1D4),
        accentEnd = Color(0xFFFDE68A),
        surface = Color(0xFFF6EFE9),
        cardSurface = Color(0xFFFFFBF7),
        text = Color(0xFF111111),
        mutedText = Color(0xFF57534E),
        border = Color(0xFFD6C5B8),
        omniboxBg = Color(0xFFFFFFFF),
        buttonBg = Color(0xFFEFE4DC),
        buttonHover = Color(0xFFE5D4C8),
        tabInactive = Color(0xFFF0E5DD),
        tabActive = Color(0xFFFFFFFF),
        highlight = Color(0xFFF24E1E),
        highlightEnd = Color(0xFFD97706),
        canvasDeskArgb = 0xFFEDE2D8.toInt()
    )

    val StudioEmerald = VeloThemePreset(
        id = "studio-emerald",
        name = "Studio Emerald Paper",
        shortName = "EMERALD",
        isDark = false,
        accentStart = Color(0xFFF4F3EE),
        accentMid = Color(0xFFE3F2E8),
        accentEnd = Color(0xFFCCFBF1),
        surface = Color(0xFFF1F5F2),
        cardSurface = Color(0xFFF9FCFA),
        text = Color(0xFF111111),
        mutedText = Color(0xFF4B5563),
        border = Color(0xFFBFD4C6),
        omniboxBg = Color(0xFFFFFFFF),
        buttonBg = Color(0xFFE2ECE6),
        buttonHover = Color(0xFFD4E4DA),
        tabInactive = Color(0xFFE5EEE8),
        tabActive = Color(0xFFFFFFFF),
        highlight = Color(0xFF1D9E4A),
        highlightEnd = Color(0xFF0D9488),
        canvasDeskArgb = 0xFFE2ECE6.toInt()
    )

    val EditorialNoir = VeloThemePreset(
        id = "editorial-noir",
        name = "Editorial Noir Gradient",
        shortName = "NOIR",
        isDark = true,
        accentStart = Color(0xFF0B0B0C),
        accentMid = Color(0xFF1D1310),
        accentEnd = Color(0xFF43170B),
        surface = Color(0xFF0E0E10),
        cardSurface = Color(0xFF181514),
        text = Color(0xFFF4F3EE),
        mutedText = Color(0xFFA8A29E),
        border = Color(0xFF38302C),
        omniboxBg = Color(0xFF141211),
        buttonBg = Color(0xFF201B19),
        buttonHover = Color(0xFF2F2724),
        tabInactive = Color(0xFF171413),
        tabActive = Color(0xFF25201E),
        highlight = Color(0xFFF24E1E),
        highlightEnd = Color(0xFFF59E0B),
        canvasDeskArgb = 0xFF0F0D0E.toInt()
    )

    val SystemDynamicFallback = VeloThemePreset(
        id = "system-you",
        name = "System Wallpaper (Material You)",
        shortName = "SYSTEM",
        isDark = false,
        accentStart = Color(0xFFF3F0FF),
        accentMid = Color(0xFFEBE5FF),
        accentEnd = Color(0xFFDDD6FE),
        surface = Color(0xFFF7F5FF),
        cardSurface = Color(0xFFFFFFFF),
        text = Color(0xFF1A1625),
        mutedText = Color(0xFF5B556B),
        border = Color(0xFFC4B5FD),
        omniboxBg = Color(0xFFFFFFFF),
        buttonBg = Color(0xFFEDE9FE),
        buttonHover = Color(0xFFDDD6FE),
        tabInactive = Color(0xFFEDE9FE),
        tabActive = Color(0xFFFFFFFF),
        highlight = Color(0xFF7C3AED),
        highlightEnd = Color(0xFFA78BFA),
        canvasDeskArgb = 0xFFE9E5F5.toInt()
    )

    val All = listOf(StudioBone, StudioVermilion, StudioEmerald, EditorialNoir, SystemDynamicFallback)

    fun resolve(id: String?): VeloThemePreset =
        All.find { it.id.equals(id, ignoreCase = true) } ?: StudioBone

    fun resolveWithContext(context: Context, id: String?, isSystemDark: Boolean): VeloThemePreset {
        if (!id.equals(SystemDynamicFallback.id, ignoreCase = true)) {
            return resolve(id)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return if (isSystemDark) EditorialNoir.copy(id = "system-you", shortName = "SYSTEM") else SystemDynamicFallback
        }
        val scheme = if (isSystemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        return VeloThemePreset(
            id = "system-you",
            name = "System Wallpaper (Material You)",
            shortName = "SYSTEM",
            isDark = isSystemDark,
            accentStart = scheme.background,
            accentMid = scheme.surfaceVariant,
            accentEnd = scheme.primaryContainer,
            surface = scheme.background,
            cardSurface = scheme.surface,
            text = scheme.onBackground,
            mutedText = scheme.onSurfaceVariant,
            border = scheme.outlineVariant,
            omniboxBg = if (isSystemDark) scheme.surfaceVariant else Color.White,
            buttonBg = scheme.secondaryContainer,
            buttonHover = scheme.primaryContainer,
            tabInactive = scheme.surfaceVariant,
            tabActive = scheme.surface,
            highlight = scheme.primary,
            highlightEnd = scheme.tertiary,
            canvasDeskArgb = scheme.surfaceVariant.toArgb()
        )
    }
}

val LocalVeloTheme = staticCompositionLocalOf { VeloThemes.StudioBone }

data class VeloGlassSwatchSpec(
    val tintStart: Color,
    val tintEnd: Color,
    val orbColor: Color,
    val rimColor: Color
)

object VeloSwatches {
    fun forCoverStyle(style: CoverStyle): VeloGlassSwatchSpec = when (style) {
        CoverStyle.CORAL_STUDIO -> VeloGlassSwatchSpec(
            tintStart = Color(0xC2F24E1E),
            tintEnd = Color(0x88FB7185),
            orbColor = Color(0xFFF24E1E),
            rimColor = Color(0xC4FFDCCD)
        )
        CoverStyle.SAGE_BOTANICAL -> VeloGlassSwatchSpec(
            tintStart = Color(0xBC1D9E4A),
            tintEnd = Color(0x820D9488),
            orbColor = Color(0xFF1D9E4A),
            rimColor = Color(0xB8D1FAE5)
        )
        CoverStyle.MIDNIGHT_SLATE,
        CoverStyle.GRAPHITE_PRO -> VeloGlassSwatchSpec(
            tintStart = Color(0xCC1C120E),
            tintEnd = Color(0x98442A1E),
            orbColor = Color(0xFF78350F),
            rimColor = Color(0x80F4F3EE)
        )
        CoverStyle.AMBER_CRAFT,
        CoverStyle.CREAM_CLASSIC -> VeloGlassSwatchSpec(
            tintStart = Color(0xBCD97706),
            tintEnd = Color(0x85A85828),
            orbColor = Color(0xFFF59E0B),
            rimColor = Color(0xB8FEF3C7)
        )
        CoverStyle.OCEAN_LINEN -> VeloGlassSwatchSpec(
            tintStart = Color(0xBC4F46E5),
            tintEnd = Color(0x820EA5E9),
            orbColor = Color(0xFF6366F1),
            rimColor = Color(0xB8E0E7FF)
        )
        CoverStyle.PLUM_JOURNAL -> VeloGlassSwatchSpec(
            tintStart = Color(0xBCE11D48),
            tintEnd = Color(0x85BE185D),
            orbColor = Color(0xFFFB7185),
            rimColor = Color(0xB8FFE4E6)
        )
    }
}

fun VeloThemePreset.headerBrush(): Brush = Brush.linearGradient(
    colors = listOf(accentStart, accentMid, accentEnd),
    start = Offset(0f, 0f),
    end = Offset(900f, 180f)
)

fun VeloThemePreset.drawerBrush(): Brush = Brush.linearGradient(
    colors = listOf(surface, accentMid, accentEnd),
    start = Offset(0f, 0f),
    end = Offset(320f, 1100f)
)

fun VeloThemePreset.accentGradientBrush(): Brush = Brush.linearGradient(
    colors = listOf(highlight, highlightEnd)
)

fun VeloThemePreset.wordmarkBrush(): Brush = Brush.linearGradient(
    colors = if (isDark) {
        listOf(Color(0xFFF4F3EE), Color(0xFFF4F3EE), highlight, highlightEnd)
    } else {
        listOf(Color(0xFF0D0D0D), Color(0xFF1C1917), highlight, highlightEnd)
    }
)

/**
 * Full-bleed VeloBrowser backdrop matching StartPageGenerator's warm bone/noir
 * gradient paired with diffused vermilion & emerald radial ambient glows.
 */
@Composable
fun VeloStudioBackdropCanvas(
    preset: VeloThemePreset = LocalVeloTheme.current,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    if (preset.isDark) preset.surface else preset.accentStart,
                    preset.accentMid,
                    preset.accentEnd
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // Upper-right vermilion ambient warmth (matches StartPageGenerator 84% 18%)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    preset.highlight.copy(alpha = if (preset.isDark) 0.24f else 0.19f),
                    Color.Transparent
                ),
                center = Offset(w * 0.84f, h * 0.18f),
                radius = maxOf(w, h) * 0.50f
            ),
            center = Offset(w * 0.84f, h * 0.18f),
            radius = maxOf(w, h) * 0.50f
        )

        // Bottom-left emerald ambient balance (matches StartPageGenerator 14% 85%)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1D9E4A).copy(alpha = if (preset.isDark) 0.14f else 0.12f),
                    Color.Transparent
                ),
                center = Offset(w * 0.14f, h * 0.85f),
                radius = maxOf(w, h) * 0.48f
            ),
            center = Offset(w * 0.14f, h * 0.85f),
            radius = maxOf(w, h) * 0.48f
        )
    }
}

/**
 * Renders the signature SlateNote curled-sheet, folded ribbon, and diagonal stylus
 * mark matched to the app's launcher icon, adapting live to the active theme or
 * Android Material You system wallpaper accent colors.
 */
@Composable
fun VeloBrandLogoIcon(
    modifier: Modifier = Modifier,
    accent: Color = LocalVeloTheme.current.highlight
) {
    val theme = LocalVeloTheme.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Left/back curled ribbon fold
        val backFold = Path().apply {
            moveTo(w * 0.25f, h * 0.48f)
            cubicTo(w * 0.08f, h * 0.50f, w * 0.03f, h * 0.67f, w * 0.05f, h * 0.83f)
            cubicTo(w * 0.07f, h * 0.93f, w * 0.14f, h * 0.99f, w * 0.24f, h * 0.99f)
            lineTo(w * 0.65f, h * 0.99f)
            lineTo(w * 0.53f, h * 0.64f)
            cubicTo(w * 0.37f, h * 0.62f, w * 0.30f, h * 0.56f, w * 0.25f, h * 0.48f)
            close()
        }
        drawPath(
            path = backFold,
            brush = Brush.linearGradient(
                colors = listOf(theme.highlightEnd, accent),
                start = Offset(0f, h * 0.48f),
                end = Offset(w * 0.6f, h)
            )
        )

        // 2. Front sweeping ribbon wing
        val frontFold = Path().apply {
            moveTo(w * 0.21f, h * 0.99f)
            cubicTo(w * 0.14f, h * 0.99f, w * 0.09f, h * 0.93f, w * 0.13f, h * 0.85f)
            cubicTo(w * 0.17f, h * 0.75f, w * 0.31f, h * 0.76f, w * 0.48f, h * 0.73f)
            cubicTo(w * 0.65f, h * 0.71f, w * 0.77f, h * 0.66f, w * 0.83f, h * 0.61f)
            cubicTo(w * 0.85f, h * 0.74f, w * 0.78f, h * 0.99f, w * 0.53f, h * 0.99f)
            close()
        }
        drawPath(
            path = frontFold,
            brush = Brush.linearGradient(
                colors = listOf(accent.copy(alpha = 0.85f), theme.highlightEnd, Color.White.copy(alpha = 0.86f)),
                start = Offset(w * 0.15f, h * 0.95f),
                end = Offset(w * 0.82f, h * 0.62f)
            )
        )

        // 3. Top curled sheet
        val sheet = Path().apply {
            moveTo(w * 0.51f, h * 0.65f)
            cubicTo(w * 0.29f, h * 0.56f, w * 0.11f, h * 0.47f, w * 0.11f, h * 0.29f)
            cubicTo(w * 0.11f, h * 0.12f, w * 0.28f, h * 0.03f, w * 0.53f, h * 0.03f)
            lineTo(w * 0.76f, h * 0.03f)
            cubicTo(w * 0.82f, h * 0.03f, w * 0.85f, h * 0.08f, w * 0.82f, h * 0.14f)
            cubicTo(w * 0.74f, h * 0.29f, w * 0.63f, h * 0.47f, w * 0.51f, h * 0.65f)
            close()
        }
        drawPath(
            path = sheet,
            brush = Brush.linearGradient(
                colors = listOf(Color.White, Color(0xFFEDE9FE)),
                start = Offset(w * 0.12f, 0f),
                end = Offset(w * 0.80f, h * 0.65f)
            )
        )
        drawPath(
            path = sheet,
            color = accent.copy(alpha = 0.28f),
            style = Stroke(width = 1f)
        )

        // 4. Two rounded note bars
        drawRoundRect(
            color = accent.copy(alpha = 0.85f),
            topLeft = Offset(w * 0.29f, h * 0.18f),
            size = Size(w * 0.36f, h * 0.075f),
            cornerRadius = CornerRadius(h * 0.038f, h * 0.038f)
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.72f),
            topLeft = Offset(w * 0.30f, h * 0.31f),
            size = Size(w * 0.28f, h * 0.075f),
            cornerRadius = CornerRadius(h * 0.038f, h * 0.038f)
        )

        // 5. Angled diagonal stylus nib
        val stylus = Path().apply {
            moveTo(w * 0.86f, h * 0.17f)
            cubicTo(w * 0.91f, h * 0.14f, w * 0.97f, h * 0.20f, w * 0.94f, h * 0.26f)
            lineTo(w * 0.71f, h * 0.51f)
            lineTo(w * 0.61f, h * 0.58f)
            lineTo(w * 0.66f, h * 0.46f)
            close()
        }
        drawPath(
            path = stylus,
            brush = Brush.linearGradient(
                colors = listOf(theme.highlightEnd, accent),
                start = Offset(w * 0.94f, h * 0.18f),
                end = Offset(w * 0.61f, h * 0.58f)
            )
        )
    }
}

/**
 * Draws a soft multi-layer drop shadow strictly OUTSIDE the pill outline using
 * [ClipOp.Difference] so translucent liquid-glass fills never suffer muddy interior
 * shadow bleed or Skia opaque-occluder punchout bands across floating toolbars.
 */
internal fun DrawScope.drawOuterLiquidGlassShadow(
    shape: Shape,
    preset: VeloThemePreset,
    shadowElevation: Dp
) {
    if (shadowElevation <= 0.dp || size.width <= 0f || size.height <= 0f) return
    val elevPx = shadowElevation.toPx()
    val outline = shape.createOutline(size, layoutDirection, this)
    val interiorPath = Path().apply { addOutline(outline) }
    val shadowColor = Color(0xFF0F172A)
    val darkMult = if (preset.isDark) 1.6f else 1.0f
    val layers = listOf(
        0.95f to 0.012f,
        0.70f to 0.020f,
        0.48f to 0.030f,
        0.28f to 0.042f,
        0.12f to 0.055f
    )
    clipPath(path = interiorPath, clipOp = ClipOp.Difference) {
        for ((spreadFrac, alpha) in layers) {
            val spread = elevPx * 0.82f * spreadFrac
            val dy = elevPx * 0.25f * spreadFrac
            val layerAlpha = (alpha * darkMult).coerceAtMost(0.25f)
            if (outline is Outline.Rounded) {
                val rr = outline.roundRect
                drawRoundRect(
                    color = shadowColor.copy(alpha = layerAlpha),
                    topLeft = Offset(-spread, -spread * 0.45f + dy),
                    size = Size(size.width + spread * 2f, size.height + spread * 1.45f),
                    cornerRadius = CornerRadius(
                        rr.topLeftCornerRadius.x + spread,
                        rr.topLeftCornerRadius.y + spread
                    )
                )
            } else {
                drawRect(
                    color = shadowColor.copy(alpha = layerAlpha),
                    topLeft = Offset(-spread, -spread * 0.45f + dy),
                    size = Size(size.width + spread * 2f, size.height + spread * 1.45f)
                )
            }
        }
    }
}

/**
 * Translucent liquid-glass container used for Editor floating tool docks, brush
 * popovers, and page jump pills, featuring an outer-only shadow halo, diagonal
 * specular sheen, and crisp glass rim.
 */
fun Modifier.veloLiquidGlassSurface(
    shape: Shape,
    preset: VeloThemePreset,
    tintAlpha: Float = 0.86f,
    shadowElevation: Dp = 10.dp
): Modifier {
    val bgTop = if (preset.isDark) Color(0xE01A1615) else Color(0xE6FFFFFF)
    val bgBot = if (preset.isDark) Color(0xCC12100F) else Color(0xD8F4F3EE)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (preset.isDark) 0.34f else 0.92f),
            preset.border.copy(alpha = 0.65f),
            preset.highlight.copy(alpha = 0.28f)
        )
    )
    return this
        .then(
            if (shadowElevation > 0.dp) {
                Modifier.drawBehind { drawOuterLiquidGlassShadow(shape, preset, shadowElevation) }
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(bgTop.copy(alpha = tintAlpha), bgBot.copy(alpha = tintAlpha))
            )
        )
        .drawBehind {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (preset.isDark) 0.10f else 0.28f),
                        Color.Transparent
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width * 0.65f, size.height * 0.7f)
                )
            )
        }
        .border(width = 1.dp, brush = rimBrush, shape = shape)
}

/**
 * Pointer-isolating Liquid-Glass Surface wrapper that keeps Material [Surface]'s
 * shadowElevation at 0dp so the outer-only shadow halo is rendered outside the
 * translucent pill rather than clipped inside it.
 */
@Composable
fun VeloLiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    tintAlpha: Float = 0.86f,
    shadowElevation: Dp = 10.dp,
    content: @Composable () -> Unit
) {
    val theme = LocalVeloTheme.current
    Surface(
        shape = shape,
        shadowElevation = 0.dp,
        color = Color.Transparent,
        modifier = modifier.veloLiquidGlassSurface(
            shape = shape,
            preset = theme,
            tintAlpha = tintAlpha,
            shadowElevation = shadowElevation
        ),
        content = content
    )
}

/**
 * Signature sharp-cornered architectural ChromeIconButton from VeloBrowser's App.xaml.
 */
@Composable
fun VeloChromeButton(
    text: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentHighlight: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
) {
    val theme = LocalVeloTheme.current
    val bgModifier = if (accentHighlight) {
        Modifier.background(theme.accentGradientBrush())
    } else if (highlighted) {
        Modifier.background(theme.tabActive)
    } else {
        Modifier.background(theme.buttonBg)
    }
    val fgColor = if (accentHighlight) Color(0xFFF4F3EE) else theme.text
    val borderColor = when {
        accentHighlight -> theme.highlightEnd
        highlighted -> theme.text
        else -> theme.border
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .then(bgModifier)
            .border(1.dp, borderColor, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = text, tint = fgColor, modifier = Modifier.size(15.dp))
            if (text != null) Spacer(Modifier.width(5.dp))
        }
        if (text != null) {
            Text(
                text = text,
                color = fgColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * Sharp StudioNavRadio row from App.xaml featuring the 3dp vertical accent strip
 * on selected items and structural border framing.
 */
@Composable
fun VeloNavRadioItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    trailingBadge: String? = null,
    leadingDotColor: Color? = null
) {
    val theme = LocalVeloTheme.current
    val shape = RoundedCornerShape(3.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .background(if (selected) theme.tabActive else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, theme.text, shape)
                else Modifier
            )
            .clickable(onClick = onClick)
            .height(38.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 3dp left accent strip (App.xaml AccentStrip)
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .fillMaxHeight()
                .then(
                    if (selected) Modifier.background(theme.accentGradientBrush())
                    else Modifier.background(Color.Transparent)
                )
        )
        Spacer(Modifier.width(9.dp))
        if (leadingDotColor != null) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(leadingDotColor)
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) theme.highlight else theme.mutedText,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = if (selected) theme.text else theme.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailingBadge != null) {
            Text(
                text = trailingBadge,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) theme.highlight else theme.mutedText,
                modifier = Modifier.padding(end = 10.dp)
            )
        }
    }
}

/**
 * Port of VeloBrowser StartPageGenerator's `.tile` Liquid Glass Tile with ambient
 * orb refraction behind the card, vibrant translucent gradient fill, diagonal
 * 125deg specular glass sheen, and crisp bright inset top rim.
 */
@Composable
fun VeloLiquidGlassTile(
    swatch: VeloGlassSwatchSpec,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
    ) {
        // Ambient orb glow behind card for refractive glass depth
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        swatch.orbColor.copy(alpha = 0.34f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.62f),
                    radius = size.maxDimension * 0.64f
                ),
                radius = size.maxDimension * 0.64f,
                center = Offset(size.width * 0.5f, size.height * 0.62f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = if (selected) 14.dp else 10.dp,
                    shape = shape,
                    ambientColor = swatch.orbColor,
                    spotColor = Color(0xFF0F172A)
                )
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(swatch.tintStart, swatch.tintEnd),
                        start = Offset(0f, 0f),
                        end = Offset(450f, 520f)
                    )
                )
                .drawBehind {
                    // 125deg glass reflection sheen (::before in StartPageGenerator.cs)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.34f),
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width * 0.72f, size.height * 0.66f)
                        )
                    )
                    // Specular top inner rim highlight
                    drawLine(
                        color = Color.White.copy(alpha = 0.62f),
                        start = Offset(22f, 1.5f),
                        end = Offset(size.width - 22f, 1.5f),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                }
                .border(
                    width = if (selected) 2.5.dp else 1.1.dp,
                    color = if (selected) Color(0xFF111111) else swatch.rimColor,
                    shape = shape
                )
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            content = content
        )
    }
}
