package com.sharmila.banker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BankerNavy = Color(0xFF0F2A4A)
val BankerEmerald = Color(0xFF0E9F6E)
val BankerGold = Color(0xFFD97706)
val BankerSurface = Color(0xFFF6F8FB)
val BankerCardBg = Color(0xFFFFFFFF)
val BankerDanger = Color(0xFFDC2626)

private val BankerColorScheme = lightColorScheme(
    primary = BankerNavy,
    onPrimary = Color.White,
    secondary = BankerEmerald,
    onSecondary = Color.White,
    tertiary = BankerGold,
    background = BankerSurface,
    surface = BankerCardBg,
    onBackground = Color(0xFF111827),
    onSurface = Color(0xFF1F2937),
    error = BankerDanger
)

@Composable
fun BankerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BankerColorScheme,
        content = content
    )
}
