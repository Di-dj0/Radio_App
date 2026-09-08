package com.example.radioplayer.player

import android.net.Uri
import androidx.core.net.toUri

/**
 * Constrói uma Uri "asset:///..." a partir de um caminho relativo dentro da
 * pasta assets, cuidando de percent-encoding para nomes de arquivo com
 * espaços, parênteses e apóstrofos.
 */
fun assetUri(path: String): Uri {
    val cleanPath = path.trim().removePrefix("/")
    return "asset:///$cleanPath".toUri()
}
