package com.example.radioplayer.player

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.example.radioplayer.models.AudioTrack
import com.example.radioplayer.models.RadioStation

/**
 * Responsabilidade única: transformar um AudioTrack (mais a estação dona
 * dele) em uma lista de MediaItem prontos para o ExoPlayer, já com metadados
 * (título, artista, ícone) resolvidos.
 *
 * Extraído do meio do `playNextTrack` do RadioMediaService, que antes
 * misturava resolução de título/artista, montagem de MediaMetadata e
 * montagem de MediaItems tudo na mesma função.
 */
object MediaItemFactory {

    fun resolveTitleAndArtist(track: AudioTrack, station: RadioStation?): Pair<String, String> {
        if (!track.isMusicTrack) {
            return track.title to (station?.name ?: "Rádio")
        }

        return if (track.title.contains("-")) {
            val parts = track.title.split("-", limit = 2)
            val artist = parts[0].trim()
            val title = parts[1].trim()
            title to artist
        } else {
            track.title to (station?.name ?: "Rádio")
        }
    }

    fun buildMetadata(track: AudioTrack, station: RadioStation?): MediaMetadata {
        val (displayTitle, displayArtist) = resolveTitleAndArtist(track, station)

        val extras = Bundle().apply {
            putString("icon_path", station?.iconPath)
        }

        return MediaMetadata.Builder()
            .setTitle(displayTitle)
            .setArtist(displayArtist)
            .setSubtitle(station?.frequency)
            .setExtras(extras)
            .build()
    }

    /** Constrói os MediaItems finais (um só, ou vários se a faixa tiver segmentos). */
    fun buildMediaItems(track: AudioTrack, metadata: MediaMetadata): List<MediaItem> {
        if (!track.hasSegments) {
            if (track.filePath.isBlank()) return emptyList()
            return listOf(
                MediaItem.Builder()
                    .setUri(assetUri(track.filePath))
                    .setMediaId(track.id)
                    .setMediaMetadata(metadata)
                    .build()
            )
        }

        val segmentPaths = SegmentSequencer.buildSegmentPaths(track)
        return segmentPaths.mapIndexed { index, path ->
            val fileName = path.substringAfterLast("/")
            MediaItem.Builder()
                .setUri(assetUri(path))
                .setMediaId("${track.id}_seg_${index}_${fileName}")
                .setMediaMetadata(metadata)
                .build()
        }
    }
}
