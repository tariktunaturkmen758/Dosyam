package com.dosyam.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Telefonun kendi yazı tipi (Xiaomi'de MiSans); başlıklar kalın. */
private val base = Typography()

val DosyamTypography = Typography(
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Medium),
)

/** Boyut, tarih, süre ve yol gibi ayrıntılar: aynı yazı tipi, eş genişlikli rakamlar (sayılar alt alta kaymasın). */
object MetaText {
    val small = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum")
    val body = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum")
    val large = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, fontFeatureSettings = "tnum")
}
