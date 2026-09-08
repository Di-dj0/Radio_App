package com.example.radioplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Ícone de "avançar" desenhado à mão no Canvas, no estilo visual do GTA (triângulo + barra, com contorno). */
@Composable
fun GtaCanvasSkipNextIcon(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 48.dp,
    fillColor: Color = Color(0xFFFFD700),
    outlineColor: Color = Color.Black,
    outlineStrokeWidth: androidx.compose.ui.unit.Dp = 1.5.dp
) {
    val totalSize = iconSize + outlineStrokeWidth * 2

    val density = LocalContext.current.resources.displayMetrics.density
    val strokeWidthPx = outlineStrokeWidth.value * density

    Box(
        modifier = modifier.size(totalSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(iconSize)) {
            val w = size.width
            val h = size.height

            val path = Path().apply {
                // Triângulo (Play)
                moveTo(w * 0.15f, h * 0.15f)
                lineTo(w * 0.70f, h * 0.50f)
                lineTo(w * 0.15f, h * 0.85f)
                close()

                // Barra (Rec)
                addRect(
                    androidx.compose.ui.geometry.Rect(
                        left = w * 0.70f,
                        top = h * 0.15f,
                        right = w * 0.85f,
                        bottom = h * 0.85f
                    )
                )
            }

            drawPath(
                path = path,
                color = outlineColor,
                style = Stroke(width = strokeWidthPx, join = StrokeJoin.Round)
            )

            drawPath(
                path = path,
                color = fillColor,
                style = Fill
            )
        }

        // Acessibilidade silenciosa
        Icon(
            imageVector = androidx.compose.material.icons.Icons.Filled.SkipNext,
            contentDescription = contentDescription,
            tint = Color.Transparent,
            modifier = Modifier.size(iconSize)
        )
    }
}
