package com.example.radioplayer.manager

import android.content.Context

/**
 * Persiste preferências leves do usuário (último jogo/estação e configuração
 * de estática) para restaurar o estado ao reabrir o app.
 */
object RadioPreferences {

    private const val PREFS_NAME = "radio_player_prefs"
    private const val KEY_LAST_GAME = "last_game"
    private const val KEY_LAST_STATION = "last_station"
    private const val KEY_STATIC_ENABLED = "static_enabled"
    private const val KEY_STATIC_VOLUME = "static_volume"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getLastGame(context: Context): String? = prefs(context).getString(KEY_LAST_GAME, null)

    fun getLastStationId(context: Context): String? = prefs(context).getString(KEY_LAST_STATION, null)

    fun saveLastSelection(context: Context, gameFolder: String, stationId: String) {
        prefs(context).edit()
            .putString(KEY_LAST_GAME, gameFolder)
            .putString(KEY_LAST_STATION, stationId)
            .apply()
    }

    fun isStaticEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_STATIC_ENABLED, true)

    fun setStaticEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_STATIC_ENABLED, enabled).apply()
    }

    fun getStaticVolume(context: Context): Float = prefs(context).getFloat(KEY_STATIC_VOLUME, 0.75f).coerceIn(0f, 1f)

    fun setStaticVolume(context: Context, volume: Float) {
        prefs(context).edit().putFloat(KEY_STATIC_VOLUME, volume.coerceIn(0f, 1f)).apply()
    }
}
