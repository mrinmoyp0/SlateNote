package com.slatenote.app.ui.theme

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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

    val All = listOf(StudioBone, StudioVermilion, StudioEmerald, EditorialNoir)

    fun resolve(id: String?): VeloThemePreset =
        All.find { it.id.equals(id, ignoreCase = true) } ?: StudioBone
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
 * Geometric Velo/Slate square-rounded brand badge matching VeloBrowser's SVG logo
 * in StartPageGenerator.cs & BrandBadge in MainWindow.xaml.
 */
@Composable
fun VeloBrandLogoIcon(
    modifier: Modifier = Modifier,
    accent: Color = LocalVeloTheme.current.highlight
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val corner = minOf(w, h) * 0.16f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF111111), Color(0xFF7C2D12), accent),
                start = Offset.Zero,
                end = Offset(w, h)
            ),
            cornerRadius = CornerRadius(corner, corner)
        )
        // Architectural folded V/S nib mark
        val mark = Path().apply {
            moveTo(w * 0.22f, h * 0.24f)
            lineTo(w * 0.38f, h * 0.24f)
            lineTo(w * 0.50f, h * 0.60f)
            lineTo(w * 0.62f, h * 0.24f)
            lineTo(w * 0.78f, h * 0.24f)
            lineTo(w * 0.57f, h * 0.78f)
            lineTo(w * 0.43f, h * 0.78f)
            close()
        }
        drawPath(mark, color = Color(0xFFF4F3EE))
        drawRect(
            color = accent,
            topLeft = Offset(w * 0.68f, h * 0.66f),
            size = Size(w * 0.14f, h * 0.14f)
        )
    }
}

/**
 * Translucent liquid-glass container used for Editor floating tool docks, brush
 * popovers, and page jump pills, featuring diagonal specular sheen + inner rim.
 */
fun Modifier.veloLiquidGlassSurface(
    shape: Shape,
    preset: VeloThemePreset,
    tintAlpha: Float = 0.86f
): Modifier {
    val bgTop = if (preset.isDark) Color(0xE01A1615) else Color(0xDEFFFFFF)
    val bgBot = if (preset.isDark) Color(0xCC12100F) else Color(0xCEF4F3EE)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (preset.isDark) 0.34f else 0.92f),
            preset.border.copy(alpha = 0.65f),
            preset.highlight.copy(alpha = 0.28f)
        )
    )
    return this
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
            .padding(vertical = 3.dp)
            .clip(shape)
            .background(if (selected) theme.tabActive else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) theme.text else theme.border.copy(alpha = 0.55f),
                shape = shape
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
