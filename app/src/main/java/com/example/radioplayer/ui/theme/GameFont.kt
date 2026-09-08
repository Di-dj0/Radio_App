package com.example.radioplayer.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.example.radioplayer.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

val defaultGtaFont = FontFamily(Font(R.font.pricedown))

private val fontCache = mutableMapOf<String, FontFamily>()

/**
 * Carrega (e cacheia) a fonte customizada de um jogo a partir dos assets,
 * caindo pra `defaultGtaFont` se não houver fonte configurada ou se algo
 * der errado no carregamento.
 */
@Composable
fun rememberGameFont(context: android.content.Context, fontAssetPath: String?): FontFamily {
    var resolvedFont by remember(fontAssetPath) { mutableStateOf(defaultGtaFont) }

    LaunchedEffect(fontAssetPath) {
        if (fontAssetPath == null) {
            resolvedFont = defaultGtaFont
            return@LaunchedEffect
        }

        fontCache[fontAssetPath]?.let {
            resolvedFont = it
            return@LaunchedEffect
        }

        val loaded = withContext(Dispatchers.IO) {
            try {
                val tempFile = File.createTempFile("gamefont", fontAssetPath.substringAfterLast("."), context.cacheDir)
                context.assets.open(fontAssetPath).use { input ->
                    tempFile.outputStream().use { output -> input.copyTo(output) }
                }
                FontFamily(Font(tempFile))
            } catch (e: Exception) {
                null
            }
        }

        resolvedFont = loaded ?: defaultGtaFont
        if (loaded != null) fontCache[fontAssetPath] = loaded
    }

    return resolvedFont
}
