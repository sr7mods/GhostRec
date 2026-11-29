package com.ghostcam.rec.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.ghostcam.rec.data.AppThemeMode

data class GlassTokens(
    val isDark: Boolean,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassBorderStart: Color,
    val glassBorderEnd: Color,
    val pillGlow: Color,
    val liveCrimson: Color,
    val emeraldLive: Color,
    val amberAdvisory: Color
)

val LocalGlassTokens = staticCompositionLocalOf {
    GlassTokens(
        isDark = true,
        glassFillTop = Color(0x381E293B),
        glassFillBottom = Color(0x260F172A),
        glassBorderStart = Color(0x48FFFFFF),
        glassBorderEnd = Color(0x12FFFFFF),
        pillGlow = CyanPulse,
        liveCrimson = CrimsonLive,
        emeraldLive = EmeraldLink,
        amberAdvisory = AmberAdvisory
    )
}

private val GhostDarkColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = ObsidianVoid,
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = VioletAurora,
    onSecondary = ObsidianVoid,
    secondaryContainer = Color(0xFF312E81),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = EmeraldLink,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = InkMutedLight,
    outline = Color(0x38FFFFFF),
    error = CrimsonLive,
    onError = Color.White
)

private val GhostLightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = VioletDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = FrostMist,
    onBackground = InkDark,
    surface = FrostSurface,
    onSurface = InkDark,
    surfaceVariant = FrostElevated,
    onSurfaceVariant = InkMutedDark,
    outline = Color(0x2E0F172A),
    error = Color(0xFFE11D48),
    onError = Color.White
)

@Composable
fun GhostRecTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> GhostDarkColorScheme
        else -> GhostLightColorScheme
    }

    val glassTokens = if (darkTheme) {
        GlassTokens(
            isDark = true,
            glassFillTop = Color(0x4D18233A),
            glassFillBottom = Color(0x330B101D),
            glassBorderStart = Color(0x45FFFFFF),
            glassBorderEnd = Color(0x10FFFFFF),
            pillGlow = colorScheme.primary,
            liveCrimson = CrimsonLive,
            emeraldLive = EmeraldLink,
            amberAdvisory = AmberAdvisory
        )
    } else {
        GlassTokens(
            isDark = false,
            glassFillTop = Color(0xCCFFFFFF),
            glassFillBottom = Color(0x99EBF2FA),
            glassBorderStart = Color(0xFFFFFFFF),
            glassBorderEnd = Color(0x4D94A3B8),
            pillGlow = colorScheme.primary,
            liveCrimson = Color(0xFFE11D48),
            emeraldLive = Color(0xFF059669),
            amberAdvisory = Color(0xFFD97706)
        )
    }

    CompositionLocalProvider(LocalGlassTokens provides glassTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GhostRecTypography,
            content = content
        )
    }
}
