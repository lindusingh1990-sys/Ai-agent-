package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.local.AccentPalette

val ObsidianBg = Color(0xFF0B1020)
val ObsidianSurface = Color(0xFF131A2E)
val ObsidianSurfaceHigh = Color(0xFF1B243E)
val ObsidianCard = Color(0xFF161E34)
val ObsidianOutline = Color(0xFF283558)
val ObsidianInk = Color(0xFFF2F5FF)
val ObsidianInkMuted = Color(0xFF9AA6C7)

val CloudBg = Color(0xFFF4F7FC)
val CloudSurface = Color(0xFFFFFFFF)
val CloudSurfaceHigh = Color(0xFFEAF0FA)
val CloudOutline = Color(0xFFD2DCEB)
val CloudInk = Color(0xFF10182C)
val CloudInkMuted = Color(0xFF566586)

val SafetyAmber = Color(0xFFFFB84D)
val SuccessEmerald = Color(0xFF34D399)
val AlertCoral = Color(0xFFFB7185)
val TelegramBlue = Color(0xFF29A9EB)
val WhatsAppGreen = Color(0xFF25D366)

data class AccentColors(
    val primary: Color,
    val primaryContainerDark: Color,
    val primaryContainerLight: Color,
    val secondary: Color,
    val glow: Color
)

fun AccentPalette.colors(): AccentColors = when (this) {
    AccentPalette.ELECTRIC_CYAN -> AccentColors(
        primary = Color(0xFF38BDF8),
        primaryContainerDark = Color(0xFF0C3B55),
        primaryContainerLight = Color(0xFFDDF3FE),
        secondary = Color(0xFFFBBF24),
        glow = Color(0xFF00E5FF)
    )
    AccentPalette.DUCK_GOLD -> AccentColors(
        primary = Color(0xFFFBBF24),
        primaryContainerDark = Color(0xFF4F380A),
        primaryContainerLight = Color(0xFFFEF3C7),
        secondary = Color(0xFF38BDF8),
        glow = Color(0xFFFFD166)
    )
    AccentPalette.MINT_PULSE -> AccentColors(
        primary = Color(0xFF34D399),
        primaryContainerDark = Color(0xFF0C4030),
        primaryContainerLight = Color(0xFFD1FAE5),
        secondary = Color(0xFF38BDF8),
        glow = Color(0xFF2EF2B2)
    )
    AccentPalette.CORAL_GLOW -> AccentColors(
        primary = Color(0xFFFB7185),
        primaryContainerDark = Color(0xFF4E1B29),
        primaryContainerLight = Color(0xFFFFE4E6),
        secondary = Color(0xFFFBBF24),
        glow = Color(0xFFFF8FA3)
    )
    AccentPalette.VIOLET_SPARK -> AccentColors(
        primary = Color(0xFFA78BFA),
        primaryContainerDark = Color(0xFF2F2359),
        primaryContainerLight = Color(0xFFEDE9FE),
        secondary = Color(0xFF38BDF8),
        glow = Color(0xFFC4B5FD)
    )
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF38BDF8)): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        val value = clean.toLong(16)
        if (clean.length == 6) Color(0xFF000000L or value)
        else Color(value)
    } catch (_: Exception) {
        fallback
    }
}
