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
import com.example.radioplayer.manager.GameConfigManager
import com.example.radioplayer.manager.RadioPlaybackManager
import com.example.radioplayer.manager.RadioStationFactory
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
import kotlin.random.Random

/**
 * Ponto de entrada Android (MediaSessionService). Depois do refactor, essa
 * classe só faz "orquestração": liga os componentes da camada `player`
 * (DualDeckEngine, StaticNoiseEngine, CrossfadeScheduler, ArtworkProvider,
 * MediaItemFactory) e o RadioPlaybackManager, e reage a eventos do Android
 * (ciclo de vida do Service, callbacks de MediaSession, listeners do
 * ExoPlayer). Toda a lógica de "como" fazer fade, crossfade, static, etc.
 * mora nas classes dedicadas.
 */
class RadioMediaService : MediaSessionService(), RadioSessionActions, CrossfadeListener {

    private lateinit var dualDeck: DualDeckEngine
    private lateinit var staticEngine: StaticNoiseEngine
    private lateinit var artworkProvider: ArtworkProvider
    private lateinit var crossfadeScheduler: CrossfadeScheduler

    private var mediaSession: MediaSession? = null
    private var playbackManager: RadioPlaybackManager? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    private var isFirstTrackOfStation = false
    private var isTuningTransition = false
    private var pendingStationId: String? = null
    private var pendingGameFolder: String? = null
    private var currentGameFolder: String = ""
    private var isDjFollowingAd = false
    private var isPreparingTrack = false

    private val specialBlendAfterAdMs = 2000L

