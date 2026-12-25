package com.slatenote.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val AuroraColors = darkColorScheme(
    primary = Color(0xFF67E8F9),
    onPrimary = Color(0xFF06253A),
    primaryContainer = Color(0xFF1D4168),
    onPrimaryContainer = Color(0xFFE0F7FA),
    secondary = Color(0xFFA78BFA),
    onSecondary = Color(0xFF1E1348),
    secondaryContainer = Color(0xFF2D2559),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = Color(0xFF2DD4BF),
    background = Color(0xFF0A1429),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF152544),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1F3359),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF426291),
    error = Color(0xFFF87171)
)

private val SlateTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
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
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AuroraColors,
        typography = SlateTypography,
        content = content
    )
}
