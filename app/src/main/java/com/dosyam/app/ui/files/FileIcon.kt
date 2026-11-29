package com.dosyam.app.ui.files

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import coil3.compose.SubcomposeAsyncImage
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.model.FileKind
import com.dosyam.app.ui.theme.DosyamColors

fun kindIcon(kind: FileKind): ImageVector = when (kind) {
    FileKind.FOLDER -> Icons.Rounded.Folder
    FileKind.IMAGE -> Icons.Rounded.Image
    FileKind.VIDEO -> Icons.Rounded.Movie
    FileKind.AUDIO -> Icons.Rounded.MusicNote
    FileKind.PDF -> Icons.Rounded.PictureAsPdf
    FileKind.DOCUMENT -> Icons.Rounded.Description
    FileKind.ARCHIVE -> Icons.Rounded.FolderZip
    FileKind.APK -> Icons.Rounded.Android
    FileKind.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
}

/** Tür ikonu (türün renginde). */
@Composable
fun KindIcon(kind: FileKind, modifier: Modifier = Modifier) {
    Icon(kindIcon(kind), null, modifier, tint = DosyamColors.categoryColor(kind))
}

/** Resim/video/PDF'te küçük resim, belgelerde renkli tür etiketi, diğerlerinde tür ikonu. [iconModifier] ikonun boyutunu belirler. */
@Composable
fun FileThumbnail(item: FileItem, modifier: Modifier = Modifier, iconModifier: Modifier = Modifier) {
    if (item.kind == FileKind.IMAGE || item.kind == FileKind.VIDEO) {
        SubcomposeAsyncImage(
            model = if (item.kind == FileKind.VIDEO) VideoThumb(item.file) else item.file,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = modifier,
            loading = { Box(Modifier.fillMaxSize(), Alignment.Center) { KindIcon(item.kind, iconModifier) } },
            error = { Box(Modifier.fillMaxSize(), Alignment.Center) { KindIcon(item.kind, iconModifier) } },
        )
    } else if (item.kind == FileKind.PDF) {
        SubcomposeAsyncImage(
            model = PdfThumb(item.file),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = modifier,
            loading = { Box(Modifier.fillMaxSize(), Alignment.Center) { DocBadge(item.extension, iconModifier) } },
            error = { Box(Modifier.fillMaxSize(), Alignment.Center) { DocBadge(item.extension, iconModifier) } },
        )
    } else if (item.kind == FileKind.DOCUMENT) {
        Box(modifier, Alignment.Center) { DocBadge(item.extension, iconModifier) }
    } else {
        Box(modifier, Alignment.Center) { KindIcon(item.kind, iconModifier) }
    }
}
