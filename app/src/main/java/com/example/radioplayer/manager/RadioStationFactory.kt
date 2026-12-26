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

object RadioStationFactory {

    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "aac")

    fun createFromAssets(context: Context, gameFolder: String, stationFolder: String): RadioStation? {
        val basePath = "$gameFolder/$stationFolder"
        val sharedAdsPath = "$gameFolder/general/ads"
        val sharedNewsPath = "$gameFolder/general/news"

        return try {
            val isGtaV = gameFolder.contains("GTA V", ignoreCase = true) ||
                AssetStorage.list(context, "$basePath/dj").isNotEmpty()

            val musicItems = AssetStorage.list(context, "$basePath/music")
            val jingleFiles = listAudioFiles(context, "$basePath/jingles")
            val adFiles = listAudioFiles(context, sharedAdsPath)

            val djTracks = mutableListOf<AudioTrack>()
            val idPrefix = "${gameFolder.replace(" ", "_")}_$stationFolder"
            val adIdPrefix = "${gameFolder.replace(" ", "_")}_general"

            if (isGtaV) {
                val djSubFolders = listOf("mono", "outro_ads", "outro_general", "outro_news")
                for (subFolder in djSubFolders) {
                    val subPath = "$basePath/dj/$subFolder"
                    for (fileName in listAudioFiles(context, subPath)) {
                        val filePath = "$subPath/$fileName"
                        djTracks.add(
                            AudioTrack(
                                id = "${idPrefix}_dj_${subFolder}_$fileName",
                                title = "Locução ($subFolder)",
                                filePath = filePath,
                                type = AudioType.DJ_TALK,
                                durationMs = computeDurationMs(context, filePath)
                            )
                        )
                    }
                }
            } else {
                for (fileName in listAudioFiles(context, "$basePath/dj_talks")) {
                    val filePath = "$basePath/dj_talks/$fileName"
                    djTracks.add(
                        AudioTrack(
                            id = "${idPrefix}_dj_$fileName",
                            title = "Locução",
                            filePath = filePath,
                            type = AudioType.DJ_TALK,
                            durationMs = computeDurationMs(context, filePath)
                        )
                    )
                }
            }

            val musicTracks = musicItems.mapNotNull { itemName ->
                val extension = itemName.substringAfterLast(".", "").lowercase()
                if (extension in AUDIO_EXTENSIONS) {
                    val filePath = "$basePath/music/$itemName"
                    AudioTrack(
                        id = "${idPrefix}_music_$itemName",
                        title = itemName.substringBeforeLast("."),
                        filePath = filePath,
                        type = AudioType.MUSIC,
                        durationMs = computeDurationMs(context, filePath)
                    )
                } else {
                    buildSpecialTrack(context, idPrefix, basePath, itemName, isOverlayTrack = isGtaV)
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

            val sharedNewsFiles = listAudioFiles(context, sharedNewsPath)
            val newsTracks = sharedNewsFiles.map { fileName ->
                val newsPath = "$sharedNewsPath/$fileName"
                AudioTrack(
                    id = "${adIdPrefix}_news_$fileName",
                    title = "Noticiário",
                    filePath = newsPath,
                    type = AudioType.NEWS_BLOCK,
                    durationMs = computeDurationMs(context, newsPath)
                )
            }
            val newsTemplate = if (newsTracks.isEmpty()) {
                buildNewsTemplate(context, idPrefix, basePath)
            } else {
                null
            }

            val (prettyName, stationFrequency) = readStationInfo(context, basePath, stationFolder)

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
                radioHellos = buildRadioHellos(context, idPrefix, basePath)
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun listAudioFiles(context: Context, path: String): List<String> {
        return AssetStorage.list(context, path)
            .filter { it.substringAfterLast(".", "").lowercase() in AUDIO_EXTENSIONS }
    }

    private fun readStationInfo(context: Context, basePath: String, stationFolder: String): Pair<String, String> {
        var prettyName = stationFolder
        var stationFrequency = "89.9 FM"
        try {
            val jsonString = AssetStorage.open(context, "$basePath/station_info.json")
                .bufferedReader()
                .use { it.readText() }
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
        return AssetStorage.list(context, gameFolder).filter { item ->
            item != "general" && AssetStorage.exists(context, "$gameFolder/$item/logo.png")
        }
    }

    fun getStationSummaries(context: Context, gameFolder: String): List<RadioStationSummary> {
        return listStationFolderIds(context, gameFolder).map { stationFolder ->
            val basePath = "$gameFolder/$stationFolder"
            val (prettyName, stationFrequency) = readStationInfo(context, basePath, stationFolder)

            RadioStationSummary(
                id = stationFolder,
                gameFolder = gameFolder,
                name = prettyName,
                frequency = stationFrequency,
                iconPath = "$basePath/logo.png",
                isImported = AssetStorage.isImportedStation(context, gameFolder, stationFolder)
            )
        }
    }
}
