package com.example.radioplayer.player

import android.content.Context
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
 * Motor responsável por gerir o ruído estático em loop, o efeito de crepitar
 * aleatório e respeitar a intensidade máxima definida pelo utilizador (teto de 0 a 1).
 */
class StaticNoiseEngine(
    private val player: ExoPlayer,
    private val scope: CoroutineScope
) {
    private var crackleJob: Job? = null
    private var toggleJob: Job? = null

    // ✨ Intensidade máxima (teto) definida pelo seletor. Inicia em 75% (0.75f)
    var intensityCeiling: Float = 0.75f
        private set

    var isEnabled: Boolean = true
        private set

    // Callback para notificar o sistema de áudio e aplicar o ducking na música
    var onStaticVolumeChanged: ((Float) -> Unit)? = null

    init {
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.volume = intensityCeiling * 0.3f
    }

    fun start(context: Context, ruidoAssetPath: String) {
        val mediaItem = MediaItem.Builder()
            .setUri(assetUri(context, ruidoAssetPath))
            .setMediaId("static_loop_persistent")
            .build()

        player.setMediaItem(mediaItem)
        player.prepare()

        val initialVol = if (isEnabled) intensityCeiling * 0.3f else 0f
        player.volume = initialVol
        onStaticVolumeChanged?.invoke(if (isEnabled) intensityCeiling else 0f)

        if (isEnabled) {
            player.play()
            startCrackleEffect()
        }
    }

    fun startCrackleEffect() {
        crackleJob?.cancel()
        crackleJob = scope.launch {
            while (isActive) {
                // Intervalo dinâmico e orgânico para as rajadas de chiado
                val waitMs = Random.nextLong(2500L, 7000L)
                delay(waitMs)

                if (intensityCeiling <= 0f) continue

                val baseLevel = intensityCeiling * 0.2f
                val maxDelta = (intensityCeiling * 0.5f - baseLevel).coerceAtLeast(0f)
                val peakVolume = baseLevel + Random.nextFloat() * maxDelta

                val riseMs = Random.nextLong(150L, 300L)
                val fallMs = Random.nextLong(300L, 500L)
                val holdMs = if (Random.nextFloat() < 0.30f) Random.nextLong(100L, 250L) else 0L

                fadeVolumeTo(target = peakVolume, durationMs = riseMs)
                if (holdMs > 0) delay(holdMs)

                val targetBase = intensityCeiling * 0.3f
                fadeVolumeTo(target = targetBase, durationMs = fallMs)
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
        toggleJob?.cancel()

        if (enabled) {
            if (!player.isPlaying) player.play()
            if (!isCrackleJobActive()) startCrackleEffect()
            toggleJob = scope.launch { fadeVolumeTo(target = intensityCeiling * 0.3f, durationMs = 500L) }
        } else {
            crackleJob?.cancel()
            toggleJob = scope.launch {
                fadeVolumeTo(target = 0f, durationMs = 500L)
                player.pause()
            }
        }
    }

    /**
     * Atualiza o limite máximo (teto) do ruído com base no seletor do utilizador (0.0 a 1.0).
     */
    fun setIntensityCeiling(newCeiling: Float) {
        intensityCeiling = newCeiling.coerceIn(0f, 1f)

        // Se a estática estiver ligada, ajusta o volume imediato do player proporcionalmente ao novo teto
        if (isEnabled && intensityCeiling > 0f) {
            player.volume = intensityCeiling * 0.3f
        } else if (intensityCeiling == 0f) {
            player.volume = 0f
        }

        // Notifica o sistema para recalcular o ducking da música imediatamente
        onStaticVolumeChanged?.invoke(if (isEnabled) intensityCeiling else 0f)
    }

    private suspend fun fadeVolumeTo(target: Float, durationMs: Long) {
        val startVol = player.volume
        val steps = 15
        val stepDelay = (durationMs / steps).coerceAtLeast(1L)
        for (i in 1..steps) {
            if (!scope.isActive) return
            val fraction = i.toFloat() / steps
            val currentVol = startVol + (target - startVol) * fraction
            player.volume = currentVol

            // Relata a intensidade normalizada atual para sincronizar o ducking da música
            val normalized = (currentVol / 0.3f).coerceIn(0f, 1f)
            onStaticVolumeChanged?.invoke(normalized)

            delay(stepDelay)
        }
        player.volume = target
        val finalNormalized = if (isEnabled) (target / 0.3f).coerceIn(0f, 1f) else 0f
        onStaticVolumeChanged?.invoke(finalNormalized)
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