package com.dosyam.app.player

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.Util
import androidx.media3.common.MediaItem
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.session.MediaSession
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import com.dosyam.app.DosyamApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/** Oynatılacak bir öğe. [key] devam konumu anahtarıdır (dosya yolu ya da URI). */
data class MediaSpec(val key: String, val uri: Uri, val title: String, val subtitles: List<File> = emptyList())

/** Seçilebilir ses ya da altyazı parçası. */
data class TrackOption(val label: String, val group: Tracks.Group, val trackIndex: Int, val selected: Boolean)

data class PlayerUi(
    val title: String = "",
    val index: Int = 0,
    val count: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
    val error: String? = null,
    /** Kaldığı yerden devam edildiyse gösterilecek bilgi (konum); "Baştan başla" ile geri alınır. */
    val resumedFrom: Long? = null,
    /** Gerçek video en/boy oranı; video boyutu bilinene kadar null. */
    val videoAspect: Float? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val textTracks: List<TrackOption> = emptyList(),
    val subtitlesOff: Boolean = false,
    /** Aynı klasörde olup henüz eklenmemiş altyazı dosyaları ("Dosyadan seç"). */
    val otherSubtitleFiles: List<File> = emptyList(),
) {
    val hasNext: Boolean get() = index < count - 1
    val hasPrevious: Boolean get() = index > 0
}

