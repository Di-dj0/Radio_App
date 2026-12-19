package com.example.radioplayer.player

import com.example.radioplayer.manager.StationPlaylistManager
import com.example.radioplayer.models.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

interface CrossfadeListener {
    fun activeDeck(): PlaybackDeck?
    fun isTuningTransition(): Boolean
    fun isDjFollowingAd(): Boolean
    fun onFadeOutAndAdvance(durationMs: Long, isDrastic: Boolean = false)
    fun onAdvance()
    fun onDuckAndAdvance()
    fun onAdvanceWithFadeIn(fadeInMs: Long)
    fun onAdToSpecialBlend(timeLeft: Long)
    fun onTuningFadeComplete(durationMs: Long)
    fun onPlayVoiceOverlay(filePath: String)
    fun currentTrack(): AudioTrack?
}

class CrossfadeScheduler(
    private val scope: CoroutineScope,
    private val playbackManager: () -> StationPlaylistManager?,
    private val listener: CrossfadeListener
) {
    private var job: Job? = null
    private val djToMusicOverlapMs = 2500L
    private val longDjExitOverlapMs = 2500L
    private val longDjToSpecialOverlapMs = 1250L

    private var lastOverlayTrack: AudioTrack? = null
    private var introTriggeredForCurrent = false
    private var outroTriggeredForCurrent = false

    private var lastTransitionTrack: AudioTrack? = null
    private var lastTransitionMediaId: String? = null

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

        val currentPosition = deck.currentPosition
        val timeLeft = deck.duration - currentPosition
        val mediaId = deck.currentMediaId
        val currentTrack = listener.currentTrack()

        if (listener.isTuningTransition() && mediaId.contains("general_tuning")) {
            if (!deck.hasNextMediaItem) {
                triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..1500) {
                    listener.onTuningFadeComplete(1250L)
                }
            }
            return
        }

        val nextTrack: AudioTrack? = playbackManager()?.peekNextTrack()

        checkGtaSongOverlays(deck, currentTrack, currentPosition)

        when {
            mediaId.contains("_music_") || mediaId.contains("_special_") ->
                handleMusicPlaying(deck, mediaId, timeLeft, currentTrack, nextTrack)
            mediaId.contains("_djlong_") ->
                handleLongSoloDjPlaying(currentTrack, mediaId, timeLeft, nextTrack)
            mediaId.contains("_dj_") ->
                handleDjPlaying(currentTrack, mediaId, timeLeft, nextTrack)
            mediaId.contains("_jingle") ->
                triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..300) { listener.onAdvance() }
            mediaId.contains("_newsblock") || mediaId.contains("_news_") -> Unit
            mediaId.contains("_radiohello_") || mediaId.contains("radio_hello_") ->
                triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..300) { listener.onAdvance() }
        }
    }

    private fun triggerTransitionOnce(
        track: AudioTrack?,
        mediaId: String,
        condition: Boolean,
        action: () -> Unit
    ) {
        if (!condition) return
        if (lastTransitionTrack === track && lastTransitionMediaId == mediaId) return
        lastTransitionTrack = track
        lastTransitionMediaId = mediaId
        action()
    }

    private fun checkGtaSongOverlays(
        deck: PlaybackDeck,
        track: AudioTrack?,
        currentPosition: Long
    ) {
        if (track == null || !track.isOverlayTrack) return

        if (lastOverlayTrack !== track) {
            lastOverlayTrack = track
            introTriggeredForCurrent = false
            outroTriggeredForCurrent = false
        }

        val duration = deck.duration

        // 1. Dispara a Intro (aos 2 segundos da música)
        if (!introTriggeredForCurrent && !track.introOptions.isNullOrEmpty()) {
            if (currentPosition in 2000L..2600L) {
                introTriggeredForCurrent = true
                val introPath = track.introOptions.randomOrNull()
                if (!introPath.isNullOrBlank()) {
                    listener.onPlayVoiceOverlay(introPath)
                }
            }
        }

        // 2. Dispara o Outro (calculado com base na duração real do player)
        val outroTrack = track.outroTrack
        if (!outroTriggeredForCurrent && outroTrack != null && duration > 0L) {
            val outroDuration = outroTrack.durationMs ?: 8000L
            val outroStart = duration - (outroDuration + 2000L)
            if (outroStart > 0L && currentPosition in outroStart..(outroStart + 600L)) {
                outroTriggeredForCurrent = true
                if (outroTrack.filePath.isNotBlank()) {
                    listener.onPlayVoiceOverlay(outroTrack.filePath)
                }
            }
        }
    }

    private fun handleMusicPlaying(
        deck: PlaybackDeck,
        mediaId: String,
        timeLeft: Long,
        currentTrack: AudioTrack?,
        nextTrack: AudioTrack?
    ) {
        if (deck.hasNextMediaItem) return

        val isMultiSegmentOutro = deck.mediaItemCount > 1 &&
            mediaId.substringAfterLast("_seg_", "").lowercase().contains("outro")

        val nextIsJingle = nextTrack?.isJingleTrack == true
        val nextIsAd = nextTrack?.isAdTrack == true
        val nextIsNews = nextTrack?.isNewsTrack == true
        val nextIsRadioHello = nextTrack?.isRadioHelloTrack == true
        val nextIsShortDj = nextTrack?.isDjTalkTrack == true && nextTrack.isLongSoloDjTalk != true

        when {
            isMultiSegmentOutro -> {
                if (deck.duration <= 600L) {
                    triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..300) {
                        listener.onAdvance()
                    }
                } else {
                    val fadeMs = 2000L
                    triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..fadeMs) {
                        listener.onFadeOutAndAdvance(fadeMs, isDrastic = false)
                    }
                }
            }
            nextIsAd || nextIsNews || nextIsRadioHello -> {
                val drasticFadeMs = 400L
                triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..drasticFadeMs) {
                    listener.onFadeOutAndAdvance(drasticFadeMs, isDrastic = true)
                }
            }
            nextIsShortDj -> {
                val djDuration = nextTrack?.durationMs ?: 10000L
                val maxTrigger = (deck.duration - 1000L).coerceAtLeast(500L)
                val triggerTime = (djDuration + 2000L).coerceAtMost(15000L).coerceAtMost(maxTrigger)
                triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..triggerTime) {
                    listener.onFadeOutAndAdvance(triggerTime, isDrastic = false)
                }
            }
            nextIsJingle -> {
                if (currentTrack?.isOverlayTrack == true) {
                    triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..300) {
                        listener.onAdvance()
                    }
                } else {
                    val jingleFadeMs = 1800L
                    triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..jingleFadeMs) {
                        listener.onFadeOutAndAdvance(jingleFadeMs, isDrastic = false)
                    }
                }
            }
            else -> {
                val crossfadeMs = if (currentTrack?.isOverlayTrack == true) 500L else 4500L
                triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..crossfadeMs) {
                    listener.onFadeOutAndAdvance(crossfadeMs, isDrastic = false)
                }
            }
        }
    }

    private fun handleDjPlaying(
        currentTrack: AudioTrack?,
        mediaId: String,
        timeLeft: Long,
        nextTrack: AudioTrack?
    ) {
        val nextIsSpecialMusic = nextTrack?.isSpecialTrack == true
        val nextIsMusic = nextTrack?.isMusicTrack == true

        when {
            nextIsSpecialMusic -> if (listener.isDjFollowingAd()) listener.onAdToSpecialBlend(timeLeft)
            nextIsMusic -> triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..djToMusicOverlapMs) {
                listener.onDuckAndAdvance()
            }
            else -> triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..500) {
                listener.onAdvance()
            }
        }
    }

    private fun handleLongSoloDjPlaying(
        currentTrack: AudioTrack?,
        mediaId: String,
        timeLeft: Long,
        nextTrack: AudioTrack?
    ) {
        if (nextTrack?.isAdTrack == true) return
        if (nextTrack?.isSpecialTrack == true && !nextTrack.isOverlayTrack) return

        val overlapMs = if (nextTrack?.isSpecialTrack == true) longDjToSpecialOverlapMs else longDjExitOverlapMs
        triggerTransitionOnce(currentTrack, mediaId, timeLeft in 1..overlapMs) {
            listener.onAdvanceWithFadeIn(overlapMs)
        }
    }
}
