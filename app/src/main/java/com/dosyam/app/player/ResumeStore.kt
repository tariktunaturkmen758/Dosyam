package com.dosyam.app.player

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.positions by preferencesDataStore(name = "konumlar")

/**
 * Videoların kaldığı yer. Anahtar dosya yolu ya da (yolu bilinmeyen dış içerikte) URI'dir.
 * Her anahtar için "p:" konum ve "d:" süre saklanır.
 */
class ResumeStore(private val context: Context) {
    private fun pos(key: String) = longPreferencesKey("p:$key")
    private fun dur(key: String) = longPreferencesKey("d:$key")

    suspend fun get(key: String): Long? = context.positions.data.first()[pos(key)]

    suspend fun put(key: String, positionMs: Long, durationMs: Long) {
        context.positions.edit {
            it[pos(key)] = positionMs
            it[dur(key)] = durationMs
        }
    }

    suspend fun clear(key: String) {
        context.positions.edit {
            it.remove(pos(key))
            it.remove(dur(key))
        }
    }

    /** Yol → izlenme oranı (0..1). Liste hücrelerindeki ilerleme çubuğu için. */
    fun progressFlow(): Flow<Map<String, Float>> = context.positions.data.map { prefs ->
        val all = prefs.asMap()
        all.keys.filter { it.name.startsWith("p:") }.mapNotNull { k ->
            val key = k.name.removePrefix("p:")
            val p = all[k] as? Long ?: return@mapNotNull null
            val d = all[dur(key)] as? Long ?: return@mapNotNull null
            if (d <= 0) null else key to (p.toFloat() / d).coerceIn(0f, 1f)
        }.toMap()
    }
}
