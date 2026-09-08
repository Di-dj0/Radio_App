package com.example.radioplayer.manager

import android.content.res.AssetManager
import android.media.MediaMetadataRetriever

/**
 * Responsabilidade única: descobrir a duração (em ms) de um arquivo de áudio
 * dentro dos assets, uma única vez, no momento da criação do AudioTrack.
 *
 * Extraído do RadioStationFactory para isolar o uso de MediaMetadataRetriever
 * (uma dependência pesada e específica de Android) do resto da lógica de
 * montagem de estações.
 */
object AudioDurationProbe {

    fun computeDurationMs(assetManager: AssetManager, filePath: String): Long? {
        return try {
            val retriever = MediaMetadataRetriever()
            val afd = assetManager.openFd(filePath)
            retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            val timeString = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            retriever.release()
            afd.close()
            timeString?.toLongOrNull()
        } catch (e: Exception) {
            null
        }
    }
}
