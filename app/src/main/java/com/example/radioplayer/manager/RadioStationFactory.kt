package com.example.radioplayer.manager

import android.content.Context
import android.content.res.AssetManager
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

object RadioStationFactory {

    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "aac")

    fun createFromAssets(context: Context, gameFolder: String, stationFolder: String): RadioStation? {
        val assetManager = context.assets
        val basePath = "$gameFolder/$stationFolder"
        val sharedAdsPath = "$gameFolder/general/ads"
        val sharedNewsPath = "$gameFolder/general/news"

        return try {
            val isGtaV = gameFolder.contains("GTA V", ignoreCase = true)

            val musicItems = (assetManager.list("$basePath/music") ?: emptyArray()).sorted()
            val jingleFiles = listAudioFiles(assetManager, "$basePath/jingles")
            val adFiles = listAudioFiles(assetManager, sharedAdsPath)

            val djTracks = mutableListOf<AudioTrack>()
            val idPrefix = "${gameFolder.replace(" ", "_")}_$stationFolder"
            val adIdPrefix = "${gameFolder.replace(" ", "_")}_general"

            if (isGtaV) {
                val djSubFolders = listOf("mono", "outro_ads", "outro_general", "outro_news")
                for (subFolder in djSubFolders) {
                    val subPath = "$basePath/dj/$subFolder"
                    for (fileName in listAudioFiles(assetManager, subPath)) {
                        val filePath = "$subPath/$fileName"
                        djTracks.add(
                            AudioTrack(
                                id = "${idPrefix}_dj_${subFolder}_$fileName",
                                title = "Locução ($subFolder)",
                                filePath = filePath,
                                type = AudioType.DJ_TALK,
                                durationMs = computeDurationMs(assetManager, filePath)
                            )
                        )
                    }
                }
            } else {
                for (fileName in listAudioFiles(assetManager, "$basePath/dj_talks")) {
                    val filePath = "$basePath/dj_talks/$fileName"
                    djTracks.add(
                        AudioTrack(
                            id = "${idPrefix}_dj_$fileName",
                            title = "Locução",
                            filePath = filePath,
                            type = AudioType.DJ_TALK,
                            durationMs = computeDurationMs(assetManager, filePath)
                        )
                    )
                }
            }

            // Tratamento das músicas (suporte a arquivos soltos ou pastas de Special Tracks)
            val musicTracks = musicItems.mapNotNull { itemName ->
                val extension = itemName.substringAfterLast(".", "").lowercase()
                if (extension in AUDIO_EXTENSIONS) {
                    val filePath = "$basePath/music/$itemName"
                    AudioTrack(
                        id = "${idPrefix}_music_$itemName",
                        title = itemName.substringBeforeLast("."),
                        filePath = filePath,
                        type = AudioType.MUSIC,
                        durationMs = computeDurationMs(assetManager, filePath)
                    )
                } else {
                    buildSpecialTrack(assetManager, idPrefix, basePath, itemName, isOverlayTrack = isGtaV)
                }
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

            // Carrega todos os clipes de notícias compartilhadas (GTA V) ou o template composto da estação (Fallout)
            val sharedNewsFiles = listAudioFiles(assetManager, sharedNewsPath)
            val newsTracks = sharedNewsFiles.map { fileName ->
                val newsPath = "$sharedNewsPath/$fileName"
                AudioTrack(
                    id = "${adIdPrefix}_news_$fileName",
                    title = "Noticiário",
                    filePath = newsPath,
                    type = AudioType.NEWS_BLOCK,
                    durationMs = computeDurationMs(assetManager, newsPath)
                )
            }
            val newsTemplate = if (newsTracks.isEmpty()) {
                buildNewsTemplate(assetManager, idPrefix, basePath)
            } else {
                null
            }

            val (prettyName, stationFrequency) = readStationInfo(assetManager, basePath, stationFolder)

            RadioStation(
                id = stationFolder,
                gameFolder = gameFolder,
                name = prettyName,
                frequency = stationFrequency,
                iconPath = "$basePath/logo.png",
                musicTracks = musicTracks,
                djTalks = djTracks,
                jingles = jingles,
                ads = ads,
                newsTemplate = newsTemplate,
                newsTracks = newsTracks,
                radioHellos = buildRadioHellos(assetManager, idPrefix, basePath)
            )
        } catch (e: IOException) {
            e.printStackTrace()
            null
        }
    }

    private fun listAudioFiles(assetManager: AssetManager, path: String): List<String> {
        return (assetManager.list(path) ?: emptyArray())
            .filter { it.substringAfterLast(".", "").lowercase() in AUDIO_EXTENSIONS }
            .sorted()
    }

    private fun readStationInfo(assetManager: AssetManager, basePath: String, stationFolder: String): Pair<String, String> {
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
        return prettyName to stationFrequency
    }

    fun listStationFolderIds(context: Context, gameFolder: String): List<String> {
        val assetManager = context.assets
        return try {
            val items = assetManager.list(gameFolder) ?: emptyArray()
            items.filter { item ->
                if (item == "general") return@filter false
                val subItems = assetManager.list("$gameFolder/$item") ?: emptyArray()
                subItems.contains("logo.png")
            }.sorted()
        } catch (e: IOException) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun getStationSummaries(context: Context, gameFolder: String): List<RadioStationSummary> {
        val assetManager = context.assets
        return listStationFolderIds(context, gameFolder).map { stationFolder ->
            val basePath = "$gameFolder/$stationFolder"
            val (prettyName, stationFrequency) = readStationInfo(assetManager, basePath, stationFolder)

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