    override fun onCreate() {
        super.onCreate()

        val exoA = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            setHandleAudioBecomingNoisy(true)
        }
        val exoB = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            setHandleAudioBecomingNoisy(true)
        }
        val exoStatic = ExoPlayer.Builder(this).build()

        dualDeck = DualDeckEngine(exoA, exoB, serviceScope)
        staticEngine = StaticNoiseEngine(exoStatic, serviceScope)
        artworkProvider = ArtworkProvider(assets)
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
        currentGameFolder = availableGames.firstOrNull() ?: "GTA San Andreas"

        // Toca o estático imediatamente (não depende de nenhuma estação
        // carregada) enquanto a estação padrão é montada em background.
        playInitialStatic()
        crossfadeScheduler.start()
        staticEngine.start("$currentGameFolder/general/ruido.mp3")
        loadInitialStation()
    }

    /**
     * Escolhe o ID da estação padrão (k-dst se existir, senão a primeira)
     * olhando só os NOMES das pastas — nunca monta as estações inteiras
     * (nada de ler música/dj_talks/ads nem sondar duração de áudio) só pra
     * decidir qual estação tocar primeiro.
     */
    private fun pickDefaultStationId(gameFolder: String): String? {
        val folderIds = RadioStationFactory.listStationFolderIds(this, gameFolder)
        return folderIds.firstOrNull { it == "k-dst" } ?: folderIds.firstOrNull()
    }

    private fun loadInitialStation() {
        val gameFolder = currentGameFolder
        serviceScope.launch {
            val defaultStationId = withContext(Dispatchers.IO) { pickDefaultStationId(gameFolder) }
            val station = defaultStationId?.let {
                withContext(Dispatchers.IO) { RadioStationFactory.createFromAssets(this@RadioMediaService, gameFolder, it) }
            }
            if (station != null && gameFolder == currentGameFolder) {
                playbackManager = RadioPlaybackManager(station)
                isFirstTrackOfStation = true
            }
        }
    }

    // ---------------------------------------------------------------------
    // ExoPlayer listener (por deck)
    // ---------------------------------------------------------------------

    private fun createPlayerListener(deck: PlaybackDeck): Player.Listener {
        return object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && deck == dualDeck.duckedDeck) {
                    dualDeck.rampDuckedDeckToFull()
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

    // ---------------------------------------------------------------------
    // Static (ruído estático inicial, antes de sintonizar qualquer estação)
    // ---------------------------------------------------------------------

    private fun playInitialStatic() {
        val uri = assetUri("$currentGameFolder/general/ruido.mp3")
        val metadata = MediaMetadata.Builder()
            .setTitle("Estação não sintonizada")
            .setArtist("Ruído Estático")
            .setSubtitle("---")
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setMediaId("general_static")
            .setMediaMetadata(metadata)
            .build()

        val deck = dualDeck.activeDeck
        deck.player.repeatMode = Player.REPEAT_MODE_ONE
        deck.player.volume = 0.125f
        deck.player.setMediaItem(mediaItem)
        deck.player.prepare()
        deck.player.play()
    }

    // ---------------------------------------------------------------------
    // RadioSessionActions (comandos vindos do MediaSession/ViewModel)
    // ---------------------------------------------------------------------

    override fun onSwitchStation(stationId: String) {
        pendingStationId = stationId
        pendingGameFolder = null
        triggerTuningTransition()
    }

    override fun onSwitchGame(gameFolder: String) {
        if (gameFolder == currentGameFolder) return
        pendingGameFolder = gameFolder
        pendingStationId = null
        triggerTuningTransition()
    }

    override fun onSkipNext() {
        if (!isTuningTransition && playbackManager != null) {
            playNextTrack(isManualSkip = true)
        }
    }

    override fun onSetStaticEnabled(enabled: Boolean) {
        staticEngine.setEnabled(enabled)
    }

    override fun onSetStaticVolume(volume: Float) {
        staticEngine.setBaseVolume(volume)
    }

    // ---------------------------------------------------------------------
    // Sintonização (troca de estação/jogo)
    // ---------------------------------------------------------------------

    private fun triggerTuningTransition() {
        isTuningTransition = true
        isDjFollowingAd = false
        dualDeck.clearDucking()
        dualDeck.hardStopBoth()

        dualDeck.deckA.player.volume = 0.15f
        dualDeck.deckB.player.volume = 0.15f

        playTuningEffects()
    }

    private fun playTuningEffects() {
        val fxSequence = listOf(
            "$currentGameFolder/general/sintonizando1.mp3",
            "$currentGameFolder/general/sintonizando2.mp3"
        ).shuffled()

        val mediaItems = fxSequence.mapIndexed { index, path ->
            MediaItem.Builder()
                .setUri(assetUri(path))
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

    /**
     * Carrega a estação pendente (destino de uma troca de estação/jogo) de
     * forma assíncrona. O trabalho pesado de IO — listar pastas de estação,
     * abrir station_info.json, enumerar música/dj_talks/jingles/ads e sondar
     * duração de cada dj_talk — roda em Dispatchers.IO; só a promoção final
     * do RadioPlaybackManager e o playNextTrack() voltam pra Main, que é
     * onde o ExoPlayer precisa ser mexido.
     *
     * Isso também garante que, enquanto o efeito de sintonização toca, só a
     * estação de destino é carregada na memória — a estação antiga (e o jogo
     * antigo inteiro, se for troca de jogo) fica sem referência assim que
     * playbackManager é substituído, e vira lixo pro GC coletar.
     */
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
                playbackManager = RadioPlaybackManager(newStation)
                isFirstTrackOfStation = true
                playNextTrack()
            }
        }
    }

    // ---------------------------------------------------------------------
    // CrossfadeListener (chamado pelo CrossfadeScheduler)
    // ---------------------------------------------------------------------

    override fun activeDeck(): PlaybackDeck = dualDeck.activeDeck
    override fun isTuningTransition(): Boolean = isTuningTransition
    override fun isDjFollowingAd(): Boolean = isDjFollowingAd

    override fun onFadeOutAndAdvance(durationMs: Long) {
        dualDeck.activeDeck.fadeOutInBackground(durationMs)
        playNextTrack()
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
        if (timeLeft in 1..specialBlendAfterAdMs && timeLeft > specialBlendAfterAdMs - 500) {
            isDjFollowingAd = false
            playNextTrack(specialFadeInOverrideMs = specialBlendAfterAdMs)
        }
    }

    override fun onTuningFadeComplete(durationMs: Long) {
        dualDeck.activeDeck.fadeOutInBackground(durationMs)
        isTuningTransition = false
        startPendingStation()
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

    // ---------------------------------------------------------------------
    // Reprodução da próxima faixa
    // ---------------------------------------------------------------------

    fun playNextTrack(
        isManualSkip: Boolean = false,
        specialFadeInOverrideMs: Long? = null,
        duckToHalfVolume: Boolean = false
    ) {
        if (isPreparingTrack) return
        isPreparingTrack = true

        try {
            val manager = playbackManager ?: return
            val nextTrack: AudioTrack = manager.getNextTrack()
            val station = manager.station

            if (isManualSkip) {
                dualDeck.deckA.cancelFadeIn()
                dualDeck.deckB.cancelFadeIn()
                dualDeck.activeDeck.player.pause()
                dualDeck.activeDeck.player.clearMediaItems()
                dualDeck.clearDucking()
            }

            val metadata = MediaItemFactory.buildMetadata(nextTrack, station, artworkProvider.getArtwork(station))
            val mediaItems = MediaItemFactory.buildMediaItems(nextTrack, metadata)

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

    // ---------------------------------------------------------------------
    // MediaSession plumbing
    // ---------------------------------------------------------------------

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
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        dualDeck.deckA.player.stop()
        dualDeck.deckB.player.stop()
        staticEngine.stop()
        stopSelf()
    }

    override fun onDestroy() {
        crossfadeScheduler.stop()
        serviceScope.cancel()
        dualDeck.release()
        staticEngine.release()
        mediaSession?.release()
        super.onDestroy()
    }
}