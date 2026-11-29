package com.dosyam.app.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.dosyam.app.core.storage.friendlyPath
import com.dosyam.app.core.storage.storageVolumes

/** Yolu okunur hale getiren işlev: "/storage/emulated/0/DCIM" → "Dahili depolama › DCIM". */
@Composable
fun rememberPathLabel(): (String) -> String {
    val context = LocalContext.current
    val roots = remember { storageVolumes(context).map { it.root.path to it.label } }
    return remember(roots) { { path -> friendlyPath(path, roots) } }
}
