package com.example.radioplayer.service

import android.os.Bundle
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** Ações que a rádio expõe via SessionCommand customizado, separadas da UI de MediaSession propriamente dita. */
interface RadioSessionActions {
    fun onSwitchStation(stationId: String)
    fun onSwitchGame(gameFolder: String)
    fun onTuneStation(gameFolder: String, stationId: String)
    fun onSkipNext()
    fun onSetStaticEnabled(enabled: Boolean)
    fun onSetStaticVolume(volume: Float)
}

/**
 * Responsabilidade única: traduzir os SessionCommand customizados recebidos
 * pelo MediaSession em chamadas para o RadioSessionActions. Extraído do
 * `mediaSessionCallback` que antes vivia como um `object` anônimo dentro do
 * RadioMediaService.
 */
class RadioSessionCallback(private val actions: RadioSessionActions) : MediaSession.Callback {

    override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
        val connectionResult = super.onConnect(session, controller)
        val availableCommands = connectionResult.availableSessionCommands.buildUpon()
            .add(SessionCommand("SWITCH_STATION", Bundle.EMPTY))
            .add(SessionCommand("SWITCH_GAME", Bundle.EMPTY))
            .add(SessionCommand("TUNE_STATION", Bundle.EMPTY))
            .add(SessionCommand("SKIP_NEXT", Bundle.EMPTY))
            .add(SessionCommand("SET_STATIC_ENABLED", Bundle.EMPTY))
            .add(SessionCommand("SET_STATIC_VOLUME", Bundle.EMPTY))
            .build()
        return MediaSession.ConnectionResult.accept(availableCommands, connectionResult.availablePlayerCommands)
    }

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle
    ): ListenableFuture<SessionResult> {
        when (customCommand.customAction) {
            "SWITCH_STATION" -> args.getString("STATION_ID")?.let { actions.onSwitchStation(it) }
            "SWITCH_GAME" -> args.getString("GAME_FOLDER")?.let { actions.onSwitchGame(it) }
            "TUNE_STATION" -> {
                val game = args.getString("GAME_FOLDER")
                val station = args.getString("STATION_ID")
                if (game != null && station != null) actions.onTuneStation(game, station)
            }
            "SKIP_NEXT" -> actions.onSkipNext()
            "SET_STATIC_ENABLED" -> actions.onSetStaticEnabled(args.getBoolean("ENABLED", true))
            "SET_STATIC_VOLUME" -> actions.onSetStaticVolume(args.getFloat("VOLUME", 0.75f))
        }
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }
}
