package com.example.radioplayer.player

import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Encapsula um único "deck" (ExoPlayer) usado no crossfade de dois decks.
 *
 * Antes, o RadioMediaService mantinha `playerA`/`playerB` soltos e um par de
 * variáveis de Job (`fadeInJobA`/`fadeInJobB`, `fadeOutJobA`/`fadeOutJobB`)
 * para cada um, correndo o risco de mexer no job errado. Aqui, cada deck é
 * dono do seu próprio Job de fade — impossível cancelar o job do deck errado.
 */
class PlaybackDeck(
    val label: String,
    val player: ExoPlayer,
    private val scope: CoroutineScope
) {
    private var fadeInJob: Job? = null
    private var fadeOutJob: Job? = null
    private var baseVolume: Float = 1.0f
    private var externalScale: Float = 1.0f

    val isPlaying: Boolean get() = player.isPlaying
    val currentMediaId: String get() = player.currentMediaItem?.mediaId ?: ""
    val duration: Long get() = player.duration
    val currentPosition: Long get() = player.currentPosition
    val volume: Float get() = baseVolume
    val hasNextMediaItem: Boolean get() = player.hasNextMediaItem()
    val mediaItemCount: Int get() = player.mediaItemCount

    private fun applyVolume() {
        player.volume = (baseVolume * externalScale).coerceIn(0f, 1f)
    }

    fun setVolumeScale(scale: Float) {
        externalScale = scale.coerceIn(0f, 1f)
        applyVolume()
    }

    fun cancelFades() {
        fadeInJob?.cancel()
        fadeOutJob?.cancel()
    }

    fun cancelFadeIn() {
        fadeInJob?.cancel()
    }

    fun cancelFadeOut() {
        fadeOutJob?.cancel()
    }

    fun fadeIn(durationMs: Long = 3000L, targetVolume: Float = 1.0f, fromVolume: Float = 0.0f) {
        fadeInJob?.cancel()
        baseVolume = fromVolume
        applyVolume()
        fadeInJob = scope.launch {
            val steps = 30
            val delayTime = (durationMs / steps).coerceAtLeast(1L)
            for (i in 0..steps) {
                if (!isActive) break
                val linearFraction = i.toFloat() / steps
                val curvedFraction = linearFraction * linearFraction
                baseVolume = fromVolume + (targetVolume - fromVolume) * curvedFraction
                applyVolume()
                delay(delayTime)
            }
            baseVolume = targetVolume
            applyVolume()
        }
    }

    /** Baixa o volume progressivamente enquanto o deck continua tocando (usado no crossfade de saída). */
    fun fadeOutInBackground(durationMs: Long, isDrastic: Boolean = false) {
        fadeOutJob?.cancel()
        val startVolume = baseVolume
        fadeOutJob = scope.launch {
            val steps = 25
            val delayTime = (durationMs / steps).coerceAtLeast(1L)
            for (i in steps downTo 0) {
                if (!isActive) break
                val linearProgress = i.toFloat() / steps

                val curve = if (isDrastic) {
                    Math.pow(linearProgress.toDouble(), 3.0).toFloat()
                } else {
                    linearProgress * linearProgress
                }

                baseVolume = startVolume * curve
                applyVolume()
                delay(delayTime)
            }
            player.pause()
            player.clearMediaItems()
        }
    }

    fun setVolumeImmediate(volume: Float) {
        cancelFades()
        baseVolume = volume
        applyVolume()
    }

    fun stopAndClear() {
        cancelFades()
        player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
        player.stop()
        player.clearMediaItems()
    }

    fun release() = player.release()
}
