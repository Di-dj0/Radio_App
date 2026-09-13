package com.example.radioplayer.player

import com.example.radioplayer.manager.RadioPlaybackManager
import com.example.radioplayer.models.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

interface CrossfadeListener {
    fun activeDeck(): PlaybackDeck?
    fun isTuningTransition(): Boolean
    fun isDjFollowingAd(): Boolean
    fun onFadeOutAndAdvance(durationMs: Long)
    fun onAdvance()
    fun onDuckAndAdvance()
    fun onAdvanceWithFadeIn(fadeInMs: Long)
    fun onAdToSpecialBlend(timeLeft: Long)
    fun onTuningFadeComplete(durationMs: Long)
}

class CrossfadeScheduler(
    private val scope: CoroutineScope,
    private val playbackManager: () -> RadioPlaybackManager?,
    private val listener: CrossfadeListener
) {
    private var job: Job? = null
    private val djToMusicOverlapMs = 2500L
    private val specialBlendAfterAdMs = 2000L
    private val longDjExitOverlapMs = 5000L

    fun start() {
        job?.cancel()
        job = scope.launch {
            while (isActive) {
                tick()
                delay(200)
            }
        }
    }

    fun stop() {
        job?.cancel()
    }

    private fun tick() {
        val deck = listener.activeDeck() ?: return
        if (!deck.isPlaying || deck.duration <= 0) return

        val timeLeft = deck.duration - deck.currentPosition
        val mediaId = deck.currentMediaId
        val nextTrack: AudioTrack? = playbackManager()?.peekNextTrack()

        when {
            mediaId.contains("_music_") -> handleMusicPlaying(mediaId, timeLeft, nextTrack)
            mediaId.contains("_djlong_") -> handleLongSoloDjPlaying(timeLeft)
            mediaId.contains("_dj_") -> handleDjPlaying(timeLeft, nextTrack)
            mediaId.contains("_jingle") -> if (timeLeft in 1..500) listener.onAdvance()
            mediaId.contains("_newsblock") -> Unit // deixa o ExoPlayer tocar os segmentos em sequência
            mediaId.contains("_radiohello_") || mediaId.contains("radio_hello_") ->
                if (timeLeft in 1..300) listener.onAdvance()
            listener.isTuningTransition() && mediaId.contains("general_tuning") ->
                if (timeLeft in 1..1500 && timeLeft > 1250) listener.onTuningFadeComplete(1250L)
        }
    }

    private fun handleMusicPlaying(mediaId: String, timeLeft: Long, nextTrack: AudioTrack?) {
        val lowerId = mediaId.lowercase()
        val isSpecialIntroOrMid = lowerId.contains("intro") || lowerId.contains("mid")
        val isSpecialOutro = lowerId.contains("outro")
        val nextIsLongSoloDj = nextTrack?.isLongSoloDjTalk == true
        val nextIsDj = nextTrack?.isDjTalkTrack == true && !nextIsLongSoloDj
        val nextIsJingle = nextTrack?.isJingleTrack == true

        when {
            isSpecialIntroOrMid -> Unit // aguarda o próximo segmento tocar naturalmente
            isSpecialOutro -> {
                val outroFadeMs = Random.nextLong(2000L, 3000L)
                if (timeLeft in 1..outroFadeMs && timeLeft > outroFadeMs - 500) {
                    listener.onFadeOutAndAdvance(outroFadeMs)
                }
            }
            nextIsDj -> {
                val djDuration = nextTrack?.durationMs ?: 10000L
                val triggerTime = (djDuration + 2000L).coerceAtMost(15000L)
                if (timeLeft in 1..triggerTime && timeLeft > triggerTime - 500) {
                    listener.onFadeOutAndAdvance(triggerTime)
                }
            }
            nextIsJingle -> {
                val jingleFadeMs = Random.nextLong(1700L, 2400L)
                if (timeLeft in 1..jingleFadeMs && timeLeft > jingleFadeMs - 500) {
                    listener.onFadeOutAndAdvance(jingleFadeMs)
                }
            }
            else -> {
                val fallbackFadeMs = Random.nextLong(4500L, 5500L)
                if (timeLeft in 1..fallbackFadeMs && timeLeft > fallbackFadeMs - 500) {
                    listener.onFadeOutAndAdvance(fallbackFadeMs)
                }
            }
        }
    }

    private fun handleDjPlaying(timeLeft: Long, nextTrack: AudioTrack?) {
        val nextIsSpecialMusic = nextTrack?.isSpecialTrack == true
        val nextIsMusic = nextTrack?.isMusicTrack == true

        when {
            nextIsSpecialMusic -> if (listener.isDjFollowingAd()) listener.onAdToSpecialBlend(timeLeft)
            nextIsMusic -> if (timeLeft <= djToMusicOverlapMs) listener.onDuckAndAdvance()
            else -> if (timeLeft in 1..500) listener.onAdvance()
        }
    }

    private fun handleLongSoloDjPlaying(timeLeft: Long) {
        if (timeLeft in 1..longDjExitOverlapMs && timeLeft > longDjExitOverlapMs - 500) {
            listener.onAdvanceWithFadeIn(longDjExitOverlapMs)
        }
    }
}
