package com.dosyam.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.dosyam.app.core.model.FileKind

/*
 * Dosyam paleti: telefonun kendi uygulamaları gibi. Açık temada gri zemin üstünde beyaz gruplar,
 * koyu temada siyah zemin üstünde koyu gri gruplar; tek vurgu rengi mavi.
 * Gruplar surfaceContainerLow rengindedir.
 */

private val Blue = Color(0xFF2F7BF6)

val LightColors = lightColorScheme(
    background = Color(0xFFF2F3F7),
    onBackground = Color(0xFF17191D),
    surface = Color(0xFFF2F3F7),
    onSurface = Color(0xFF17191D),
    surfaceVariant = Color(0xFFE8EAEE),
    onSurfaceVariant = Color(0xFF71757D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE8EAEE),
    surfaceContainerHighest = Color(0xFFE1E4E9),
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FE),
    onPrimaryContainer = Color(0xFF0B2F6B),
    secondary = Color(0xFF5A6475),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E7EE),
    onSecondaryContainer = Color(0xFF1E2530),
    tertiary = Color(0xFF16A3B8),
    onTertiary = Color.White,
    outline = Color(0xFFC3C7CE),
    outlineVariant = Color(0xFFECEEF2),
    error = Color(0xFFE5383B),
    onError = Color.White,
    errorContainer = Color(0xFFFFE1E1),
    onErrorContainer = Color(0xFF5C0A0C),
)

val DarkColors = darkColorScheme(
    background = Color(0xFF000000),
    onBackground = Color(0xFFF1F2F4),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF1F2F4),
    surfaceVariant = Color(0xFF26282C),
    onSurfaceVariant = Color(0xFF8E929A),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF1B1C1F),
    surfaceContainer = Color(0xFF1B1C1F),
    surfaceContainerHigh = Color(0xFF26282C),
    surfaceContainerHighest = Color(0xFF303237),
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1A3463),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFA9B3C4),
    onSecondary = Color(0xFF14181F),
    secondaryContainer = Color(0xFF2B313B),
    onSecondaryContainer = Color(0xFFDDE3EE),
    tertiary = Color(0xFF4CC3D4),
    onTertiary = Color(0xFF00242A),
    outline = Color(0xFF4A4D53),
    outlineVariant = Color(0xFF2A2C30),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF240000),
    errorContainer = Color(0xFF3B1214),
    onErrorContainer = Color(0xFFFFD6D4),
    inverseSurface = Color(0xFFF1F2F4),
    inverseOnSurface = Color(0xFF1B1C1F),
    scrim = Color(0xFF000000),
)

object DosyamColors {
    /** Vurgu dolgusu (seçilen vurgu rengi, iki temada da aynı) ve üzerindeki yazı. */
    val accentFill: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() =
        androidx.compose.material3.MaterialTheme.colorScheme.primary
    val onAccentFill: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() =
        androidx.compose.material3.MaterialTheme.colorScheme.onPrimary

    fun categoryColor(kind: FileKind): Color = when (kind) {
        FileKind.IMAGE -> Color(0xFF20B486)
        FileKind.VIDEO -> Color(0xFFF04E5E)
        FileKind.AUDIO -> Color(0xFFF7A325)
        FileKind.DOCUMENT -> Color(0xFF3A86FF)
        FileKind.PDF -> Color(0xFFE5487F)
        FileKind.ARCHIVE -> Color(0xFF8B6CF6)
        FileKind.APK -> Color(0xFF3DBB5A)
        FileKind.FOLDER -> Color(0xFFF5B83D)
        FileKind.OTHER -> Color(0xFF8E939C)
    }
}
