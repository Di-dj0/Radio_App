package com.example.radioplayer.service

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.radioplayer.manager.AssetStorage
import com.example.radioplayer.manager.GameConfigManager
import com.example.radioplayer.manager.RadioPreferences
import com.example.radioplayer.manager.RadioStationFactory
import com.example.radioplayer.manager.StationPlaylistManager
import com.example.radioplayer.models.AudioTrack
import com.example.radioplayer.models.RadioStation
import com.example.radioplayer.player.ArtworkProvider
import com.example.radioplayer.player.CrossfadeListener
import com.example.radioplayer.player.CrossfadeScheduler
import com.example.radioplayer.player.DualDeckEngine
import com.example.radioplayer.player.MediaItemFactory
import com.example.radioplayer.player.PlaybackDeck
import com.example.radioplayer.player.StaticNoiseEngine
import com.example.radioplayer.player.assetUri
import com.example.radioplayer.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RadioMediaService : MediaSessionService(), RadioSessionActions, CrossfadeListener {

    private lateinit var dualDeck: DualDeckEngine
    private lateinit var staticEngine: StaticNoiseEngine
    private lateinit var artworkProvider: ArtworkProvider
    private lateinit var crossfadeScheduler: CrossfadeScheduler
    private lateinit var exoOverlay: ExoPlayer // ✨ Player secundário exclusivo para vozes de Intro e Outro simultâneas

    private var mediaSession: MediaSession? = null
    private var playbackManager: StationPlaylistManager? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    private var isFirstTrackOfStation = false
    private var isTuningTransition = false
    private var pendingStationId: String? = null
    private var pendingGameFolder: String? = null
    private var currentGameFolder: String = ""
    private var isDjFollowingAd = false
    private var isPreparingTrack = false
    private var hasStartedRadio = false
    private var currentTrack: AudioTrack? = null

    private val specialBlendAfterAdMs = 2000L

    override fun onCreate() {
        super.onCreate()

        val exoA = buildRadioPlayer(repeatOff = true)
        val exoB = buildRadioPlayer(repeatOff = true)
        val exoStatic = buildRadioPlayer(repeatOff = false)
        exoOverlay = buildRadioPlayer(repeatOff = false)

        dualDeck = DualDeckEngine(exoA, exoB, serviceScope)
        staticEngine = StaticNoiseEngine(exoStatic, serviceScope)

        staticEngine.onStaticVolumeChanged = { currentStaticVolume ->
            // O ruído é avaliado até o limite de 75% (0.75). A música cai no máximo até 50% (escala 0.5).
            val clampedStatic = currentStaticVolume.coerceIn(0f, 0.75f)
            val musicVolumeScale = 1.0f - (clampedStatic / 0.75f) * 0.5f
            dualDeck.setStaticVolumeScale(musicVolumeScale)
        }

        artworkProvider = ArtworkProvider(this)
        crossfadeScheduler = CrossfadeScheduler(serviceScope, { playbackManager }, this)

        exoA.addListener(createPlayerListener(dualDeck.deckA))
        exoB.addListener(createPlayerListener(dualDeck.deckB))

        val pendingIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, getForwardingPlayer(dualDeck.activeDeck.player))
            .setSessionActivity(pendingIntent)
            .setCallback(RadioSessionCallback(this))
            .build()

        val availableGames = GameConfigManager.getAvailableGames(this)
        val savedGame = RadioPreferences.getLastGame(this)?.takeIf { it in availableGames }
        currentGameFolder = savedGame ?: GameConfigManager.getDefaultGameFolder(availableGames)

        staticEngine.setIntensityCeiling(RadioPreferences.getStaticVolume(this))
        if (!RadioPreferences.isStaticEnabled(this)) {
            staticEngine.setEnabled(false)
        }

        crossfadeScheduler.start()
        loadInitialStation()
    }

    private fun buildRadioPlayer(repeatOff: Boolean): ExoPlayer {
        return ExoPlayer.Builder(this).build().apply {
            if (repeatOff) repeatMode = Player.REPEAT_MODE_OFF
            setHandleAudioBecomingNoisy(true)
        }
    }

    private fun resolveGeneralAudioPath(gameFolder: String, fileName: String): String {
        val candidate = "$gameFolder/general/$fileName"
        return if (AssetStorage.exists(this, candidate)) {
            candidate
        } else {
            "${GameConfigManager.DEFAULT_GAME_FOLDER}/general/$fileName"
        }
    }

    private fun ensureStaticStarted(gameFolder: String = currentGameFolder) {
        if (!hasStartedRadio) {
            hasStartedRadio = true
            staticEngine.start(this, resolveGeneralAudioPath(gameFolder, "ruido.mp3"))
        }
    }

    private fun pickDefaultStationId(gameFolder: String): String? {
        val folderIds = RadioStationFactory.listStationFolderIds(this, gameFolder)
        val savedStation = RadioPreferences.getLastStationId(this)?.takeIf { it in folderIds }
        return savedStation ?: folderIds.firstOrNull { it == "k-dst" } ?: folderIds.firstOrNull()
    }

    private fun loadInitialStation() {
        val gameFolder = currentGameFolder
        serviceScope.launch {
            val defaultStationId = withContext(Dispatchers.IO) { pickDefaultStationId(gameFolder) }
            val station = defaultStationId?.let {
                withContext(Dispatchers.IO) { RadioStationFactory.createFromAssets(this@RadioMediaService, gameFolder, it) }
            }
            if (station != null && gameFolder == currentGameFolder) {
                playbackManager = StationPlaylistManager.create(gameFolder, station)
                isFirstTrackOfStation = true
            }
        }
    }

    private fun createPlayerListener(deck: PlaybackDeck): Player.Listener {
        return object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && dualDeck.duckedDeck != null) {
                    if (deck != dualDeck.duckedDeck) {
                        dualDeck.rampDuckedDeckToFull()
                    } else {
                        dualDeck.clearDucking()
                    }
                }

                if (deck != dualDeck.activeDeck) return

                if (playbackState == Player.STATE_READY) {
                    handleTrackReady(deck)
                }

                if (playbackState == Player.STATE_ENDED) {
                    handleTrackEnded(deck)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (deck != dualDeck.activeDeck) return

                if (!isPlaying) {
                    dualDeck.otherDeck().player.pause()
                    if (exoOverlay.isPlaying) exoOverlay.pause()
                    staticEngine.pause()
                } else {
                    staticEngine.resumeIfEnabled()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (deck != dualDeck.activeDeck) return
                println("ERRO DA RÁDIO: Arquivo falhou -> ${error.message}")
                playNextTrack()
            }
        }
    }

    private fun handleTrackReady(deck: PlaybackDeck) {
        val currentMediaId = deck.currentMediaId
        val isRadioHello = currentMediaId.contains("radio_hello_") || currentMediaId.contains("radiohello")

        if (isFirstTrackOfStation && !isRadioHello) {
            isFirstTrackOfStation = false
            val skipRandomSeek = currentMediaId.contains("_intro") || currentMediaId.endsWith("_seg_0")
            if (!skipRandomSeek) seekToRandomPositionIfLongEnough(deck)
        }
    }

    private fun handleTrackEnded(deck: PlaybackDeck) {
        if (isTuningTransition) {
            isTuningTransition = false
            startPendingStation()
            return
        }
        val endedMediaId = deck.currentMediaId
        if (endedMediaId.contains("_ad_")) {
            handleAdEnded()
        } else {
            playNextTrack()
        }
    }

    private fun seekToRandomPositionIfLongEnough(deck: PlaybackDeck) {
        val duration = deck.duration
        if (duration <= 0L) return

        if (duration > 60000L) {
            val minBound = 10000L
            val maxBound = duration - 30000L
            deck.player.seekTo((minBound..maxBound).random())
        } else if (duration > 10000L) {
            val minBound = 2000L
            val maxBound = duration - 3000L
            deck.player.seekTo((minBound..maxBound).random())
        }
    }

    override fun onSwitchStation(stationId: String) {
        ensureStaticStarted()
        pendingStationId = stationId
        pendingGameFolder = null
        triggerTuningTransition()
    }

    override fun onSwitchGame(gameFolder: String) {
        if (gameFolder == currentGameFolder && hasStartedRadio) return
        ensureStaticStarted(gameFolder)
        pendingGameFolder = gameFolder
        pendingStationId = null
        triggerTuningTransition(gameFolder)
    }

    override fun onTuneStation(gameFolder: String, stationId: String) {
        ensureStaticStarted(gameFolder)
        pendingGameFolder = gameFolder
        pendingStationId = stationId
        triggerTuningTransition(gameFolder)
    }

    override fun onSkipNext() {
        if (!isTuningTransition && playbackManager != null) {
            playNextTrack(isManualSkip = true)
        }
    }

    override fun onSetStaticEnabled(enabled: Boolean) {
        RadioPreferences.setStaticEnabled(this, enabled)
        staticEngine.setEnabled(enabled)
    }

    override fun onSetStaticVolume(volume: Float) {
        RadioPreferences.setStaticVolume(this, volume)
        staticEngine.setIntensityCeiling(volume)
    }

    private fun triggerTuningTransition(tuningGameFolder: String = currentGameFolder) {
        isTuningTransition = true
        isDjFollowingAd = false
        currentTrack = null
        dualDeck.clearDucking()
        dualDeck.hardStopBoth()
        exoOverlay.stop() // Interrompe qualquer voz pendente ao trocar de estação

        dualDeck.deckA.setVolumeImmediate(0.15f)
        dualDeck.deckB.setVolumeImmediate(0.15f)

        playTuningEffects(tuningGameFolder)
    }

    private fun playTuningEffects(tuningGameFolder: String) {
        val fxSequence = listOf(
            resolveGeneralAudioPath(tuningGameFolder, "sintonizando1.mp3"),
            resolveGeneralAudioPath(tuningGameFolder, "sintonizando2.mp3")
        ).shuffled()

        val mediaItems = fxSequence.mapIndexed { index, path ->
            MediaItem.Builder()
                .setUri(assetUri(this, path))
                .setMediaId("general_tuning_$index")
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Buscando Sinal...")
                        .setArtist("Sintonizando...")
                        .setSubtitle("⚡ AM/FM")
                        .build()
                )
                .build()
        }

        val deck = dualDeck.activeDeck
        deck.player.setMediaItems(mediaItems)
        deck.player.prepare()
        deck.player.play()
    }

    private fun startPendingStation() {
        val targetGameFolder = pendingGameFolder ?: currentGameFolder
        val requestedStationId = pendingStationId
        pendingGameFolder = null
        pendingStationId = null

        serviceScope.launch {
            val stationId = requestedStationId
                ?: withContext(Dispatchers.IO) { pickDefaultStationId(targetGameFolder) }
                ?: return@launch

            val newStation = withContext(Dispatchers.IO) {
                RadioStationFactory.createFromAssets(this@RadioMediaService, targetGameFolder, stationId)
            }

            if (newStation != null) {
                currentGameFolder = targetGameFolder
                RadioPreferences.saveLastSelection(this@RadioMediaService, targetGameFolder, stationId)
                playbackManager = StationPlaylistManager.create(targetGameFolder, newStation)

                isFirstTrackOfStation = true
                playNextTrack()
            }
        }
    }

    // --- CrossfadeListener Implementation ---
    override fun activeDeck(): PlaybackDeck = dualDeck.activeDeck
    override fun isTuningTransition(): Boolean = isTuningTransition
    override fun isDjFollowingAd(): Boolean = isDjFollowingAd

    override fun onFadeOutAndAdvance(durationMs: Long, isDrastic: Boolean) {
        dualDeck.activeDeck.fadeOutInBackground(durationMs, isDrastic)
        playNextTrack(specialFadeInOverrideMs = durationMs)
    }

    override fun onAdvance() {
        playNextTrack()
    }

    override fun onDuckAndAdvance() {
        playNextTrack(duckToHalfVolume = true)
    }

    override fun onAdvanceWithFadeIn(fadeInMs: Long) {
        playNextTrack(specialFadeInOverrideMs = fadeInMs)
    }

    override fun onAdToSpecialBlend(timeLeft: Long) {
        if (timeLeft in 1..specialBlendAfterAdMs) {
            isDjFollowingAd = false
            playNextTrack(specialFadeInOverrideMs = specialBlendAfterAdMs)
        }
    }

    override fun onTuningFadeComplete(durationMs: Long) {
        dualDeck.activeDeck.fadeOutInBackground(durationMs)
        isTuningTransition = false
        startPendingStation()
    }

    override fun onPlayVoiceOverlay(filePath: String) {
        try {
            val mediaItem = MediaItem.Builder()
                .setUri(assetUri(this, filePath))
                .setMediaId("overlay_voice_${System.currentTimeMillis()}")
                .build()
            exoOverlay.setMediaItem(mediaItem)
            exoOverlay.prepare()
            exoOverlay.volume = 1.0f
            exoOverlay.play()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun handleAdEnded() {
        val nextTrack = playbackManager?.peekNextTrack()
        val nextWasShortDj = nextTrack?.isDjTalkTrack == true && nextTrack.isLongSoloDjTalk != true

        playNextTrack()

        if (nextWasShortDj) {
            val upcomingAfterDj = playbackManager?.peekNextTrack()
            val upcomingIsSpecial = upcomingAfterDj?.isSpecialTrack == true

            if (!upcomingIsSpecial) {
                playNextTrack(duckToHalfVolume = true)
            } else {
                isDjFollowingAd = true
            }
        }
    }

    fun playNextTrack(
        isManualSkip: Boolean = false,
        specialFadeInOverrideMs: Long? = null,
        duckToHalfVolume: Boolean = false
    ) {
        if (isPreparingTrack) return
        isPreparingTrack = true

        try {
            exoOverlay.stop() // Para qualquer voz residual do overlay ao avançar de faixa
            isDjFollowingAd = false
            val manager = playbackManager ?: return
            val nextTrack: AudioTrack = manager.getNextTrack()
            currentTrack = nextTrack
            val station = manager.station

            if (isManualSkip) {
                dualDeck.deckA.cancelFadeIn()
                dualDeck.deckB.cancelFadeIn()
                dualDeck.activeDeck.player.pause()
                dualDeck.activeDeck.player.clearMediaItems()
                dualDeck.clearDucking()
            }

            val metadata = MediaItemFactory.buildMetadata(nextTrack, station, artworkProvider.getArtwork(station))
            val mediaItems = MediaItemFactory.buildMediaItems(this, nextTrack, metadata)

            if (mediaItems.isEmpty()) {
                println("Unable to play track ${nextTrack.id}: No valid file path or segments found.")
                return
            }

            val nextDeck = dualDeck.playOnInactiveDeck(
                track = nextTrack,
                mediaItems = mediaItems,
                isFirstTrackOfStation = isFirstTrackOfStation,
                specialFadeInOverrideMs = specialFadeInOverrideMs,
                duckToHalfVolume = duckToHalfVolume
            )

            mediaSession?.player = getForwardingPlayer(nextDeck.player)
        } finally {
            isPreparingTrack = false
        }
    }

    override fun currentTrack(): AudioTrack? = currentTrack

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    @OptIn(UnstableApi::class)
    private fun getForwardingPlayer(player: ExoPlayer): ForwardingPlayer {
        return object : ForwardingPlayer(player) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .remove(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun seekToNext() {
                onSkipNext()
            }

            override fun seekToNextMediaItem() {
                onSkipNext()
            }

            override fun play() {
                if (currentTrack == null && !isTuningTransition && playbackManager != null) {
                    ensureStaticStarted()
                    playNextTrack()
                } else {
                    super.play()
                }
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        dualDeck.deckA.player.stop()
        dualDeck.deckB.player.stop()
        staticEngine.stop()
        exoOverlay.stop()
        stopSelf()
    }

    override fun onDestroy() {
        crossfadeScheduler.stop()
        serviceScope.cancel()
        dualDeck.release()
        staticEngine.release()
        exoOverlay.release()
        mediaSession?.release()
        super.onDestroy()
    }
}