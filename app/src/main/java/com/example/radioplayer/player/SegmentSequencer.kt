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

        // Fallback se a lista de segmentos ficou vazia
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

        val chosenIntro = track.introOptions
            ?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }
            ?.random()
        if (chosenIntro != null) segmentPaths.add(chosenIntro)

        track.midSegments
            ?.filter { it.isNotBlank() }
            ?.let { midList -> segmentPaths.addAll(midList) }

        val chosenOutro = track.outroOptions
            ?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }
            ?.random()
        if (chosenOutro != null) segmentPaths.add(chosenOutro)

        return segmentPaths
    }
}
