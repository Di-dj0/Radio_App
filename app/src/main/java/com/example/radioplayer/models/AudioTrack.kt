package com.example.radioplayer.models

/**
 * Representa uma única faixa de áudio reproduzível (ou um "molde" de faixa
 * segmentada, no caso de músicas especiais estilo GTA ou blocos de notícia
 * estilo Fallout).
 *
 * As propriedades de classificação (isMusicTrack, isJingleTrack, etc.) centralizam
 * num único lugar a lógica de "que tipo de áudio é esse", que antes estava
 * espalhada pelo RadioMediaService inteiro como checagens de string soltas
 * (mediaId.contains("_dj_"), filePath.contains("/music/"), etc.).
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
    // --- Bloco de notícias estilo Fallout (pasta news/) ---
    val newsIntroOptions: List<String>? = null,
    val newsItemOptions: List<String>? = null,
    val newsTransitionOptions: List<String>? = null,
    val newsEndingOptions: List<String>? = null, // pool combinado de "ending" + "sponsor"
    val newsOutroOptions: List<String>? = null
) {
    val isSpecialTrack: Boolean
        get() = introOptions != null && outroOptions != null

    val isNewsBlock: Boolean
        get() = newsIntroOptions != null && newsOutroOptions != null

    val hasSegments: Boolean
        get() = isNewsBlock || isSpecialTrack || !midSegments.isNullOrEmpty() || !introOptions.isNullOrEmpty()

    val isMusicTrack: Boolean
        get() = type == AudioType.MUSIC || filePath.contains("/music/")

    val isDjTalkTrack: Boolean
        get() = type == AudioType.DJ_TALK || filePath.contains("/dj_talks/")

    val isJingleTrack: Boolean
        get() = type == AudioType.JINGLE || filePath.contains("/jingles/")

    val isAdTrack: Boolean
        get() = type == AudioType.AD || id.contains("_ad_")

    val isRadioHelloTrack: Boolean
        get() = type == AudioType.RADIO_HELLO || filePath.contains("/radio_hello/") || id.contains("radiohello")

    /** Faixas que devem tocar sem fade-in (sobem direto pro volume final). */
    val isNoFadeType: Boolean
        get() = isNewsBlock || isRadioHelloTrack
}
