package com.example.radioplayer.player

import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.example.radioplayer.models.AudioTrack
import com.example.radioplayer.models.RadioStation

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

    fun buildMetadata(track: AudioTrack, station: RadioStation?, artworkData: ByteArray?): MediaMetadata {
        val (displayTitle, displayArtist) = resolveTitleAndArtist(track, station)

        val extras = Bundle().apply {
            putString("icon_path", station?.iconPath)
        }

        val builder = MediaMetadata.Builder()
            .setTitle(displayTitle)
            .setArtist(displayArtist)
            .setSubtitle(station?.frequency)
            .setExtras(extras)

        if (artworkData != null) {
            builder.setArtworkData(artworkData, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }

        return builder.build()
    }

    fun buildMediaItems(context: Context, track: AudioTrack, metadata: MediaMetadata): List<MediaItem> {
        if (!track.hasSegments) {
            if (track.filePath.isBlank()) return emptyList()
            val mediaId = if (track.isLongSoloDjTalk) "${track.id}_djlong_" else track.id
            return listOf(
                MediaItem.Builder()
                    .setUri(assetUri(context, track.filePath))
                    .setMediaId(mediaId)
                    .setMediaMetadata(metadata)
                    .build()
            )
        }

        val segmentPaths = SegmentSequencer.buildSegmentPaths(track)
        return segmentPaths.mapIndexed { index, path ->
            val fileName = path.substringAfterLast("/")
            MediaItem.Builder()
                .setUri(assetUri(context, path))
                .setMediaId("${track.id}_seg_${index}_${fileName}")
                .setMediaMetadata(metadata)
                .build()
        }
    }
}