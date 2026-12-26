package com.example.radioplayer.manager

import android.content.Context
import android.media.MediaMetadataRetriever

/**
 * Responsabilidade única: descobrir a duração (em ms) de um arquivo de áudio
 * (seja em armazenamento externo/importado ou dentro dos assets do APK).
 */
object AudioDurationProbe {

    fun computeDurationMs(context: Context, filePath: String): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            val externalFile = AssetStorage.findExternalFile(context, filePath)
            if (externalFile != null) {
                retriever.setDataSource(externalFile.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            } else {
                context.assets.openFd(filePath).use { afd ->
                    retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                }
            }
        } catch (e: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
