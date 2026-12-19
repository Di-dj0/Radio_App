package com.example.radioplayer.manager

import com.example.radioplayer.models.AudioTrack
import com.example.radioplayer.models.RadioStation
import kotlin.random.Random

/**
 * Interface polimórfica que padroniza o comportamento de qualquer gerenciador
 * de playlist de rádio, permitindo que o MediaService interaja com eles de forma
 * desacoplada.
 */
interface StationPlaylistManager {
    val station: RadioStation
    fun getNextTrack(): AudioTrack
    fun peekNextTrack(): AudioTrack

    companion object {
        fun create(gameFolder: String, station: RadioStation): StationPlaylistManager = when {
            gameFolder.contains("GTA V", ignoreCase = true) -> GtaVRadioPlaybackManager(station)
            gameFolder.contains("Forza Horizon", ignoreCase = true) -> ForzaHorizonRadioPlaybackManager(station)
            gameFolder.contains("Fallout", ignoreCase = true) -> FalloutRadioPlaybackManager(station)
            else -> GtaSanAndreasRadioPlaybackManager(station)
        }
    }
}

/**
 * Base compartilhada de fila e sorteio sem repetição usada pelos managers de cada jogo.
 */
abstract class BaseRadioPlaybackManager(override val station: RadioStation) : StationPlaylistManager {

    private var unplayedMusic = station.musicTracks.shuffled().toMutableList()
    private var unplayedJingles = station.jingles.shuffled().toMutableList()
    private var unplayedDjTalks = station.djTalks.shuffled().toMutableList()
    private var unplayedAds = station.ads.shuffled().toMutableList()
    protected val playbackQueue = mutableListOf<AudioTrack>()

    protected fun initQueue(skipInitialTuningSteps: Boolean) {
        prepareNextSegment()

        if (skipInitialTuningSteps) {
            val stepsToSkip = Random.nextInt(1, 5)
            repeat(stepsToSkip) {
                if (playbackQueue.isNotEmpty()) playbackQueue.removeAt(0)
            }
            if (playbackQueue.isEmpty()) prepareNextSegment()
        }
    }

    override fun getNextTrack(): AudioTrack {
        if (playbackQueue.isEmpty()) prepareNextSegment()
        check(playbackQueue.isNotEmpty()) { "Station '${station.name}' has no audio tracks to play." }
        return playbackQueue.removeAt(0)
    }

    override fun peekNextTrack(): AudioTrack {
        if (playbackQueue.isEmpty()) prepareNextSegment()
        check(playbackQueue.isNotEmpty()) { "Station '${station.name}' has no audio tracks to play." }
        return playbackQueue.first()
    }

    protected abstract fun prepareNextSegment()

    protected fun drawMusic(): AudioTrack? = drawFromPool(station.musicTracks, unplayedMusic)

    protected fun drawJingle(): AudioTrack? = drawFromPool(station.jingles, unplayedJingles)

    protected fun drawAd(): AudioTrack? = drawFromPool(station.ads, unplayedAds)

    protected fun <T> drawFromPool(source: List<T>, pool: MutableList<T>): T? {
        if (source.isEmpty()) return null
        if (pool.isEmpty()) pool.addAll(source.shuffled())
        return pool.removeAt(0)
    }

    protected fun drawDjTalk(requireShort: Boolean): AudioTrack? {
        if (station.djTalks.isEmpty()) return null

        val matchesFilter: (AudioTrack) -> Boolean = { track ->
            if (requireShort) !track.isLongSoloDjTalk else track.isLongSoloDjTalk
        }

        val chosen = unplayedDjTalks.firstOrNull(matchesFilter)
            ?: station.djTalks.filter(matchesFilter).randomOrNull()
            ?: return null

        unplayedDjTalks.remove(chosen)
        if (unplayedDjTalks.isEmpty()) {
            unplayedDjTalks = station.djTalks.shuffled().toMutableList()
        }
        return chosen
    }
}
