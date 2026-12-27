package com.slatenote.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val SlateTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun SlateNoteTheme(
    studioThemeId: String = "studio-bone",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isSystemDark = isSystemInDarkTheme()
    val preset = VeloThemes.resolveWithContext(context, studioThemeId, isSystemDark)

    val colorScheme = if (studioThemeId.equals("system-you", ignoreCase = true) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isSystemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (preset.isDark) {
        darkColorScheme(
            primary = preset.highlight,
            onPrimary = Color(0xFFF4F3EE),
            primaryContainer = preset.highlight.copy(alpha = 0.22f),
            onPrimaryContainer = Color(0xFFF4F3EE),
            secondary = preset.highlightEnd,
            onSecondary = Color(0xFFF4F3EE),
            secondaryContainer = preset.buttonBg,
            onSecondaryContainer = preset.text,
            background = preset.surface,
            onBackground = preset.text,
            surface = preset.cardSurface,
            onSurface = preset.text,
            surfaceVariant = preset.buttonBg,
            onSurfaceVariant = preset.mutedText,
            outline = preset.border,
            error = Color(0xFFF87171)
        )
    } else {
        lightColorScheme(
            primary = preset.highlight,
            onPrimary = Color(0xFFF4F3EE),
            primaryContainer = preset.highlight.copy(alpha = 0.14f),
            onPrimaryContainer = preset.text,
            secondary = preset.highlightEnd,
            onSecondary = Color(0xFFF4F3EE),
            secondaryContainer = preset.buttonBg,
            onSecondaryContainer = preset.text,
            background = preset.surface,
            onBackground = preset.text,
            surface = preset.cardSurface,
            onSurface = preset.text,
            surfaceVariant = preset.buttonBg,
            onSurfaceVariant = preset.mutedText,
            outline = preset.border,
            error = Color(0xFFDC2626)
        )
    }

    CompositionLocalProvider(LocalVeloTheme provides preset) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SlateTypography,
            content = content
        )
    }
}
