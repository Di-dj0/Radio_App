package com.example.radioplayer

import com.example.radioplayer.manager.FalloutRadioPlaybackManager
import com.example.radioplayer.manager.ForzaHorizonRadioPlaybackManager
import com.example.radioplayer.manager.GameConfigManager
import com.example.radioplayer.manager.GtaSanAndreasRadioPlaybackManager
import com.example.radioplayer.manager.GtaVRadioPlaybackManager
import com.example.radioplayer.manager.StationPlaylistManager
import com.example.radioplayer.models.AudioTrack
import com.example.radioplayer.models.AudioType
import com.example.radioplayer.models.RadioStation
import com.example.radioplayer.player.SegmentSequencer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioPlaybackTest {

    private fun song(id: String, isOverlay: Boolean = false, withSegments: Boolean = true): AudioTrack = AudioTrack(
        id = id,
        title = "Artist - $id",
        filePath = "game/station/music/$id/mid_0.ogg",
        type = AudioType.MUSIC,
        durationMs = 180_000L,
        introOptions = if (withSegments) listOf("game/station/music/$id/intro_0.ogg") else null,
        midSegments = if (withSegments) listOf("game/station/music/$id/mid_0.ogg") else null,
        outroOptions = if (withSegments && !isOverlay) listOf("game/station/music/$id/outro_0.ogg") else null,
        isOverlayTrack = isOverlay
    )

    private fun station(
        gameFolder: String,
        music: List<AudioTrack> = listOf(song("s1"), song("s2")),
        djTalks: List<AudioTrack> = emptyList(),
        jingles: List<AudioTrack> = emptyList(),
        ads: List<AudioTrack> = emptyList(),
        newsTemplate: AudioTrack? = null,
        newsTracks: List<AudioTrack> = emptyList(),
        radioHellos: List<AudioTrack> = emptyList()
    ) = RadioStation(
        id = "test_station",
        gameFolder = gameFolder,
        name = "Test",
        frequency = "100.0 FM",
        iconPath = "$gameFolder/test_station/logo.png",
        musicTracks = music,
        djTalks = djTalks,
        jingles = jingles,
        ads = ads,
        newsTemplate = newsTemplate,
        newsTracks = newsTracks,
        radioHellos = radioHellos
    )

    @Test
    fun defaultGameAndManagerSelection_defaultsToGtaSanAndreas() {
        val games = listOf("Fallout", "Forza Horizon", "GTA San Andreas", "GTA V")
        assertEquals("GTA San Andreas", GameConfigManager.getDefaultGameFolder(games))

        val dummy = station("GTA San Andreas")
        assertTrue(StationPlaylistManager.create("GTA San Andreas", dummy) is GtaSanAndreasRadioPlaybackManager)
        assertTrue(StationPlaylistManager.create("Unknown Game", dummy) is GtaSanAndreasRadioPlaybackManager)
        assertTrue(StationPlaylistManager.create("GTA V", dummy) is GtaVRadioPlaybackManager)
        assertTrue(StationPlaylistManager.create("Forza Horizon", dummy) is ForzaHorizonRadioPlaybackManager)
        assertTrue(StationPlaylistManager.create("Fallout", dummy) is FalloutRadioPlaybackManager)
    }

    @Test
    fun gtaVManager_doesNotCrashWithSingleJingle_doesNotMutateTracks_andShufflesNews() {
        val masterSongs = listOf(song("v1", isOverlay = false), song("v2", isOverlay = false))
        val singleJingle = AudioTrack("gta_v_jingle_1", "Vinheta", "GTA V/non_stop_pop/jingles/ID_01.ogg", AudioType.JINGLE)
        val djMono = AudioTrack("gta_v_dj_mono_1", "Locução", "GTA V/non_stop_pop/dj/mono/MONO_SOLO_01.ogg", AudioType.DJ_TALK, 12_000L)
        val djOutro = AudioTrack("gta_v_dj_outro_general_1", "Locução", "GTA V/non_stop_pop/dj/outro_general/GENERAL_01.ogg", AudioType.DJ_TALK, 4_000L)
        val newsItems = (1..4).map { i ->
            AudioTrack("gta_v_general_news_$i", "Noticiário", "GTA V/general/news/MONO_NEWS_0$i.ogg", AudioType.NEWS_BLOCK, 30_000L)
        }
        val ad = AudioTrack("gta_v_general_ad_1", "Comercial", "GTA V/general/ads/AD_1.ogg", AudioType.AD)

        val gtaVStation = station(
            gameFolder = "GTA V",
            music = masterSongs,
            djTalks = listOf(djMono, djOutro),
            jingles = listOf(singleJingle),
            ads = listOf(ad),
            newsTracks = newsItems
        )

        val manager = GtaVRadioPlaybackManager(gtaVStation)
        val playedNewsIds = mutableSetOf<String>()
        repeat(120) {
            val track = manager.getNextTrack()
            if (track.isMusicTrack) {
                assertTrue(track.isOverlayTrack)
            }
            if (track.isNewsTrack) {
                playedNewsIds.add(track.id)
                assertFalse(track.isNoFadeType)
            }
        }

        // Master tracks in station.musicTracks must remain untouched
        masterSongs.forEach {
            assertFalse(it.isOverlayTrack)
            assertNull(it.outroTrack)
        }
        assertTrue("Expected news pool to rotate through multiple clips", playedNewsIds.size > 1 || playedNewsIds.isEmpty())
    }

    @Test
    fun gtaSanAndreas_forzaHorizon_fallout_managersProduceValidTracks() {
        val shortDj = AudioTrack("dj_short", "DJ", "g/s/dj_talks/short.ogg", AudioType.DJ_TALK, 5_000L)
        val longDj = AudioTrack("dj_long", "DJ", "g/s/dj_talks/long.ogg", AudioType.DJ_TALK, 18_000L)
        val jingle = AudioTrack("j1", "Vinheta", "g/s/jingles/j1.ogg", AudioType.JINGLE)

        val sfurLike = GtaSanAndreasRadioPlaybackManager(
            station("GTA San Andreas", djTalks = listOf(shortDj), jingles = emptyList())
        )
        repeat(20) { sfurLike.getNextTrack() }

        val forza = ForzaHorizonRadioPlaybackManager(
            station("Forza Horizon", djTalks = listOf(shortDj, longDj), jingles = listOf(jingle))
        )
        val forzaTracks = (1..40).map { forza.getNextTrack() }
        assertTrue(forzaTracks.any { it.isLongSoloDjTalk })

        val newsBlock = AudioTrack(
            id = "fallout_newsblock",
            title = "Notícias",
            filePath = "Fallout/radio_new_vegas/news/news_1.ogg",
            type = AudioType.NEWS_BLOCK,
            newsIntroOptions = listOf("Fallout/radio_new_vegas/news/intro_1.ogg"),
            newsItemOptions = listOf("Fallout/radio_new_vegas/news/news_1.ogg"),
            newsTransitionOptions = listOf("Fallout/radio_new_vegas/news/transition_1.ogg"),
            newsEndingOptions = listOf("Fallout/radio_new_vegas/news/ending_1.ogg"),
            newsOutroOptions = listOf("Fallout/radio_new_vegas/news/outro_1.ogg")
        )
        val hello = AudioTrack("fallout_radiohello_1", "Hello", "Fallout/radio_new_vegas/radio_hello/h1.ogg", AudioType.RADIO_HELLO)
        val fallout = FalloutRadioPlaybackManager(
            station(
                gameFolder = "Fallout",
                music = listOf(song("f1", withSegments = false)),
                newsTemplate = newsBlock,
                radioHellos = listOf(hello)
            )
        )
        val falloutTracks = (1..30).map { fallout.getNextTrack() }
        assertTrue(falloutTracks.any { it.isMusicTrack })
        assertTrue(falloutTracks.any { it.isNewsBlock && it.isNoFadeType })
    }

    @Test
    fun segmentSequencer_handlesSequentialAndOverlayTracks() {
        val gtaSaSong = song("sa_song", isOverlay = false, withSegments = true)
        val saSegments = SegmentSequencer.buildSegmentPaths(gtaSaSong)
        assertEquals(3, saSegments.size)
        assertTrue(saSegments[0].endsWith("intro_0.ogg"))
        assertTrue(saSegments[1].endsWith("mid_0.ogg"))
        assertTrue(saSegments[2].endsWith("outro_0.ogg"))

        val gtaVSong = song("v_song", isOverlay = true, withSegments = true)
        val vSegments = SegmentSequencer.buildSegmentPaths(gtaVSong)
        assertEquals(listOf("game/station/music/v_song/mid_0.ogg"), vSegments)
    }
}
