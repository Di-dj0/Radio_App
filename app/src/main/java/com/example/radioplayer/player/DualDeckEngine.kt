package com.example.radioplayer.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.radioplayer.models.AudioTrack
import kotlinx.coroutines.CoroutineScope

private const val NEWS_AND_HELLO_VOLUME = 0.20f

/**
 * Dono dos dois decks alternados (A/B) usados pro crossfade. Sabe qual deck
 * está ativo, sabe pra qual deck trocar em seguida, e sabe qual estratégia de
 * fade-in aplicar de acordo com o tipo da faixa (música, vinheta, hello/news
 * sem fade, etc.) — a lógica de "quem deve ter fade e quanto" que antes
 * estava embutida direto no meio do `playNextTrack` do RadioMediaService.
 */
class DualDeckEngine(
    exoPlayerA: ExoPlayer,
    exoPlayerB: ExoPlayer,
    private val scope: CoroutineScope
) {
    val deckA = PlaybackDeck("A", exoPlayerA, scope)
    val deckB = PlaybackDeck("B", exoPlayerB, scope)

    var activeDeck: PlaybackDeck = deckA
        private set

    var duckedDeck: PlaybackDeck? = null
        private set

    fun otherDeck(): PlaybackDeck = if (activeDeck == deckA) deckB else deckA

    fun clearDucking() {
        duckedDeck = null
    }

    fun setStaticVolumeScale(scale: Float) {
        deckA.setVolumeScale(scale)
        deckB.setVolumeScale(scale)
    }

    /**
     * Envia os MediaItems pro deck inativo, aplica a estratégia de fade-in
     * correta de acordo com o tipo da faixa, inicia a reprodução e promove
     * esse deck a ativo.
     */
    fun playOnInactiveDeck(
        track: AudioTrack,
        mediaItems: List<MediaItem>,
        isFirstTrackOfStation: Boolean,
        specialFadeInOverrideMs: Long? = null,
        duckToHalfVolume: Boolean = false
    ): PlaybackDeck {
        val nextDeck = otherDeck()
        nextDeck.cancelFadeOut()
        nextDeck.player.repeatMode = Player.REPEAT_MODE_OFF

        nextDeck.player.setMediaItems(mediaItems)
        nextDeck.player.prepare()

        applyFadeStrategy(nextDeck, track, isFirstTrackOfStation, specialFadeInOverrideMs, duckToHalfVolume)

        nextDeck.player.play()
        activeDeck = nextDeck
        return nextDeck
    }

    private fun applyFadeStrategy(
        deck: PlaybackDeck,
        track: AudioTrack,
        isFirstTrackOfStation: Boolean,
        specialFadeInOverrideMs: Long?,
        duckToHalfVolume: Boolean
    ) {
        when {
            track.isNoFadeType -> {
                deck.setVolumeImmediate(NEWS_AND_HELLO_VOLUME)
            }
            track.isJingleTrack -> {
                deck.setVolumeImmediate(0.0f)
                deck.fadeIn(1500L)
            }
            track.isMusicTrack || (isFirstTrackOfStation && !track.isDjTalkTrack) -> {
                deck.setVolumeImmediate(0.0f)
                val musicFadeInMs = specialFadeInOverrideMs ?: (if (track.isSpecialTrack) 1000L else 4000L)
                if (duckToHalfVolume && !track.isSpecialTrack) {
                    duckedDeck = deck
                    deck.fadeIn(musicFadeInMs, targetVolume = 0.5f)
                } else {
                    deck.fadeIn(musicFadeInMs)
                }
            }
            else -> {
                deck.setVolumeImmediate(1.0f)
            }
        }
    }

    /** Interrompe abruptamente qualquer reprodução em ambos os decks (usado ao trocar de estação manualmente). */
    fun hardStopBoth() {
        deckA.stopAndClear()
        deckB.stopAndClear()
        duckedDeck = null
    }

    /** Sobe o volume do deck "duckado" de volta ao máximo (ex: quando o anúncio que estava por cima termina). */
    fun rampDuckedDeckToFull(durationMs: Long = 1500L) {
        val deck = duckedDeck ?: return
        deck.fadeIn(durationMs, targetVolume = 1.0f, fromVolume = deck.volume)
        duckedDeck = null
    }

    fun release() {
        deckA.release()
        deckB.release()
    }
}
