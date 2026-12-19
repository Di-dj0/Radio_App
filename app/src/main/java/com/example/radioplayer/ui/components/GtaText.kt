package com.example.radioplayer.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.example.radioplayer.ui.theme.defaultGtaFont

/** Texto com contorno (outline), no estilo dos títulos das rádios GTA. */
@Composable
fun GtaText(
    text: String,
    fillColor: Color,
    outlineColor: Color = Color.Black,
    fontSize: androidx.compose.ui.unit.TextUnit,
    strokeWidth: Float = 12f,
    fontFamily: FontFamily = defaultGtaFont,
    modifier: Modifier = Modifier // ✨ Adicionado para permitir ajustes de layout externos se precisar
) {
    val baseStyle = LocalTextStyle.current.copy(
        fontSize = fontSize,
        fontFamily = fontFamily,
        textAlign = TextAlign.Center,
        lineHeight = fontSize * 1.25f // ✨ Espaçamento vertical proporcional para evitar que as linhas colidam
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = outlineColor,
            style = baseStyle.copy(
                drawStyle = Stroke(
                    miter = 10f,
                    width = strokeWidth,
                    join = StrokeJoin.Round
                )
            )
        )

        Text(
            text = text,
            color = fillColor,
            style = baseStyle
        )
    }
}