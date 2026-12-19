package com.example.radioplayer.manager

import com.example.radioplayer.models.RadioStation
import kotlin.random.Random

/**
 * Gerenciador de playlist para Forza Horizon:
 * suporta locuções solo longas (> 9s) após a vinheta, evitando DJ intro curto
 * adicional quando uma locução longa já foi enfileirada no ciclo.
 */
class ForzaHorizonRadioPlaybackManager(station: RadioStation) : BaseRadioPlaybackManager(station) {

    init {
        initQueue(skipInitialTuningSteps = true)
    }

    override fun prepareNextSegment() {
        val djClosingChance = Random.nextFloat() * 0.20f + 0.40f
        val stationHasJingles = station.jingles.isNotEmpty()
        var longDjWasQueuedThisCycle = false

        // 1. DJ Closing
        if (stationHasJingles && station.djTalks.isNotEmpty() && Random.nextFloat() < djClosingChance) {
            drawDjTalk(requireShort = true)?.let { playbackQueue.add(it) }
        }

        // 2. Vinheta + Locução (preferência 75%–85% para locuções longas)
        if (stationHasJingles) {
            drawJingle()?.let { playbackQueue.add(it) }

            val longDjChance = Random.nextFloat() * 0.10f + 0.75f
            val prefersLong = Random.nextFloat() < longDjChance
            val chosenDj = if (prefersLong) {
                drawDjTalk(requireShort = false) ?: drawDjTalk(requireShort = true)
            } else {
                drawDjTalk(requireShort = true) ?: drawDjTalk(requireShort = false)
            }
            chosenDj?.let {
                playbackQueue.add(it)
                if (it.isLongSoloDjTalk) longDjWasQueuedThisCycle = true
            }
        }

        // 3. DJ Intro curto (apenas se não houve DJ longo)
        if (!longDjWasQueuedThisCycle && station.djTalks.isNotEmpty()) {
            drawDjTalk(requireShort = true)?.let { playbackQueue.add(it) }
        }

        // 4. Música principal
        drawMusic()?.let { playbackQueue.add(it) }
    }
}
