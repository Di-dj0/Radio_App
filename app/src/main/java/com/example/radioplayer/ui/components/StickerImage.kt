package com.example.radioplayer.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Logo com uma borda "adesivo" (contorno grosso), no estilo dos ícones de estação do GTA. */
@Composable
fun StickerImage(
    bitmap: androidx.compose.ui.graphics.ImageBitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    borderWidth: androidx.compose.ui.unit.Dp = 6.dp,
    borderColor: Color = Color.Black,
    steps: Int = 16
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        for (i in 0 until steps) {
            val angle = 2.0 * Math.PI * i / steps
            val offsetX = borderWidth * cos(angle).toFloat()
            val offsetY = borderWidth * sin(angle).toFloat()

            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(borderColor, BlendMode.SrcIn),
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = offsetX, y = offsetY)
            )
        }

        // Logo original por cima, sem nenhum tingimento
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.matchParentSize()
        )
    }
}
