package com.example.radioplayer.models

/**
 * Representa uma única faixa de áudio reproduzível (ou um "molde" de faixa
 * segmentada, no caso de músicas especiais estilo GTA ou blocos de notícia).
 */
data class AudioTrack(
    val id: String,
    val title: String,
    val filePath: String,
    val type: AudioType,
    val durationMs: Long? = null,
    // --- Faixas especiais estilo GTA (pasta com intro/mid/outro) ---
    val introOptions: List<String>? = null,
    val midSegments: List<String>? = null,
    val outroOptions: List<String>? = null,
    // true para GTA V, onde intro e outro tocam em overlay sobre mid_0 ao invés de sequência linear
    val isOverlayTrack: Boolean = false,
    val outroTrack: AudioTrack? = null,
    val introDelayMs: Long = 0L,
    val outroStartDelayMs: Long = 0L,

    // --- Bloco de notícias estilo Fallout (pasta news/) ---
    val newsIntroOptions: List<String>? = null,
    val newsItemOptions: List<String>? = null,
    val newsTransitionOptions: List<String>? = null,
    val newsEndingOptions: List<String>? = null,
    val newsOutroOptions: List<String>? = null
) {
    companion object {
        const val MAX_FADE_DJ_DURATION_MS = 9000L
    }

    val isSpecialTrack: Boolean
        get() = (introOptions != null && outroOptions != null) || isOverlayTrack || outroTrack != null

    val isNewsBlock: Boolean
        get() = newsIntroOptions != null && newsOutroOptions != null

    val isNewsTrack: Boolean
        get() = type == AudioType.NEWS_BLOCK || isNewsBlock

    val hasSegments: Boolean
        get() = isNewsBlock || isSpecialTrack || !midSegments.isNullOrEmpty() || !introOptions.isNullOrEmpty()

    val isMusicTrack: Boolean
        get() = type == AudioType.MUSIC || filePath.contains("/music/")

    val isDjTalkTrack: Boolean
        get() = type == AudioType.DJ_TALK || filePath.contains("/dj_talks/")

    val isLongSoloDjTalk: Boolean
        get() = isDjTalkTrack && (durationMs ?: 0L) > MAX_FADE_DJ_DURATION_MS

    val isJingleTrack: Boolean
        get() = type == AudioType.JINGLE || filePath.contains("/jingles/")

    val isAdTrack: Boolean
        get() = type == AudioType.AD || id.contains("_ad_")

    val isRadioHelloTrack: Boolean
        get() = type == AudioType.RADIO_HELLO || filePath.contains("/radio_hello/") || id.contains("radiohello")

    val isNoFadeType: Boolean
        get() = isNewsBlock || isRadioHelloTrack
}