package com.example.radioplayer.manager

import android.content.Context
import com.example.radioplayer.manager.AudioDurationProbe.computeDurationMs
import com.example.radioplayer.manager.SpecialTrackBuilder.buildNewsTemplate
import com.example.radioplayer.manager.SpecialTrackBuilder.buildRadioHellos
import com.example.radioplayer.manager.SpecialTrackBuilder.buildSpecialTrack
import com.example.radioplayer.models.AudioTrack
import com.example.radioplayer.models.AudioType
import com.example.radioplayer.models.RadioStation
import com.example.radioplayer.models.RadioStationSummary
import org.json.JSONObject
import java.io.IOException

/**
 * Responsabilidade única: ler a pasta de assets de uma estação e montar um
 * RadioStation completo. Não sabe nada sobre cores, fontes ou estilo visual
 * (isso é GameConfigManager) nem sobre como montar as faixas "compostas"
 * (isso é SpecialTrackBuilder).
 */
object RadioStationFactory {

    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "aac")

    fun createFromAssets(context: Context, gameFolder: String, stationFolder: String): RadioStation? {
        val assetManager = context.assets
        val basePath = "$gameFolder/$stationFolder"
        val sharedAdsPath = "$gameFolder/general/ads"
        return try {
            val musicItems = assetManager.list("$basePath/music") ?: emptyArray()
            val djFiles = assetManager.list("$basePath/dj_talks") ?: emptyArray()
            val jingleFiles = assetManager.list("$basePath/jingles") ?: emptyArray()
            val adFiles = assetManager.list(sharedAdsPath) ?: emptyArray()

            val idPrefix = "${gameFolder.replace(" ", "_")}_$stationFolder"
            val adIdPrefix = "${gameFolder.replace(" ", "_")}_general"

            val musicTracks = musicItems.mapNotNull { itemName ->
                val extension = itemName.substringAfterLast(".", "").lowercase()
                if (extension in AUDIO_EXTENSIONS) {
                    AudioTrack(
                        id = "${idPrefix}_music_$itemName",
                        title = itemName.substringBeforeLast("."),
                        filePath = "$basePath/music/$itemName",
                        type = AudioType.MUSIC
                    )
                } else {
                    // Sem extensão de áudio -> é uma pasta = música especial (intro/mid/outro)
                    buildSpecialTrack(assetManager, idPrefix, basePath, itemName)
                }
            }

            val djTalks = djFiles.map { fileName ->
                val filePath = "$basePath/dj_talks/$fileName"
                AudioTrack(
                    id = "${idPrefix}_dj_$fileName",
                    title = "Locução",
                    filePath = filePath,
                    type = AudioType.DJ_TALK,
                    durationMs = computeDurationMs(assetManager, filePath)
                )
            }

            val jingles = jingleFiles.map { fileName ->
                AudioTrack(
                    id = "${idPrefix}_jingle_$fileName",
                    title = "Vinheta",
                    filePath = "$basePath/jingles/$fileName",
                    type = AudioType.JINGLE
                )
            }

            val ads = adFiles.map { fileName ->
                AudioTrack(
                    id = "${adIdPrefix}_ad_$fileName",
                    title = "Comercial",
                    filePath = "$sharedAdsPath/$fileName",
                    type = AudioType.AD
                )
            }

            val newsTemplate = buildNewsTemplate(assetManager, idPrefix, basePath)
            val radioHellos = buildRadioHellos(assetManager, idPrefix, basePath)

            var prettyName = stationFolder
            var stationFrequency = "89.9 FM"

            try {
                val jsonStream = assetManager.open("$basePath/station_info.json")
                val jsonString = jsonStream.bufferedReader().use { it.readText() }
                val jsonObject = JSONObject(jsonString)

                if (jsonObject.has("name")) {
                    prettyName = jsonObject.getString("name")
                }
                if (jsonObject.has("frequency")) {
                    stationFrequency = jsonObject.getString("frequency")
                }
            } catch (e: Exception) {
                println("Aviso: station_info.json não encontrado em $basePath. Usando valores padrão.")
                prettyName = stationFolder.split("_").joinToString(" ") { word ->
                    word.replaceFirstChar { it.uppercase() }
                }
            }

            RadioStation(
                id = stationFolder,
                gameFolder = gameFolder,
                name = prettyName,
                frequency = stationFrequency,
                iconPath = "$basePath/logo.png",
                musicTracks = musicTracks,
                djTalks = djTalks,
                jingles = jingles,
                ads = ads,
                newsTemplate = newsTemplate,
                radioHellos = radioHellos
            )
        } catch (e: IOException) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Lista só os NOMES das pastas de estação válidas de um jogo (tem
     * logo.png), sem abrir station_info.json nem enumerar música/dj/jingles.
     * É a operação mais barata possível pra, por exemplo, escolher a estação
     * padrão ao trocar de jogo — não precisa montar nenhuma estação completa
     * só pra saber quais IDs existem.
     */
    fun listStationFolderIds(context: Context, gameFolder: String): List<String> {
        val assetManager = context.assets
        return try {
            val items = assetManager.list(gameFolder) ?: emptyArray()
            items.filter { item ->
                if (item == "general") return@filter false
                val subItems = assetManager.list("$gameFolder/$item") ?: emptyArray()
                subItems.contains("logo.png")
            }
        } catch (e: IOException) {
            e.printStackTrace()
            emptyList()
        }
    }

    /**
     * Monta só os dados leves (nome, frequência, ícone) de cada estação de um
     * jogo, pra alimentar o seletor de estações na UI. Não enumera música,
     * dj_talks, jingles ou ads, então não sonda duração de nenhum arquivo —
     * ao contrário de createFromAssets(), que monta a estação inteira.
     */
    fun getStationSummaries(context: Context, gameFolder: String): List<RadioStationSummary> {
        val assetManager = context.assets
        return listStationFolderIds(context, gameFolder).map { stationFolder ->
            val basePath = "$gameFolder/$stationFolder"
            var prettyName = stationFolder
            var stationFrequency = "89.9 FM"

            try {
                val jsonString = assetManager.open("$basePath/station_info.json").bufferedReader().use { it.readText() }
                val jsonObject = JSONObject(jsonString)
                if (jsonObject.has("name")) prettyName = jsonObject.getString("name")
                if (jsonObject.has("frequency")) stationFrequency = jsonObject.getString("frequency")
            } catch (e: Exception) {
                prettyName = stationFolder.split("_").joinToString(" ") { word ->
                    word.replaceFirstChar { it.uppercase() }
                }
            }

            RadioStationSummary(
                id = stationFolder,
                gameFolder = gameFolder,
                name = prettyName,
                frequency = stationFrequency,
                iconPath = "$basePath/logo.png"
            )
        }
    }
}
