package com.example.radioplayer.manager

import android.content.res.AssetManager
import com.example.radioplayer.models.AudioTrack
import com.example.radioplayer.models.AudioType

object SpecialTrackBuilder {

    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "aac")

    fun buildSpecialTrack(
        assetManager: AssetManager,
        idPrefix: String,
        basePath: String,
        folderName: String,
        isOverlayTrack: Boolean = false
    ): AudioTrack? {
        val folderPath = "$basePath/music/$folderName"
        val files = (assetManager.list(folderPath) ?: emptyArray()).sorted()

        val introList = mutableListOf<String>()
        val midList = mutableListOf<String>()
        val outroList = mutableListOf<String>()

        for (fileName in files) {
            val extension = fileName.substringAfterLast(".", "").lowercase()
            if (extension in AUDIO_EXTENSIONS) {
                val fullPath = "$folderPath/$fileName"
                val lowerName = fileName.lowercase()
                when {
                    lowerName.startsWith("intro") -> introList.add(fullPath)
                    lowerName.startsWith("mid") -> midList.add(fullPath)
                    lowerName.startsWith("outro") -> outroList.add(fullPath)
                }
            }
        }

        if (midList.isEmpty()) return null

        return AudioTrack(
            id = "${idPrefix}_special_$folderName",
            title = folderName,
            filePath = midList.first(),
            type = AudioType.MUSIC,
            introOptions = introList.takeIf { it.isNotEmpty() },
            midSegments = midList,
            outroOptions = outroList.takeIf { it.isNotEmpty() },
            isOverlayTrack = isOverlayTrack
        )
    }

    fun buildNewsTemplate(assetManager: AssetManager, idPrefix: String, basePath: String): AudioTrack? {
        val newsPath = "$basePath/news"
        val files = (assetManager.list(newsPath) ?: emptyArray())
            .filter { it.substringAfterLast(".", "").lowercase() in AUDIO_EXTENSIONS }
            .sorted()
        if (files.isEmpty()) return null

        val introFiles = files.filter { it.contains("intro", ignoreCase = true) }
        val outroFiles = files.filter { it.contains("outro", ignoreCase = true) }
        val transitionFiles = files.filter { it.contains("transition", ignoreCase = true) }
        val sponsorFiles = files.filter { it.contains("sponsor", ignoreCase = true) }
        val endingFiles = files.filter { it.contains("ending", ignoreCase = true) }

        val newsItemFiles = files.filter { fileName ->
            val lower = fileName.lowercase()
            lower.contains("news") || (
                !lower.contains("intro") &&
                    !lower.contains("outro") &&
                    !lower.contains("transition") &&
                    !lower.contains("sponsor") &&
                    !lower.contains("ending")
                )
        }

        if (introFiles.isEmpty() || outroFiles.isEmpty() || newsItemFiles.isEmpty()) return null

        return AudioTrack(
            id = "${idPrefix}_newsblock",
            title = "Notícias",
            filePath = "$newsPath/${newsItemFiles.first()}",
            type = AudioType.NEWS_BLOCK,
            newsIntroOptions = introFiles.map { "$newsPath/$it" },
            newsItemOptions = newsItemFiles.map { "$newsPath/$it" },
            newsTransitionOptions = transitionFiles.map { "$newsPath/$it" },
            newsEndingOptions = (endingFiles + sponsorFiles).map { "$newsPath/$it" },
            newsOutroOptions = outroFiles.map { "$newsPath/$it" }
        )
    }

    fun buildRadioHellos(assetManager: AssetManager, idPrefix: String, basePath: String): List<AudioTrack> {
        val helloPath = "$basePath/radio_hello"
        val files = (assetManager.list(helloPath) ?: emptyArray())
            .filter { it.substringAfterLast(".", "").lowercase() in AUDIO_EXTENSIONS }
            .sorted()
        return files.map { fileName ->
            AudioTrack(
                id = "${idPrefix}_radiohello_$fileName",
                title = "Identificação da Rádio",
                filePath = "$helloPath/$fileName",
                type = AudioType.RADIO_HELLO
            )
        }
    }
}