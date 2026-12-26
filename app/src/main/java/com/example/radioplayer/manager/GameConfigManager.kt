package com.example.radioplayer.manager

import android.content.Context
import androidx.core.graphics.toColorInt
import com.example.radioplayer.models.GameColors
import org.json.JSONObject

/**
 * Descobre os jogos disponíveis (assets do APK + pacotes importados) e lê
 * `general/config.json` (fonte, cores e estilo do seletor).
 */
object GameConfigManager {

    const val DEFAULT_GAME_FOLDER = "GTA San Andreas"

    fun getAvailableGames(context: Context): List<String> {
        val rootItems = AssetStorage.list(context, "")
        return rootItems.filter { item -> isGameFolder(context, item) }.sorted()
    }

    fun getDefaultGameFolder(availableGames: List<String>): String {
        return availableGames.firstOrNull { it.equals(DEFAULT_GAME_FOLDER, ignoreCase = true) }
            ?: availableGames.firstOrNull()
            ?: DEFAULT_GAME_FOLDER
    }

    private fun isGameFolder(context: Context, folderName: String): Boolean {
        val subItems = AssetStorage.list(context, folderName)
        if (subItems.isEmpty()) return false
        return subItems.any { sub ->
            sub != "general" && AssetStorage.exists(context, "$folderName/$sub/logo.png")
        }
    }

    fun getGameFontAssetPath(context: Context, gameFolder: String): String? {
        return try {
            val configPath = "$gameFolder/general/config.json"
            val jsonString = AssetStorage.open(context, configPath).bufferedReader().use { it.readText() }
            val jsonObject = JSONObject(jsonString)

            val fontFileName = if (jsonObject.has("fontFamily")) {
                jsonObject.getString("fontFamily")
            } else {
                null
            } ?: return null

            val fontPath = "$gameFolder/general/fonts/$fontFileName"
            val fontsDirFiles = AssetStorage.list(context, "$gameFolder/general/fonts")
            if (fontFileName !in fontsDirFiles) {
                println("Aviso: config.json de '$gameFolder' referencia '$fontFileName', mas o arquivo não foi encontrado em general/fonts/. Usando fonte padrão.")
                return null
            }

            fontPath
        } catch (e: Exception) {
            null
        }
    }

    fun getGameColors(context: Context, gameFolder: String): GameColors {
        return try {
            val configPath = "$gameFolder/general/config.json"
            val jsonString = AssetStorage.open(context, configPath).bufferedReader().use { it.readText() }
            val jsonObject = JSONObject(jsonString)

            val textColor = jsonObject.optString("textColor", GameColors.DEFAULT_TEXT_COLOR)
                .takeIf { isValidHexColor(it) } ?: GameColors.DEFAULT_TEXT_COLOR

            val accentColor = jsonObject.optString("accentColor", GameColors.DEFAULT_ACCENT_COLOR)
                .takeIf { isValidHexColor(it) } ?: GameColors.DEFAULT_ACCENT_COLOR

            val selectorStyle = jsonObject.optString("stationSelectorStyle", GameColors.DEFAULT_SELECTOR_STYLE)
                .takeIf { it == "radial" || it == "list" } ?: GameColors.DEFAULT_SELECTOR_STYLE

            GameColors(textColorHex = textColor, accentColorHex = accentColor, stationSelectorStyle = selectorStyle)
        } catch (e: Exception) {
            GameColors()
        }
    }

    private fun isValidHexColor(value: String): Boolean {
        return try {
            value.toColorInt()
            true
        } catch (e: Exception) {
            false
        }
    }
}
