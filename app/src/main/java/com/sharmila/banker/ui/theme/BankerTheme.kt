package com.sharmila.banker.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Legacy exported constants kept for compatibility
val BankerNavy = Color(0xFF0F2A4A)
val BankerEmerald = Color(0xFF10B981)
val BankerGold = Color(0xFFF59E0B)
val BankerSurface = Color(0xFF030611)
val BankerCardBg = Color(0xFF0C1222)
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

// Opal-inspired Obsidian Dark Palette (21ar/open-ui guides/apps/opal-13dc0b64)
val OpalDarkPalette = BankerColors(
    isDark = true,
    bg = Color(0xFF030611),
    surface = Color(0xFF0B1120),
    surfaceElevated = Color(0xFF131C31),
    sunk = Color(0xFF060B18),
    border = Color(0xFF233252),
    accent = Color(0xFF38BDF8),
    emerald = Color(0xFF10B981),
    gold = Color(0xFFF59E0B),
    danger = Color(0xFFF43F5E),
    textPrimary = Color(0xFFF6F6FB),
    textSecondary = Color(0xFF94A3B8),
    navBg = Color(0xFF0E1629)
)

// Crisp Daylight Palette (1-tap One Year toggle)
val OpalLightPalette = BankerColors(
    isDark = false,
    bg = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF8FAFC),
    sunk = Color(0xFFE9EEF6),
    border = Color(0xFFD5DFEC),
    accent = Color(0xFF0F2A4A),
    emerald = Color(0xFF0E9F6E),
    gold = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF64748B),
    navBg = Color(0xFFFFFFFF)
)

val LocalBankerColors = staticCompositionLocalOf { OpalDarkPalette }

@Composable
fun BankerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val target = if (darkTheme) OpalDarkPalette else OpalLightPalette
    val animSpec = tween<Color>(durationMillis = 320)

    val bg by animateColorAsState(target.bg, animSpec, label = "theme_bg")
    val surface by animateColorAsState(target.surface, animSpec, label = "theme_surface")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, animSpec, label = "theme_elevated")
    val sunk by animateColorAsState(target.sunk, animSpec, label = "theme_sunk")
    val border by animateColorAsState(target.border, animSpec, label = "theme_border")
    val accent by animateColorAsState(target.accent, animSpec, label = "theme_accent")
    val emerald by animateColorAsState(target.emerald, animSpec, label = "theme_emerald")
    val gold by animateColorAsState(target.gold, animSpec, label = "theme_gold")
    val danger by animateColorAsState(target.danger, animSpec, label = "theme_danger")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "theme_text_p")
    val textSecondary by animateColorAsState(target.textSecondary, animSpec, label = "theme_text_s")
    val navBg by animateColorAsState(target.navBg, animSpec, label = "theme_nav")

    val animatedPalette = BankerColors(
        isDark = darkTheme,
        bg = bg,
        surface = surface,
        surfaceElevated = surfaceElevated,
        sunk = sunk,
        border = border,
        accent = accent,
        emerald = emerald,
        gold = gold,
        danger = danger,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        navBg = navBg
    )

    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF030611),
            secondary = emerald,
            onSecondary = Color(0xFF030611),
            tertiary = gold,
            background = bg,
            surface = surface,
            surfaceVariant = surfaceElevated,
            onBackground = textPrimary,
            onSurface = textPrimary,
            onSurfaceVariant = textSecondary,
            outline = border,
            error = danger
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = emerald,
            onSecondary = Color.White,
            tertiary = gold,
            background = bg,
            surface = surface,
            surfaceVariant = sunk,
            onBackground = textPrimary,
            onSurface = textPrimary,
            onSurfaceVariant = textSecondary,
            outline = border,
            error = danger
        )
    }

    CompositionLocalProvider(LocalBankerColors provides animatedPalette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
