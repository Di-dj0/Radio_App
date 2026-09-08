package com.example.radioplayer.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
    onStationSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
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
            val minItemDp = 40f
            val maxItemDp = 64f
            val spacingDp = 10f

            // Raio máximo que o CÍRCULO INTEIRO (com todos os ícones) consegue
            // ocupar sem sair da tela.
            val maxRadiusPx = (minOf(screenWidthPx, screenHeightPx) / 2f) - safePaddingPx

            // A partir desse raio máximo, calcula o maior tamanho de ícone que
            // ainda cabe sem sobrepor o vizinho (corda do círculo entre dois
            // pontos adjacentes = 2 * raio * sin(π/N)). Quanto mais estações,
            // menor o ícone — automaticamente.
            val angleStep = 2.0 * Math.PI / n
            val chordAtMaxRadiusPx = if (n > 1) (2f * maxRadiusPx * sin(angleStep / 2.0)).toFloat() else maxRadiusPx
            val chordAtMaxRadiusDp = with(density) { chordAtMaxRadiusPx.toDp().value }
            val itemSizeDp = (chordAtMaxRadiusDp - spacingDp).coerceIn(minItemDp, maxItemDp)
            val itemSizePx = with(density) { itemSizeDp.dp.toPx() }

            // Raio real usado pro posicionamento: o mesmo raio máximo, só que
            // recuado em meio ícone, pra nenhum círculo estourar a borda da tela.
            val radiusPx = maxRadiusPx - itemSizePx / 2f

            stations.forEachIndexed { index, station ->
                val angle = -Math.PI / 2.0 + angleStep * index // começa no topo, sentido horário
                val itemCenterX = centerX + radiusPx * cos(angle).toFloat()
                val itemCenterY = centerY + radiusPx * sin(angle).toFloat()

                val stationBitmap = remember(station.iconPath) {
                    try {
                        context.assets.open(station.iconPath).use { BitmapFactory.decodeStream(it) }.asImageBitmap()
                    } catch (e: Exception) {
                        null
                    }
                }

                val isSelected = station.name == currentStationName

                Box(
                    modifier = Modifier
                        .offset(
                            x = with(density) { (itemCenterX - itemSizePx / 2f).toDp() },
                            y = with(density) { (itemCenterY - itemSizePx / 2f).toDp() }
                        )
                        .size(itemSizeDp.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A1A1A))
                        .border(
                            width = if (isSelected) 3.dp else 1.5.dp,
                            color = if (isSelected) accentColor else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape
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
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = station.name.take(2).uppercase(),
                            color = Color.White,
                            fontSize = (itemSizeDp / 4).sp
                        )
                    }
                }
            }
        }
    }
}
