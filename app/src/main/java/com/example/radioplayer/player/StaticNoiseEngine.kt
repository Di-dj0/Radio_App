package com.example.radioplayer.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Responsabilidade única: tocar o ruído estático de fundo em loop e simular
 * os "crepitares" aleatórios de volume. Antes essa lógica (playerStatic,
 * staticCrackleJob, staticBaseVolume, startStaticCrackleEffect,
 * fadeStaticVolume, setStaticEnabled) estava espalhada dentro do
 * RadioMediaService, misturada com a lógica dos decks de música.
 */
class StaticNoiseEngine(
    private val player: ExoPlayer,
    private val scope: CoroutineScope
) {
    private var crackleJob: Job? = null
    var baseVolume: Float = 0.06f
        private set
    var isEnabled: Boolean = true
        private set

    init {
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.volume = baseVolume
    }

    fun start(ruidoAssetPath: String) {
        val mediaItem = MediaItem.Builder()
            .setUri(assetUri(ruidoAssetPath))
            .setMediaId("static_loop_persistent")
            .build()

        player.setMediaItem(mediaItem)
        player.prepare()
        player.volume = baseVolume
        player.play()
        startCrackleEffect()
    }

    fun startCrackleEffect() {
        crackleJob?.cancel()
        crackleJob = scope.launch {
            while (isActive) {
                val waitMs = Random.nextLong(4000L, 10000L)
                delay(waitMs)

                val peakVolume = Random.nextFloat() * (0.55f - 0.30f) + 0.30f
                val riseMs = Random.nextLong(150L, 300L)
                val fallMs = Random.nextLong(300L, 500L)
                val holdMs = if (Random.nextFloat() < 0.30f) Random.nextLong(100L, 250L) else 0L

                fadeVolume(from = baseVolume, to = peakVolume, durationMs = riseMs)
                if (holdMs > 0) delay(holdMs)
                fadeVolume(from = peakVolume, to = baseVolume, durationMs = fallMs)
            }
        }
    }

    fun isCrackleJobActive(): Boolean = crackleJob?.isActive == true

    fun pause() {
        player.pause()
        crackleJob?.cancel()
    }

    fun resumeIfEnabled() {
        if (!isEnabled) return
        if (!player.isPlaying) player.play()
        if (!isCrackleJobActive()) startCrackleEffect()
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled == isEnabled) return
        isEnabled = enabled

        if (enabled) {
            if (!player.isPlaying) player.play()
            if (!isCrackleJobActive()) startCrackleEffect()
            scope.launch { fadeVolume(from = player.volume, to = baseVolume, durationMs = 500L) }
        } else {
            crackleJob?.cancel()
            scope.launch {
                fadeVolume(from = player.volume, to = 0f, durationMs = 500L)
                player.pause()
            }
        }
    }

    fun setBaseVolume(newVolume: Float) {
        baseVolume = newVolume
        player.volume = newVolume * 0.3f
    }

    private suspend fun fadeVolume(from: Float, to: Float, durationMs: Long) {
        val steps = 20
        val stepDelay = (durationMs / steps).coerceAtLeast(1L)
        for (i in 0..steps) {
            if (!scope.isActive) return
            val fraction = i.toFloat() / steps
            player.volume = from + (to - from) * fraction
            delay(stepDelay)
        }
        player.volume = to
    }

    fun stop() {
        crackleJob?.cancel()
        player.stop()
    }

    fun release() {
        crackleJob?.cancel()
        player.release()
    }
}
