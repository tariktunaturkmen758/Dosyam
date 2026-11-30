package com.dosyam.app.ui.nav

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dosyam.app.ui.theme.Hairline

/** Alt çubuğun yüksekliği (sistem gezinme çubuğu hariç). */
val BottomBarSpace = 72.dp

/** Liste içerikleri için alt boşluk: alt çubuk + sistem gezinme çubuğu. */
@Composable
fun bottomContentPadding(): Dp = BottomBarSpace + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** [labelRes]: ad her çizimde okunur (dil değişince güncel kalsın diye metin saklanmaz). */
private data class Tab(val screen: Screen, val labelRes: Int, val icon: ImageVector) {
    val label: String get() = str(labelRes)
}

private val tabs = listOf(
    Tab(Screen.Home, R.string.nav_home, Icons.Rounded.Home),
    Tab(Screen.Browse(), R.string.nav_browse, Icons.Rounded.Folder),
    Tab(Screen.Search, R.string.ks_ara, Icons.Rounded.Search),
)

/** Düz alt çubuk: üstte ince çizgi, etkin sekme mavi; sistem gezinme çubuğunun altına kadar uzanır. */
@Composable
fun NavBar(currentTab: Screen, onSelect: (Screen) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Hairline()
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            for (tab in tabs) {
                val selected = tab.screen == currentTab
                val color by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, label = "tab",
                )
                Column(
                    Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, null) { onSelect(tab.screen) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(tab.icon, tab.label, Modifier.size(24.dp), tint = color)
                    Text(tab.label, style = MaterialTheme.typography.labelMedium, color = color)
                }
            }
        }
    }
}
