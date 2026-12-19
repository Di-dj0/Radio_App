package com.example.radioplayer.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.radioplayer.models.RadioStationSummary
import kotlin.math.cos
import kotlin.math.sin

/** Seletor de estações em formato de "roda" ao redor do centro da tela, no estilo GTA. */
@Composable
fun RadialStationSelector(
    stations: List<RadioStationSummary>,
    currentStationName: String,
    accentColor: Color,
    gameFont: FontFamily? = null,
    onStationSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.80f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onDismiss() }
        ) {
            val n = stations.size
            if (n == 0) return@BoxWithConstraints

            val screenWidthPx = with(density) { maxWidth.toPx() }
            val screenHeightPx = with(density) { maxHeight.toPx() }
            val centerX = screenWidthPx / 2f
            val centerY = screenHeightPx / 2f

            val safePaddingPx = with(density) { 20.dp.toPx() }
            val minItemDp = 46f
            val maxItemDp = 72f
            val spacingDp = 10f

            val maxRadiusPx = (minOf(screenWidthPx, screenHeightPx) / 2f) - safePaddingPx

            val angleStep = 2.0 * Math.PI / n
            val chordAtMaxRadiusPx = if (n > 1) (2f * maxRadiusPx * sin(angleStep / 2.0)).toFloat() else maxRadiusPx
            val chordAtMaxRadiusDp = with(density) { chordAtMaxRadiusPx.toDp().value }
            val itemSizeDp = (chordAtMaxRadiusDp - spacingDp).coerceIn(minItemDp, maxItemDp)
            val itemSizePx = with(density) { itemSizeDp.dp.toPx() }

            val radiusPx = maxRadiusPx - itemSizePx / 2f

            // Largura reservada para o bloco de cada item (círculo + texto centralizados)
            val columnWidthDp = 130.dp
            val columnWidthPx = with(density) { columnWidthDp.toPx() }

            stations.forEachIndexed { index, station ->
                val angle = -Math.PI / 2.0 + angleStep * index
                val itemCenterX = centerX + radiusPx * cos(angle).toFloat()
                val itemCenterY = centerY + radiusPx * sin(angle).toFloat()

                val stationBitmap = rememberAssetBitmap(station.iconPath)

                val isSelected = station.name == currentStationName

                Column(
                    modifier = Modifier
                        .offset(
                            x = with(density) { (itemCenterX - columnWidthPx / 2f).toDp() },
                            y = with(density) { (itemCenterY - itemSizePx / 2f).toDp() }
                        )
                        .width(columnWidthDp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(itemSizeDp.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1A1A1A))
                            .border(
                                width = if (isSelected) 3.dp else 1.5.dp,
                                color = if (isSelected) accentColor else Color.White.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                onStationSelected(station.id)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (stationBitmap != null) {
                            Image(
                                bitmap = stationBitmap,
                                contentDescription = station.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(5.dp)
                            )
                        } else {
                            Text(
                                text = station.name.take(2).uppercase(),
                                color = Color.White,
                                fontSize = (itemSizeDp / 4).sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    GtaText(
                        text = station.name,
                        fillColor = if (isSelected) accentColor else Color.White,
                        fontSize = 11.sp,
                        strokeWidth = 3f,
                        fontFamily = gameFont ?: FontFamily.Default
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "RADIO WHEEL",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                GtaText(
                    text = currentStationName,
                    fillColor = Color.White,
                    fontSize = 18.sp,
                    strokeWidth = 5f,
                    fontFamily = gameFont ?: FontFamily.Default
                )
            }
        }
    }
}