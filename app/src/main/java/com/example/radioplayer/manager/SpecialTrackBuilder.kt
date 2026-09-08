package com.example.radioplayer.manager

import android.content.res.AssetManager
import com.example.radioplayer.models.AudioTrack
import com.example.radioplayer.models.AudioType

/**
 * Responsabilidade única: montar os tipos de AudioTrack "compostos" — músicas
 * especiais estilo GTA (intro/mid/outro), blocos de notícia estilo Fallout e
 * os clipes de identificação de rádio (radio_hello).
 *
 * Extraído do RadioStationFactory, que antes concentrava tanto a leitura de
 * assets "simples" (música, dj_talks, jingles, ads) quanto essa montagem mais
 * elaborada no mesmo arquivo.
 */
object SpecialTrackBuilder {

    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "aac")

    fun buildSpecialTrack(
        assetManager: AssetManager,
        idPrefix: String,
        basePath: String,
        folderName: String
    ): AudioTrack? {
        val folderPath = "$basePath/music/$folderName"
        val files = assetManager.list(folderPath) ?: return null
        if (files.isEmpty()) return null

        val introFiles = files.filter { fileName ->
            val lower = fileName.lowercase()
            lower.contains("intro") && lower.substringAfterLast(".", "") in AUDIO_EXTENSIONS
        }.sorted()

        val midFiles = files.filter { fileName ->
            val lower = fileName.lowercase()
            lower.contains("mid") && lower.substringAfterLast(".", "") in AUDIO_EXTENSIONS
        }.sorted()

        val outroFiles = files.filter { fileName ->
            val lower = fileName.lowercase()
            lower.contains("outro") && lower.substringAfterLast(".", "") in AUDIO_EXTENSIONS
        }.sorted()

        // Validação estrita: precisa ter ao menos 1 intro, 1 mid E 1 outro
        if (introFiles.isEmpty() || midFiles.isEmpty() || outroFiles.isEmpty()) {
            println("Aviso: pasta de música especial '$folderName' precisa ter arquivos intro_X, mid_X e outro_X. Ignorando track incompleta.")
            return null
        }

        val trackId = "${idPrefix}_music_${folderName.replace(" ", "_")}"

        return AudioTrack(
            id = trackId,
            title = folderName,
            filePath = "$folderPath/${midFiles.first()}", // Fallback/referência
            type = AudioType.MUSIC,
            introOptions = introFiles.map { "$folderPath/$it" },
            midSegments = midFiles.map { "$folderPath/$it" },
            outroOptions = outroFiles.map { "$folderPath/$it" }
        )
    }

    fun buildNewsTemplate(assetManager: AssetManager, idPrefix: String, basePath: String): AudioTrack? {
        val newsPath = "$basePath/news"
        val files = assetManager.list(newsPath) ?: emptyArray()
        if (files.isEmpty()) return null

        val introFiles = files.filter { it.contains("intro", ignoreCase = true) }.sorted()
        val outroFiles = files.filter { it.contains("outro", ignoreCase = true) }.sorted()
        val transitionFiles = files.filter { it.contains("transition", ignoreCase = true) }.sorted()
        val sponsorFiles = files.filter { it.contains("sponsor", ignoreCase = true) }.sorted()
        val endingFiles = files.filter { it.contains("ending", ignoreCase = true) }.sorted()

        val newsItemFiles = files.filter { fileName ->
            val lower = fileName.lowercase()
            lower.contains("news") || (!lower.contains("intro") &&
                    !lower.contains("outro") &&
                    !lower.contains("transition") &&
                    !lower.contains("sponsor") &&
                    !lower.contains("ending") &&
                    lower.substringAfterLast(".", "") in AUDIO_EXTENSIONS)
        }.sorted()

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
        val files = assetManager.list(helloPath) ?: emptyArray()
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
