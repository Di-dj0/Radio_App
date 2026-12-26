package com.example.radioplayer.player

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.example.radioplayer.manager.AssetStorage

/**
 * Constrói uma Uri a partir de um caminho relativo (`<Jogo>/<Estação>/...`),
 * resolvendo para arquivo local quando importado/externo ou `asset:///...` caso empacotado.
 */
fun assetUri(context: Context, path: String): Uri = AssetStorage.toUri(context, path)

fun assetUri(path: String): Uri {
    val cleanPath = path.trim().removePrefix("/")
    return "asset:///$cleanPath".toUri()
}
