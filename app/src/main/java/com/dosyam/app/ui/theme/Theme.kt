package com.dosyam.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.settings.Accent
import com.dosyam.app.core.settings.ThemeMode
import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

/** Telefonun ayarlar uygulamasındaki gibi yumuşak köşeler; gruplar [large] (18dp). */
val DosyamShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun DosyamTheme(themeMode: ThemeMode = ThemeMode.DARK, accent: Accent = Accent.BLUE, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = withAccent(if (dark) DarkColors else LightColors, dark, accent, LocalContext.current)
    MaterialTheme(colorScheme = colors, typography = DosyamTypography, shapes = DosyamShapes) {
        // Surface dışındaki metinler de temanın yazı rengini alsın (aksi halde siyah zeminde siyah yazı).
        CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
    }
}

/**
 * Yalnız vurgu ailesi (primary ve kabı) değişir; zeminler Dosyam'ın nötr gri/siyahı kalır.
 * Duvar kâğıdı rengi Android 12+'da; daha eskide mavi.
 */
private fun withAccent(base: ColorScheme, dark: Boolean, accent: Accent, context: Context): ColorScheme {
    if (accent == Accent.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val d = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        return base.copy(primary = d.primary, onPrimary = d.onPrimary, primaryContainer = d.primaryContainer, onPrimaryContainer = d.onPrimaryContainer)
    }
    val p = Color(accent.argb ?: Accent.BLUE.argb!!)
    return base.copy(
        primary = p,
        onPrimary = Color.White,
        primaryContainer = lerp(p, if (dark) Color.Black else Color.White, if (dark) 0.6f else 0.82f),
        onPrimaryContainer = lerp(p, if (dark) Color.White else Color.Black, 0.7f),
    )
}
