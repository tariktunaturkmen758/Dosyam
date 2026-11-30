package com.dosyam.app.docs

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Metin dosyası: eş aralıklı, seçilebilir; kırpıldıysa üstte uyarı. Satırlar tembel listede ([splitForDisplay]),
 * böylece 5 MB'lık bir log da yalnız ekrandaki satırlar kadar iş çıkarır.
 */
@Composable
fun TextViewer(lines: List<String>, truncated: Boolean, modifier: Modifier = Modifier) {
    SelectionContainer(modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
            if (truncated) {
                item {
                    Text(str(R.string.text_truncated), color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 12.dp))
                }
            }
            items(lines) { line -> Text(line, fontFamily = FontFamily.Monospace, fontSize = 13.sp) }
        }
    }
}
