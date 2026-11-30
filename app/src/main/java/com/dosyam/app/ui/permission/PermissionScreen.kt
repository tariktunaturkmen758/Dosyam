package com.dosyam.app.ui.permission

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.dosyam.app.R
import com.dosyam.app.core.settings.AppIcon
import kotlinx.coroutines.launch

/**
 * İlk açılış: uygulamayı kısaca tanıtır, son sayfada "Tüm dosyalara erişim" iznini neden istediğini söyleyip ister.
 * İzin verilmişse hiç görünmez (eski kullanıcılar da görmez).
 */
@Composable
fun PermissionScreen(onGrant: () -> Unit) {
    val pages = 3
    val pager = rememberPagerState { pages }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(
                Modifier.fillMaxSize().padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (page) {
                    0 -> Welcome()
                    1 -> Features()
                    else -> Access()
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(pages) { i ->
                    val on = i == pager.currentPage
                    Box(Modifier.size(if (on) 10.dp else 8.dp).clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline))
                }
            }
            if (pager.currentPage < pages - 1) {
                TextButton(onClick = { scope.launch { pager.animateScrollToPage(pages - 1) } }) { Text(stringResource(R.string.tanitim_atla)) }
                Spacer(Modifier.width(8.dp))
                Button(shape = MaterialTheme.shapes.small, onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                    Text(stringResource(R.string.tanitim_ileri))
                }
            } else {
                Button(shape = MaterialTheme.shapes.small, onClick = onGrant) { Text(stringResource(R.string.izin_ver)) }
            }
        }
    }
}

@Composable
private fun Welcome() {
    val context = LocalContext.current
    val icon = remember {
        ContextCompat.getDrawable(context, AppIcon.current(context).iconRes)?.toBitmap(288, 288)?.asImageBitmap()
    }
    if (icon != null) Image(icon, null, Modifier.size(112.dp).clip(RoundedCornerShape(28.dp)))
    Text(stringResource(R.string.tanitim_hosgeldin), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text(
        stringResource(R.string.tanitim_hosgeldin_metin),
        style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Features() {
    Text(stringResource(R.string.tanitim_neler), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Feature(Icons.Rounded.CleaningServices, R.string.tanitim_temizlik, R.string.tanitim_temizlik_metin)
        Feature(Icons.Rounded.Lock, R.string.tanitim_kasa, R.string.tanitim_kasa_metin)
        Feature(Icons.Rounded.PlayCircle, R.string.tanitim_oynatici, R.string.tanitim_oynatici_metin)
        Feature(Icons.Rounded.PictureAsPdf, R.string.tanitim_pdf, R.string.tanitim_pdf_metin)
    }
}

@Composable
private fun Feature(icon: ImageVector, title: Int, text: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(16.dp))
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Access() {
    Box(Modifier.size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
    }
    Text(stringResource(R.string.tanitim_izin), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text(
        stringResource(R.string.tanitim_izin_metin),
        style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
