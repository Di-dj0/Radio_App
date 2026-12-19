package com.example.radioplayer.manager

import com.example.radioplayer.models.RadioStation
import kotlin.random.Random

/**
 * Gerenciador de playlist para Fallout:
 * alterna músicas com blocos compostos de notícias precedidos por `radio_hello`.
 */
class FalloutRadioPlaybackManager(station: RadioStation) : BaseRadioPlaybackManager(station) {

    private val unplayedRadioHellos = station.radioHellos.shuffled().toMutableList()

    init {
        initQueue(skipInitialTuningSteps = true)
    }

    override fun prepareNextSegment() {
        drawMusic()?.let { playbackQueue.add(it) }

        station.newsTemplate?.let { newsTemplate ->
            val newsChance = Random.nextFloat() * 0.25f + 0.50f
            if (Random.nextFloat() < newsChance) {
                drawFromPool(station.radioHellos, unplayedRadioHellos)?.let { playbackQueue.add(it) }
                playbackQueue.add(newsTemplate)
            }
        }
    }
}
