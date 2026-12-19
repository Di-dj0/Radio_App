package com.example.radioplayer.manager

import com.example.radioplayer.models.RadioStation
import kotlin.random.Random

/**
 * Gerenciador de playlist padrão (GTA San Andreas):
 * DJ Closing opcional -> Vinheta -> DJ Intro curto -> Comercial opcional (+ DJ curto) -> Música.
 */
class GtaSanAndreasRadioPlaybackManager(station: RadioStation) : BaseRadioPlaybackManager(station) {

    init {
        initQueue(skipInitialTuningSteps = true)
    }

    override fun prepareNextSegment() {
        val djClosingChance = Random.nextFloat() * 0.20f + 0.40f
        val adChance = Random.nextFloat() * 0.15f + 0.225f
        val stationHasJingles = station.jingles.isNotEmpty()

        // 1. DJ Closing
        if (stationHasJingles && station.djTalks.isNotEmpty() && Random.nextFloat() < djClosingChance) {
            drawDjTalk(requireShort = true)?.let { playbackQueue.add(it) }
        }

        // 2. Vinheta
        if (stationHasJingles) {
            drawJingle()?.let { playbackQueue.add(it) }
        }

        // 3. DJ Intro curto
        if (station.djTalks.isNotEmpty()) {
            drawDjTalk(requireShort = true)?.let { playbackQueue.add(it) }
        }

        // 4. Bloco Comercial
        if (station.ads.isNotEmpty() && Random.nextFloat() < adChance) {
            drawAd()?.let { playbackQueue.add(it) }
            if (station.djTalks.isNotEmpty()) {
                drawDjTalk(requireShort = true)?.let { playbackQueue.add(it) }
            }
        }

        // 5. Música principal
        drawMusic()?.let { playbackQueue.add(it) }
    }
}
