package com.example.radioplayer.player

import com.example.radioplayer.models.AudioTrack
import kotlin.random.Random

object SegmentSequencer {

    fun buildSegmentPaths(track: AudioTrack): List<String> {
        val segmentPaths = if (track.isNewsBlock) {
            buildNewsBlockSegments(track)
        } else {
            buildGtaStyleSegments(track)
        }

        if (segmentPaths.isEmpty() && track.filePath.isNotBlank()) {
            return listOf(track.filePath)
        }
        return segmentPaths
    }

    private fun buildNewsBlockSegments(track: AudioTrack): List<String> {
        val segmentPaths = mutableListOf<String>()

        val chosenIntro = track.newsIntroOptions?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.random()
        if (chosenIntro != null) segmentPaths.add(chosenIntro)

        val newsPool = (track.newsItemOptions ?: emptyList()).filter { it.isNotBlank() }.shuffled()
        val transitionPool = (track.newsTransitionOptions ?: emptyList()).filter { it.isNotBlank() }

        if (newsPool.isNotEmpty()) {
            val newsCount = Random.nextInt(1, 4).coerceAtMost(newsPool.size)
            val chosenNews = newsPool.take(newsCount)

            chosenNews.forEachIndexed { index, newsPath ->
                segmentPaths.add(newsPath)
                val isLastNews = index == chosenNews.lastIndex
                if (!isLastNews && transitionPool.isNotEmpty()) {
                    segmentPaths.add(transitionPool.random())
                }
            }
        }

        val endingPool = (track.newsEndingOptions ?: emptyList()).filter { it.isNotBlank() }
        val chosenEnding = endingPool.takeIf { it.isNotEmpty() }?.random()
        if (chosenEnding != null) segmentPaths.add(chosenEnding)

        val chosenOutro = track.newsOutroOptions?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.random()
        if (chosenOutro != null) segmentPaths.add(chosenOutro)

        return segmentPaths
    }

    private fun buildGtaStyleSegments(track: AudioTrack): List<String> {
        val segmentPaths = mutableListOf<String>()

        if (track.isOverlayTrack) {
            // No GTA V, intro e outro tocam em overlay; o deck principal toca apenas mid_0.
            track.midSegments
                ?.firstOrNull { it.isNotBlank() }
                ?.let { segmentPaths.add(it) }
        } else {
            // No GTA San Andreas e Forza Horizon, intro -> mid -> outro tocam em sequência no deck.
            track.introOptions
                ?.filter { it.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
                ?.random()
                ?.let { segmentPaths.add(it) }

            track.midSegments
                ?.filter { it.isNotBlank() }
                ?.let { segmentPaths.addAll(it) }

            track.outroOptions
                ?.filter { it.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
                ?.random()
                ?.let { segmentPaths.add(it) }
        }

        if (segmentPaths.isEmpty() && track.filePath.isNotBlank()) {
            segmentPaths.add(track.filePath)
        }

        return segmentPaths
    }
}