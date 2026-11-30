package com.dosyam.app.ui.search

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.foundation.lazy.itemsIndexed
import com.dosyam.app.ui.theme.groupSlice
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosyam.app.AppContainer
import com.dosyam.app.core.model.Category
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.settings.ViewMode
import com.dosyam.app.core.storage.CategoryOrder
import com.dosyam.app.ui.files.FileCell
import com.dosyam.app.ui.files.kindIcon
import com.dosyam.app.ui.nav.Screen
import com.dosyam.app.ui.nav.bottomContentPadding
import com.dosyam.app.ui.theme.DosyamColors
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch

data class SearchUiState(val query: String = "", val category: Category? = null, val results: List<FileItem>? = null)

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SearchViewModel(private val c: AppContainer) : ViewModel() {
    private val query = MutableStateFlow("")
    private val category = MutableStateFlow<Category?>(null)
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(query.debounce(300), category) { q, cat -> q to cat }
                .mapLatest { (q, cat) -> Triple(q, cat, if (q.isBlank() && cat == null) null else c.mediaIndex.search(q, cat)) }
                .collect { (q, cat, r) -> _state.value = SearchUiState(q, cat, r) }
        }
    }

    fun setQuery(q: String) {
        query.value = q
        _state.value = _state.value.copy(query = q)
    }

    fun toggleCategory(cat: Category) {
        category.value = if (category.value == cat) null else cat
        _state.value = _state.value.copy(category = category.value)
    }
}

@Composable
fun SearchScreen(
    vm: SearchViewModel,
    container: AppContainer,
    navigate: (Screen) -> Unit,
    openFile: (FileItem, List<FileItem>) -> Unit,
) {
    val s by vm.state.collectAsState()
    val pathLabel = com.dosyam.app.ui.files.rememberPathLabel()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(14.dp))
            Box(Modifier.weight(1f)) {
                if (s.query.isEmpty()) Text(str(R.string.search_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                BasicTextField(
                    value = s.query,
                    onValueChange = vm::setQuery,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (s.query.isNotEmpty()) {
                IconButton(onClick = { vm.setQuery("") }, modifier = Modifier.size(24.dp)) { Icon(Icons.Rounded.Close, str(R.string.clear)) }
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CategoryOrder) { cat ->
                val selected = s.category == cat
                Row(
                    Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(if (selected) DosyamColors.accentFill else Color.Transparent)
                        .border(1.dp, if (selected) DosyamColors.accentFill else MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                        .clickable { vm.toggleCategory(cat) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    com.dosyam.app.ui.theme.Swatch(DosyamColors.categoryColor(cat.kind))
                    Spacer(Modifier.width(8.dp))
                    Text(cat.label, style = MaterialTheme.typography.titleSmall, color = if (selected) DosyamColors.onAccentFill else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Spacer(Modifier.size(8.dp))
        val results = s.results
        when {
            results == null -> Unit
            results.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(str(R.string.no_results), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(contentPadding = PaddingValues(bottom = bottomContentPadding())) {
                itemsIndexed(results, key = { _, it -> it.file.path }) { i, item ->
                    var menu by remember { mutableStateOf(false) }
                    Box(Modifier.groupSlice(i, results.size)) {
                        FileCell(
                            item, ViewMode.LIST, false,
                            onClick = { if (item.isDirectory) navigate(Screen.Browse(item.file)) else openFile(item, results) },
                            onLongClick = { menu = true },
                            subtitle = pathLabel(item.file.parent ?: ""),
                        )
                        DropdownMenu(menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(str(R.string.open_location)) }, onClick = {
                                menu = false
                                item.file.parentFile?.let { navigate(Screen.Browse(it)) }
                            })
                            if (!item.isDirectory) {
                                DropdownMenuItem(text = { Text(str(R.string.share)) }, onClick = { menu = false; container.opener.share(listOf(item.file)) })
                                DropdownMenuItem(text = { Text(str(R.string.open_with)) }, onClick = { menu = false; container.opener.openWith(item.file) })
                            }
                        }
                    }
                }
            }
        }
    }
}

