package com.example.radioplayer.models

/**
 * Versão "leve" de RadioStation, usada só pra exibir a lista/roda de seleção
 * de estações. Não carrega faixas de música, dj_talks, jingles nem ads — e
 * portanto não dispara nenhuma leitura de duração de áudio.
 *
 * Isso existe porque, antes, popular o seletor de estações (ou só descobrir
 * a estação padrão de um jogo) exigia montar TODAS as estações completas
 * daquele jogo — inclusive lendo/decodificando cada dj_talk pra saber a
 * duração — só pra mostrar o nome e o ícone. Era o principal motivo da
 * travada ao trocar de jogo.
 */
data class RadioStationSummary(
    val id: String,
    val gameFolder: String,
    val name: String,
    val frequency: String,
    val iconPath: String,
    val isImported: Boolean = false
)
