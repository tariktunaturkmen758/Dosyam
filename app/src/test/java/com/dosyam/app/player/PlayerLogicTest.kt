package com.dosyam.app.player

import com.dosyam.app.core.model.FileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlayerLogicTest {
    private val dir = File("/sdcard/Movies")
    private fun f(n: String) = File(dir, n)

    @Test fun playlist_keepsOrder_filtersKind_andFindsIndex() {
        val p = buildPlaylist(f("b.mp4"), listOf(f("a.mp4"), f("not.txt"), f("b.mp4"), f("c.mkv")), FileKind.VIDEO)
        assertEquals(listOf("a.mp4", "b.mp4", "c.mkv"), p.items.map { it.name })
        assertEquals(1, p.index)
        assertTrue(p.hasNext && p.hasPrevious)
    }

    @Test fun playlist_singleItem_hasNoNeighbours() {
        val p = buildPlaylist(f("a.mp4"), listOf(f("a.mp4")), FileKind.VIDEO)
        assertFalse(p.hasNext)
        assertFalse(p.hasPrevious)
    }

    @Test fun playlist_clickedMissingFromCandidates_isPrepended() {
        val p = buildPlaylist(f("x.mp4"), listOf(f("a.mp4")), FileKind.VIDEO)
        assertEquals(listOf("x.mp4", "a.mp4"), p.items.map { it.name })
        assertEquals(0, p.index)
    }

    @Test fun subtitles_matchSameBaseNameAndLanguageSuffix_caseInsensitive() {
        val video = f("Film Gecesi.mkv")
        val files = listOf(f("Film Gecesi.srt"), f("film gecesi.tr.SRT"), f("Film Gecesi.en.vtt"), f("başka.srt"), f("Film Gecesi.srt.bak"), f("Film Gecesi 2.srt"))
        assertEquals(setOf("Film Gecesi.srt", "film gecesi.tr.SRT", "Film Gecesi.en.vtt"), findSubtitles(video, files).map { it.name }.toSet())
    }

    @Test fun subtitles_turkishCharacters() =
        assertEquals(listOf("Işık.ass"), findSubtitles(f("Işık.mp4"), listOf(f("Işık.ass"))).map { it.name })

    @Test fun subtitleMimes() {
        assertEquals("application/x-subrip", subtitleMime(f("a.srt")))
        assertEquals("text/vtt", subtitleMime(f("a.VTT")))
        assertEquals("text/x-ssa", subtitleMime(f("a.ass")))
        assertEquals("text/x-ssa", subtitleMime(f("a.ssa")))
    }

    @Test fun resume_bounds() {
        assertFalse(shouldOfferResume(5_000, 100_000))
        assertTrue(shouldOfferResume(5_001, 100_000))
        assertTrue(shouldOfferResume(94_999, 100_000))
        assertFalse(shouldOfferResume(95_000, 100_000))
        assertFalse(shouldOfferResume(10_000, 0)) // süre bilinmiyor
    }

    @Test fun seekDrag_fullWidthIsTwoMinutesOrDuration() {
        assertEquals(60_000L, dragToSeekMs(500f, 1000f, 3_600_000))
        assertEquals(-60_000L, dragToSeekMs(-500f, 1000f, 3_600_000))
        assertEquals(15_000L, dragToSeekMs(500f, 1000f, 30_000))
    }

    @Test fun levelDrag_upIncreases_andClamps() {
        assertEquals(0.75f, dragToLevel(0.5f, -250f, 1000f), 0.001f)
        assertEquals(0.25f, dragToLevel(0.5f, 250f, 1000f), 0.001f)
        assertEquals(1f, dragToLevel(0.9f, -500f, 1000f), 0.001f)
        assertEquals(0f, dragToLevel(0.1f, 500f, 1000f), 0.001f)
    }

    @Test fun tapZones() {
        assertEquals(TapZone.LEFT, tapZone(100f, 900f))
        assertEquals(TapZone.CENTER, tapZone(450f, 900f))
        assertEquals(TapZone.RIGHT, tapZone(800f, 900f))
    }

    @Test fun timeFormat() {
        assertEquals("0:00", formatTime(0))
        assertEquals("0:07", formatTime(7_400))
        assertEquals("12:34", formatTime(754_000))
        assertEquals("1:02:03", formatTime(3_723_000))
        assertEquals("0:00", formatTime(-5))
    }

    /** İnceleme: Türkçe altyazı sitelerindeki SRT'ler çoğunlukla Windows-1254; UTF-8 sanılırsa "ba�ka" görünür. */
    @Test fun subtitleText_windows1254_isDecodedAsTurkish() {
        val text = "1\n00:00:01,000 --> 00:00:02,000\nbaşka değil, ışık İzmir\n"
        assertEquals(text, decodeSubtitleText(text.toByteArray(charset("windows-1254"))))
    }

    @Test fun subtitleText_utf8_isKept_andBomStripped() {
        val text = "şeker ğ ı"
        assertEquals(text, decodeSubtitleText(text.toByteArray(Charsets.UTF_8)))
        assertEquals(text, decodeSubtitleText(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray(Charsets.UTF_8)))
    }

    /** İnceleme: liste tıklanan videonun klasöründen kurulur; her öğenin altyazıları aynı tek listeden bulunur. */
    @Test fun folderPlaylist_fromSingleListing_withSubtitles() {
        val folder = listOf(f("b.mp4"), f("a.mp4"), f("a.srt"), f("not.txt"), f("c.mkv"), f("c.tr.srt"))
        val (items, index) = folderPlaylist(f("c.mkv"), folder)
        assertEquals(listOf("a.mp4", "b.mp4", "c.mkv"), items.map { it.first.name })
        assertEquals(2, index)
        assertEquals(listOf("a.srt"), items[0].second.map { it.name })
        assertEquals(listOf("c.tr.srt"), items[2].second.map { it.name })
    }

    /** Kullanıcı bildirimi: liste ekranda görülen sırayla (ör. boyuta göre) ve farklı klasörlerden ilerlemeli. */
    @Test fun listPlaylist_keepsVisibleOrder_acrossFolders_listingEachFolderOnce() {
        val a = File("/sd/A"); val b = File("/sd/B")
        val big = File(a, "büyük.mp4"); val mid = File(b, "orta.mkv"); val small = File(a, "küçük.mp4")
        val listed = mutableListOf<File>()
        val folders = mapOf(a to listOf(big, small, File(a, "küçük.srt"), File(a, "not.txt")), b to listOf(mid, File(b, "orta.tr.srt")))
        val (items, index) = listPlaylist(mid, listOf(big, File(a, "not.txt"), mid, small)) { dir -> listed += dir; folders.getValue(dir) }
        assertEquals(listOf(big, mid, small), items.map { it.first })
        assertEquals(1, index)
        assertEquals(listOf("orta.tr.srt"), items[1].second.map { it.name })
        assertEquals(listOf("küçük.srt"), items[2].second.map { it.name })
        assertEquals(listOf(a, b), listed) // her klasör bir kez
    }

    @Test fun speeds() = assertEquals(listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f), SPEEDS)

    @Test fun zoomParmakOrtasiniSabitTutar() {
        // Ortanın 100 px sağından 2× büyüt: o nokta yerinde kalır, görüntü sola kayar.
        val z = VideoZoom().step(2f, 0f, 0f, 100f, 0f, 1000f, 500f)
        assertEquals(2f, z.scale)
        assertEquals(-100f, z.tx)
        assertEquals(100f, (100f - z.tx) / z.scale * z.scale + z.tx) // ekrandaki yer değişmedi
    }

    @Test fun zoomSinirlarIcindeKalir() {
        assertEquals(VideoZoom(), VideoZoom().step(0.5f, 300f, 300f, 0f, 0f, 1000f, 500f)) // 1×'in altı yok, kayma yok
        assertEquals(MAX_VIDEO_ZOOM, VideoZoom().step(20f, 0f, 0f, 0f, 0f, 1000f, 500f).scale)
        val z = VideoZoom().step(2f, 5000f, -5000f, 0f, 0f, 1000f, 500f)
        assertEquals(500f, z.tx) // (2-1)*1000/2
        assertEquals(-250f, z.ty)
    }
}
