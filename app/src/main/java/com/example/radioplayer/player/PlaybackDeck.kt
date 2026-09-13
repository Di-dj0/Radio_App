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

    val isPlaying: Boolean get() = player.isPlaying
    val currentMediaId: String get() = player.currentMediaItem?.mediaId ?: ""
    val duration: Long get() = player.duration
    val currentPosition: Long get() = player.currentPosition
    val volume: Float get() = player.volume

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
        fadeInJob = scope.launch {
            val steps = 30
            val delayTime = (durationMs / steps).coerceAtLeast(1L)
            for (i in 0..steps) {
                if (!isActive) break
                val linearFraction = i.toFloat() / steps
                // Curva ease-in (quadrática) em vez de rampa linear: o ouvido
                // humano percebe volume de forma logarítmica, não linear com a
                // amplitude do sinal. Uma rampa linear soa como se já tivesse
                // chegado ao volume máximo bem antes da metade do tempo. Subindo
                // devagar no início e acelerando perto do fim, o crossfade soa
                // suave do começo ao fim.
                val curvedFraction = linearFraction * linearFraction
                player.volume = fromVolume + (targetVolume - fromVolume) * curvedFraction
                delay(delayTime)
            }
            player.volume = targetVolume
        }
    }

    /** Baixa o volume progressivamente enquanto o deck continua tocando (usado no crossfade de saída). */
    fun fadeOutInBackground(durationMs: Long) {
        fadeOutJob?.cancel()
        fadeOutJob = scope.launch {
            val steps = 50
            val delayTime = (durationMs / steps).coerceAtLeast(1L)
            for (i in steps downTo 0) {
                if (!isActive) break
                player.volume = i.toFloat() / steps
                delay(delayTime)
            }
        }
    }

    fun setVolumeImmediate(volume: Float) {
        cancelFades()
        player.volume = volume
    }

    fun stopAndClear() {
        cancelFades()
        player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
        player.stop()
        player.clearMediaItems()
    }

    fun release() = player.release()
}
