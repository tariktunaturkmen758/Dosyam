package com.dosyam.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.settings.ThemeMode

/** Telefonun ayarlar uygulamasındaki gibi yumuşak köşeler; gruplar [large] (18dp). */
val DosyamShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun DosyamTheme(themeMode: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, typography = DosyamTypography, shapes = DosyamShapes) {
        // Surface dışındaki metinler de temanın yazı rengini alsın (aksi halde siyah zeminde siyah yazı).
        CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
    }
}
