package com.example.radioplayer.manager

import com.example.radioplayer.models.AudioTrack
import com.example.radioplayer.models.RadioStation
import kotlin.random.Random

/**
 * Gerenciador de playlist para GTA V:
 * toca 1–2 músicas com intro/outro em overlay de voz, seguidas de bloco de
 * Notícias (~20%), Comerciais (~30%) ou Geral (~50%), vinheta e DJ mono.
 */
class GtaVRadioPlaybackManager(station: RadioStation) : BaseRadioPlaybackManager(station) {

    private var unplayedDjMono = mutableListOf<AudioTrack>()
    private val outroGeneralPool = mutableListOf<AudioTrack>()
    private val outroAdsPool = mutableListOf<AudioTrack>()
    private val outroNewsPool = mutableListOf<AudioTrack>()
    private val unplayedNews = station.newsTracks.shuffled().toMutableList()

    init {
        station.djTalks.forEach { track ->
            val path = track.filePath.lowercase()
            when {
                path.contains("outro_general") -> outroGeneralPool.add(track)
                path.contains("outro_ads") -> outroAdsPool.add(track)
                path.contains("outro_news") -> outroNewsPool.add(track)
                path.contains("/dj/mono/") || path.contains("mono") -> {
                    if (unplayedDjMono.none { it.id == track.id }) {
                        unplayedDjMono.add(track)
                    }
                }
            }
        }

        val nonOutroFallback = station.djTalks.filter { !it.filePath.lowercase().contains("outro") }
        if (unplayedDjMono.isEmpty()) unplayedDjMono.addAll(nonOutroFallback)
        if (outroGeneralPool.isEmpty()) outroGeneralPool.addAll(nonOutroFallback)
        if (outroAdsPool.isEmpty()) outroAdsPool.addAll(outroGeneralPool)
        if (outroNewsPool.isEmpty()) outroNewsPool.addAll(outroGeneralPool)

        unplayedDjMono = unplayedDjMono.shuffled().toMutableList()

        initQueue(skipInitialTuningSteps = false)
    }

    override fun prepareNextSegment() {
        val hasNews = station.newsTracks.isNotEmpty() || station.newsTemplate != null
        val hasAds = station.ads.isNotEmpty()
        val roll = Random.nextFloat()

        // Probabilidades: News (~20%), Ads (~30%), General (~50%)
        val blockType = when {
            hasNews && roll < 0.20f -> BlockType.NEWS
            hasAds && roll < 0.50f -> BlockType.ADS
            else -> BlockType.GENERAL
        }

        // 1. Toca 1 ou 2 músicas antes do bloco
        val songCount = if (station.musicTracks.size >= 2 && Random.nextBoolean()) 2 else 1
        for (i in 0 until songCount) {
            val songTrack = drawMusic() ?: break
            val isLastSong = (i == songCount - 1)

            if (!isLastSong && station.jingles.isNotEmpty() && Random.nextFloat() < 0.20f) {
                playbackQueue.add(configureGtaOverlayTrack(songTrack, outroTrack = null))
                drawJingle()?.let { playbackQueue.add(it) }
                continue
            }

            val outroTrack = if (isLastSong) {
                when (blockType) {
                    BlockType.NEWS -> outroNewsPool.randomOrNull() ?: outroGeneralPool.randomOrNull()
                    BlockType.ADS -> outroAdsPool.randomOrNull() ?: outroGeneralPool.randomOrNull()
                    BlockType.GENERAL -> outroGeneralPool.randomOrNull()
                }
            } else {
                outroGeneralPool.randomOrNull()
            }

            playbackQueue.add(configureGtaOverlayTrack(songTrack, outroTrack))
        }

        // 2. Transições e blocos específicos
        when (blockType) {
            BlockType.NEWS -> {
                val newsTrack = drawFromPool(station.newsTracks, unplayedNews) ?: station.newsTemplate
                newsTrack?.let { playbackQueue.add(it) }
                drawAd()?.let { playbackQueue.add(it) }
                drawJingle()?.let { playbackQueue.add(it) }
                pushNextMonoDj()
            }
            BlockType.ADS -> {
                val adCount = if (station.ads.size >= 2 && Random.nextBoolean()) 2 else 1
                repeat(adCount) {
                    drawAd()?.let { playbackQueue.add(it) }
                }
                drawJingle()?.let { playbackQueue.add(it) }
                pushNextMonoDj()
            }
            BlockType.GENERAL -> {
                drawJingle()?.let { playbackQueue.add(it) }
                pushNextMonoDj()
            }
        }
    }

    private fun pushNextMonoDj() {
        if (unplayedDjMono.isEmpty()) {
            unplayedDjMono = station.djTalks
                .filter { !it.filePath.lowercase().contains("outro") }
                .shuffled()
                .toMutableList()
        }
        if (unplayedDjMono.isNotEmpty()) {
            playbackQueue.add(unplayedDjMono.removeAt(0))
        }
    }

    private fun configureGtaOverlayTrack(songTrack: AudioTrack, outroTrack: AudioTrack?): AudioTrack {
        val songDuration = songTrack.durationMs ?: 0L
        val outroDuration = outroTrack?.durationMs ?: 0L
        val outroStartDelayMs = if (outroTrack != null && songDuration > 0L) {
            (songDuration - (outroDuration + 2000L)).coerceAtLeast(0L)
        } else {
            0L
        }

        return songTrack.copy(
            isOverlayTrack = true,
            outroTrack = outroTrack,
            introDelayMs = 2000L,
            outroStartDelayMs = outroStartDelayMs
        )
    }

    enum class BlockType { NEWS, ADS, GENERAL }
}
