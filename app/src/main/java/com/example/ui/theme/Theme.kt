package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.AccentPalette
import com.example.data.local.ThemeMode

@Immutable
data class AmkhExtraColors(
    val isDark: Boolean,
    val glow: Color,
    val accentSecondary: Color,
    val cardBorder: Color,
    val safetyAmber: Color = SafetyAmber,
    val success: Color = SuccessEmerald,
    val telegram: Color = TelegramBlue,
    val whatsApp: Color = WhatsAppGreen
)

val LocalAmkhColors = staticCompositionLocalOf {
    AmkhExtraColors(
        isDark = true,
        glow = Color(0xFF00E5FF),
        accentSecondary = Color(0xFFFBBF24),
        cardBorder = ObsidianOutline
    )
}

private val AmkhShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun AmkhTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPalette: AccentPalette = AccentPalette.ELECTRIC_CYAN,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val accent = accentPalette.colors()

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent.primary,
            onPrimary = ObsidianBg,
            primaryContainer = accent.primaryContainerDark,
            onPrimaryContainer = accent.primary,
            secondary = accent.secondary,
            onSecondary = ObsidianBg,
            secondaryContainer = ObsidianSurfaceHigh,
            onSecondaryContainer = ObsidianInk,
            tertiary = SuccessEmerald,
            background = ObsidianBg,
            onBackground = ObsidianInk,
            surface = ObsidianSurface,
            onSurface = ObsidianInk,
            surfaceVariant = ObsidianSurfaceHigh,
            onSurfaceVariant = ObsidianInkMuted,
            outline = ObsidianOutline,
            outlineVariant = ObsidianOutline.copy(alpha = 0.6f),
            error = AlertCoral,
            onError = ObsidianBg
        )
    } else {
        lightColorScheme(
            primary = accent.primary,
            onPrimary = CloudSurface,
            primaryContainer = accent.primaryContainerLight,
            onPrimaryContainer = CloudInk,
            secondary = accent.secondary,
            onSecondary = CloudInk,
            secondaryContainer = CloudSurfaceHigh,
            onSecondaryContainer = CloudInk,
            tertiary = SuccessEmerald,
            background = CloudBg,
            onBackground = CloudInk,
            surface = CloudSurface,
            onSurface = CloudInk,
            surfaceVariant = CloudSurfaceHigh,
            onSurfaceVariant = CloudInkMuted,
            outline = CloudOutline,
            outlineVariant = CloudOutline.copy(alpha = 0.65f),
            error = AlertCoral,
            onError = CloudSurface
        )
    }

    val extra = AmkhExtraColors(
        isDark = isDark,
        glow = accent.glow,
        accentSecondary = accent.secondary,
        cardBorder = if (isDark) ObsidianOutline else CloudOutline
    )

    CompositionLocalProvider(LocalAmkhColors provides extra) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AmkhTypography,
            shapes = AmkhShapes,
            content = content
        )
    }
}
