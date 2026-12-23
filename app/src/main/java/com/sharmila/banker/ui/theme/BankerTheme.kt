package com.sharmila.banker.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Legacy exported constants kept for compatibility
val BankerNavy = Color(0xFF0F2A4A)
val BankerEmerald = Color(0xFF10B981)
val BankerGold = Color(0xFFF59E0B)
val BankerSurface = Color(0xFF060913)
val BankerCardBg = Color(0xFF0E1422)
val BankerDanger = Color(0xFFF43F5E)

@Immutable
data class BankerColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val sunk: Color,
    val border: Color,
    val accent: Color,
    val emerald: Color,
    val gold: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val navBg: Color
)

// Unslopped Obsidian Dark Palette (70% neutral obsidian, 20% slate surfaces, 10% purposeful accents)
val OpalDarkPalette = BankerColors(
    isDark = true,
    bg = Color(0xFF060913),
    surface = Color(0xFF0E1422),
    surfaceElevated = Color(0xFF151E30),
    sunk = Color(0xFF090E1A),
    border = Color(0xFF1E293B),
    accent = Color(0xFF38BDF8),
    emerald = Color(0xFF10B981),
    gold = Color(0xFFF59E0B),
    danger = Color(0xFFF43F5E),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    navBg = Color(0xFF101829)
)

// Crisp Daylight Palette (1-tap Light/Dark toggle)
val OpalLightPalette = BankerColors(
    isDark = false,
    bg = Color(0xFFF5F7FA),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF8FAFC),
    sunk = Color(0xFFEBF0F6),
    border = Color(0xFFE2E8F0),
    accent = Color(0xFF0F2A4A),
    emerald = Color(0xFF059669),
    gold = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF64748B),
    navBg = Color(0xFFFFFFFF)
)

val LocalBankerColors = staticCompositionLocalOf { OpalDarkPalette }

private val BankerTypography = Typography(
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

@Composable
fun BankerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) OpalDarkPalette else OpalLightPalette
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color(0xFF060913),
            secondary = palette.emerald,
            onSecondary = Color(0xFF060913),
            tertiary = palette.gold,
            background = palette.bg,
            surface = palette.surface,
            surfaceVariant = palette.surfaceElevated,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.emerald,
            onSecondary = Color.White,
            tertiary = palette.gold,
            background = palette.bg,
            surface = palette.surface,
            surfaceVariant = palette.sunk,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalBankerColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = BankerTypography,
            content = content
        )
    }
}
