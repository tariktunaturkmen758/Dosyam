package com.dosyam.app.launcher

import android.app.PendingIntent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.dosyam.app.R
import com.dosyam.app.core.util.formatSize

/** Hızlı ayarlar kutucuğu: dahili depolamadaki boş alanı gösterir, dokununca depolama temizliğini açar. */
class StorageTile : TileService() {
    override fun onStartListening() {
        val tile = qsTile ?: return
        tile.label = getString(R.string.kutucuk_ad)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_dosyam)
        tile.subtitle = runCatching {
            getString(R.string.bos_alan, formatSize(StatFs(Environment.getExternalStorageDirectory().path).availableBytes))
        }.getOrNull()
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        val intent = Entry.intent(this, Entry.STORAGE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") // Android 13 ve öncesinde tek yol
            startActivityAndCollapse(intent)
        }
    }
}
