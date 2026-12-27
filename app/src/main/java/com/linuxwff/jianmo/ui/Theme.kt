package com.linuxwff.jianmo.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.linuxwff.jianmo.R
import androidx.core.view.WindowCompat

data class AppColors(
    val bg: Color,
    val paper: Color,
    val card: Color,
    val ink: Color,
    val secondary: Color,
    val accent: Color,
    val border: Color,
    val chip: Color,
    val divider: Color,
    val accentSoft: Color,
)

val LightColors = AppColors(
    bg = Color(0xFFF2F2F7),
    paper = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF111111),
    secondary = Color(0xFF8E8E93),
    accent = Color(0xFF0A84FF),
    border = Color(0xFFD1D1D6),
    chip = Color(0xFFECECF0),
    divider = Color(0xFFE5E5EA),
    accentSoft = Color(0x1A0A84FF),
)

val DarkColors = AppColors(
    bg = Color(0xFF000000),
    paper = Color(0xFF101011),
    card = Color(0xFF1C1C1E),
    ink = Color(0xFFF2F2F7),
    secondary = Color(0xFF98989F),
    accent = Color(0xFF0A84FF),
    border = Color(0xFF3A3A3C),
    chip = Color(0xFF2C2C2E),
    divider = Color(0xFF38383A),
    accentSoft = Color(0x330A84FF),
)

val LocalAppColors = staticCompositionLocalOf { LightColors }

@Composable
fun JianMoTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.accent,
            background = colors.bg,
            surface = colors.card,
            onBackground = colors.ink,
            onSurface = colors.ink,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            background = colors.bg,
            surface = colors.card,
            onBackground = colors.ink,
            onSurface = colors.ink,
        )
    }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

val EditorFontFamily = FontFamily(
    Font(R.font.lxgw_wenkai_lite, weight = androidx.compose.ui.text.font.FontWeight.Normal),
)

fun editorFontFamily(mode: String): FontFamily = when (mode) {
    "system" -> FontFamily.Default
    "mono" -> FontFamily.Monospace
    else -> EditorFontFamily
}

fun paperBackground(colors: AppColors, style: String): Color {
    val dark = colors.paper == DarkColors.paper
    return when (style) {
        "warm" -> if (dark) Color(0xFF1F1A12) else Color(0xFFFBF5E9)
        "green" -> if (dark) Color(0xFF121B14) else Color(0xFFEAF4E4)
        "gray" -> if (dark) Color(0xFF161618) else Color(0xFFECECF0)
        else -> colors.paper
    }
}
