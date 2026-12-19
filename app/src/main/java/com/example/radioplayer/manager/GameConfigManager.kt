package com.example.radioplayer.manager

import android.content.Context
import androidx.core.graphics.toColorInt
import com.example.radioplayer.models.GameColors
import org.json.JSONObject
import java.io.IOException

/**
 * Responsabilidade única: descobrir quais "jogos" (pastas raiz) existem nos
 * assets e ler o `general/config.json` de cada um (fonte, cores, estilo do
 * seletor de estação).
 *
 * Antes essa lógica (getAvailableGames, isGameFolder, getGameFontAssetPath,
 * getGameColors, isValidHexColor) vivia dentro do RadioStationFactory,
 * misturada com a lógica de montagem de estações — que é uma responsabilidade
 * bem diferente (dados de reprodução vs. configuração visual/estrutural).
 */
object GameConfigManager {

    const val DEFAULT_GAME_FOLDER = "GTA San Andreas"

    fun getAvailableGames(context: Context): List<String> {
        val assetManager = context.assets
        val rootItems = try {
            assetManager.list("") ?: emptyArray()
        } catch (e: IOException) {
            emptyArray()
        }
        return rootItems.filter { item -> isGameFolder(context, item) }.sorted()
    }

    fun getDefaultGameFolder(availableGames: List<String>): String {
        return availableGames.firstOrNull { it.equals(DEFAULT_GAME_FOLDER, ignoreCase = true) }
            ?: availableGames.firstOrNull()
            ?: DEFAULT_GAME_FOLDER
    }

    private fun isGameFolder(context: Context, folderName: String): Boolean {
        val assetManager = context.assets
        return try {
            val subItems = assetManager.list(folderName) ?: return false
            if (!subItems.contains("general")) return false

            subItems.any { sub ->
                val subSubItems = assetManager.list("$folderName/$sub") ?: emptyArray()
                subSubItems.contains("logo.png")
            }
        } catch (e: IOException) {
            false
        }
    }

    fun getGameFontAssetPath(context: Context, gameFolder: String): String? {
        val assetManager = context.assets
        return try {
            val configPath = "$gameFolder/general/config.json"
            val jsonString = assetManager.open(configPath).bufferedReader().use { it.readText() }
            val jsonObject = JSONObject(jsonString)

            val fontFileName = if (jsonObject.has("fontFamily")) {
                jsonObject.getString("fontFamily")
            } else {
                null
            } ?: return null

            val fontPath = "$gameFolder/general/fonts/$fontFileName"

            val fontsDirFiles = assetManager.list("$gameFolder/general/fonts") ?: emptyArray()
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
        val assetManager = context.assets
        return try {
            val configPath = "$gameFolder/general/config.json"
            val jsonString = assetManager.open(configPath).bufferedReader().use { it.readText() }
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