class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as DosyamApp).container
    private val resume = container.resume
    private var items: List<MediaSpec> = emptyList()
    private var loaded = false

    val player: ExoPlayer = ExoPlayer.Builder(app)
        // Cihaz çözücüsü yoksa FFmpeg (AC3/EAC3/DTS/TrueHD ses) devreye girer.
        .setRenderersFactory(DefaultRenderersFactory(app).setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON))
        .setSeekBackIncrementMs(10_000)
        .setSeekForwardIncrementMs(10_000)
        // Ses odağı: başka bir uygulama çalarken ikisi birden çalmasın; kulaklık çıkınca dursun.
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .build()

    /** PiP ve bildirim alanındaki sistem kontrolleri (oynat/duraklat/sonraki) bu oturumdan gelir. */
    private val session = MediaSession.Builder(app, player).setId("video-${System.nanoTime()}").build()

    private val _ui = MutableStateFlow(PlayerUi())
    val ui: StateFlow<PlayerUi> = _ui.asStateFlow()

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = refresh()
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                _ui.value = _ui.value.copy(error = null, resumedFrom = null)
                refresh()
                offerResume()
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) offerResume()
                if (state == Player.STATE_ENDED) saveNow()
                refresh()
            }
            override fun onPlayerError(error: PlaybackException) {
                _ui.value = _ui.value.copy(error = str(R.string.video_cant_play))
            }
            override fun onTracksChanged(tracks: Tracks) {
                refreshTracks()
                // Görüntü çözülemiyorsa ExoPlayer yalnız sesi çalar ve hata vermez: kullanıcıya söyle.
                if (tracks.containsType(C.TRACK_TYPE_VIDEO) && !tracks.isTypeSupported(C.TRACK_TYPE_VIDEO)) {
                    _ui.value = _ui.value.copy(error = str(R.string.video_format_unsupported))
                }
            }
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    _ui.value = _ui.value.copy(videoAspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height)
                }
            }
        })
        viewModelScope.launch {
            // Ayarlar: liste sonunda ya da her öğe sonunda dur.
            container.settings.settings.collect { s -> player.pauseAtEndOfMediaItems = !s.autoNext }
        }
        viewModelScope.launch {
            var tick = 0
            while (isActive) {
                delay(500)
                refresh()
                if (++tick % 10 == 0 && player.isPlaying) saveNow() // ~5 sn'de bir
            }
        }
    }

    /** Yalnız ilk çağrıda yükler (döndürmede tekrar yüklenmez). */
    fun load(list: List<MediaSpec>, index: Int) {
        if (loaded) return
        replace(list, index)
    }

    /** Yeni bir liste açar (ör. küçük penceredeyken başka video seçildi); öncekinin konumu kaydedilir. */
    fun replace(list: List<MediaSpec>, index: Int) {
        if (list.isEmpty()) return
        if (loaded) saveNow()
        loaded = true
        offered.clear()
        _ui.value = _ui.value.copy(error = null, resumedFrom = null, videoAspect = null)
        items = list
        player.setMediaItems(list.map(::toMediaItem), index.coerceIn(0, list.lastIndex), 0)
        player.prepare()
        player.playWhenReady = true
    }

    private fun toMediaItem(spec: MediaSpec): MediaItem = MediaItem.Builder()
        .setUri(spec.uri)
        .setMediaId(spec.key)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(spec.title).build())
        .setSubtitleConfigurations(
            // Otomatik bulunan ilk altyazı varsayılan olarak açık gelir.
            spec.subtitles.mapIndexed { i, f ->
                MediaItem.SubtitleConfiguration.Builder(utf8SubtitleUri(f))
                    .setMimeType(subtitleMime(f))
                    .setLabel(f.name)
                    .setSelectionFlags(if (i == 0) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            },
        )
        .build()

    private val offered = HashSet<String>()

    /** Öğe hazır olunca bir kez: kayıtlı konum anlamlıysa oraya atla ve bilgi göster. */
    private fun offerResume() {
        val key = player.currentMediaItem?.mediaId ?: return
        val duration = player.duration
        if (duration <= 0 || key in offered) return
        offered += key
        viewModelScope.launch {
            val saved = resume.get(key) ?: return@launch
            if (shouldOfferResume(saved, duration) && player.currentMediaItem?.mediaId == key) {
                player.seekTo(saved)
                _ui.value = _ui.value.copy(resumedFrom = saved)
            }
        }
    }

    fun restartFromBeginning() {
        player.seekTo(0)
        _ui.value = _ui.value.copy(resumedFrom = null)
    }

    fun dismissResumeInfo() {
        _ui.value = _ui.value.copy(resumedFrom = null)
    }

    /** Hata (IDLE) sonrası öğe değişince yeniden hazırlanmalı; yoksa siyah ekranda takılır. */
    private fun ensurePrepared() {
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
    }

    fun pause() = player.pause()

    /** Çalan video dosyası (dosya yolundan açıldıysa; düzenleyici için). */
    fun currentFile(): File? = player.currentMediaItem?.mediaId?.let(::File)?.takeIf { it.isFile && it.canRead() }

    /** Bitmiş videoda ▶ baştan oynatır; hata sonrası yeniden hazırlar. */
    fun togglePlay() {
        ensurePrepared()
        Util.handlePlayPauseButtonAction(player)
    }

    fun next() {
        saveNow()
        player.seekToNextMediaItem()
        ensurePrepared()
        player.play()
    }

    fun previous() {
        saveNow()
        player.seekToPreviousMediaItem()
        ensurePrepared()
        player.play()
    }
    fun seekTo(ms: Long) = player.seekTo(ms.coerceIn(0, player.duration.coerceAtLeast(0)))
    fun seekBy(deltaMs: Long) = seekTo(player.currentPosition + deltaMs)

    fun selectTrack(option: TrackOption) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex))
            .setTrackTypeDisabled(option.group.type, false)
            .build()
    }

    fun setSubtitlesOff(off: Boolean) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, off)
            .build()
        refreshTracks()
    }

    /** Klasördeki başka bir altyazı dosyasını mevcut videoya ekler (konum korunur). */
    fun addSubtitle(file: File) {
        val index = player.currentMediaItemIndex
        val item = player.currentMediaItem ?: return
        val pos = player.currentPosition
        val configs = item.localConfiguration?.subtitleConfigurations.orEmpty() +
            MediaItem.SubtitleConfiguration.Builder(utf8SubtitleUri(file)).setMimeType(subtitleMime(file)).setLabel(file.name)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
        player.replaceMediaItem(index, item.buildUpon().setSubtitleConfigurations(configs).build())
        player.seekTo(index, pos)
        setSubtitlesOff(false)
    }

    /** Media3 BOM'suz altyazıyı UTF-8 sanar: Windows-1254 ise UTF-8'e çevrilmiş kopyası önbellekten verilir. */
    private fun utf8SubtitleUri(file: File): Uri = runCatching {
        if (file.length() > 5L * 1024 * 1024) return Uri.fromFile(file)
        val bytes = file.readBytes()
        val text = decodeSubtitleText(bytes)
        if (text.toByteArray(Charsets.UTF_8).contentEquals(bytes)) return Uri.fromFile(file)
        val out = File(File(getApplication<Application>().cacheDir, "altyazi").apply { mkdirs() }, "${file.path.hashCode()}.${file.extension}")
        out.writeText(text, Charsets.UTF_8)
        Uri.fromFile(out)
    }.getOrDefault(Uri.fromFile(file))

    private fun refreshTracks() {
        val tracks = player.currentTracks
        fun options(type: Int) = tracks.groups.filter { it.type == type }.flatMap { g ->
            (0 until g.length).filter { g.isTrackSupported(it) }.map { i ->
                val f = g.getTrackFormat(i)
                val label = listOfNotNull(f.label, f.language?.let { java.util.Locale.forLanguageTag(it).getDisplayLanguage(java.util.Locale.getDefault()) })
                    .distinct().joinToString(", ").ifEmpty { str(R.string.track_n, i + 1) }
                TrackOption(label, g, i, g.isTrackSelected(i))
            }
        }
        val current = items.getOrNull(player.currentMediaItemIndex)
        val usedLabels = options(C.TRACK_TYPE_TEXT).map { it.label }
        val others = current?.let { spec ->
            val video = File(spec.key)
            video.parentFile?.listFiles()?.filter { it.extension.lowercase() in setOf("srt", "vtt", "ass", "ssa") && usedLabels.none { l -> l.contains(it.name) } }
        }.orEmpty()
        _ui.value = _ui.value.copy(
            audioTracks = options(C.TRACK_TYPE_AUDIO),
            textTracks = options(C.TRACK_TYPE_TEXT),
            subtitlesOff = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT),
            otherSubtitleFiles = others,
        )
    }

    fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        refresh()
    }

    /** Kayıt: konum ve süre. Bitmiş videolar süre kadar kaydedilir (izlenme çubuğu dolu görünür). */
    fun saveNow() {
        val key = player.currentMediaItem?.mediaId ?: return
        val duration = player.duration
        if (duration <= 0) return
        val pos = if (player.playbackState == Player.STATE_ENDED) duration else player.currentPosition
        container.appScope.launch { resume.put(key, pos, duration) }
    }

    private fun refresh() {
        _ui.value = _ui.value.copy(
            title = player.mediaMetadata.title?.toString() ?: items.getOrNull(player.currentMediaItemIndex)?.title ?: "",
            index = player.currentMediaItemIndex,
            count = player.mediaItemCount,
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition,
            durationMs = player.duration.coerceAtLeast(0),
            speed = player.playbackParameters.speed,
        )
    }

    override fun onCleared() {
        saveNow()
        session.release()
        player.release()
    }
}
