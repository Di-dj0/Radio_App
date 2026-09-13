package com.example.radioplayer.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.radioplayer.models.RadioStationSummary
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialStationSelector(
    stations: List<RadioStationSummary>,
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
                .background(Color.Black.copy(alpha = 0.85f))
        ) {
            val n = stations.size
            if (n == 0) return@BoxWithConstraints

            val itemHeight = 76.dp
            val viewportHeightPx = with(density) { maxHeight.toPx() }
            val itemHeightPx = with(density) { itemHeight.toPx() }
            val verticalPadding = ((maxHeight - itemHeight) / 2).coerceAtLeast(0.dp)

            val virtualCount = n * 10_000
            val startIndex = (virtualCount / 2) - ((virtualCount / 2) % n)

            val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
            val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

            var hasScrolledOnce by remember { mutableStateOf(false) }

            LaunchedEffect(listState) {
                snapshotFlow { listState.isScrollInProgress }
                    .collect { scrolling -> if (scrolling) hasScrolledOnce = true }
            }

            val centeredVirtualIndex by remember {
                derivedStateOf {
                    val layoutInfo = listState.layoutInfo
                    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                    layoutInfo.visibleItemsInfo.minByOrNull { item ->
                        kotlin.math.abs((item.offset + item.size / 2) - viewportCenter)
                    }?.index ?: startIndex
                }
            }

            LaunchedEffect(centeredVirtualIndex, hasScrolledOnce, listState.isScrollInProgress) {
                if (hasScrolledOnce && !listState.isScrollInProgress) {
                    delay(500L)
                    val realIndex = ((centeredVirtualIndex % n) + n) % n
                    onStationSelected(stations[realIndex].id)
                    onDismiss()
                }
            }

            LazyColumn(
                state = listState,
                flingBehavior = flingBehavior,
                contentPadding = PaddingValues(vertical = verticalPadding),
                modifier = Modifier.fillMaxSize()
            ) {
                items(virtualCount) { virtualIndex ->
                    val realIndex = ((virtualIndex % n) + n) % n
                    val station = stations[realIndex]
                    val isCentered = virtualIndex == centeredVirtualIndex

                    val scale by animateFloatAsState(if (isCentered) 1.15f else 0.9f, label = "dialItemScale")
                    val itemAlpha by animateFloatAsState(if (isCentered) 1.0f else 0.45f, label = "dialItemAlpha")

                    val stationBitmap = remember(station.iconPath) {
                        try {
                            context.assets.open(station.iconPath).use { BitmapFactory.decodeStream(it) }.asImageBitmap()
                        } catch (e: Exception) {
                            null
                        }
                    }

                    Row(
                        modifier = Modifier
                            .height(itemHeight)
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp)
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .alpha(itemAlpha),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A1A1A))
                                .border(
                                    width = if (isCentered) 3.dp else 1.dp,
                                    color = if (isCentered) accentColor else Color.White.copy(alpha = 0.3f),
                                    shape = CircleShape
                                ),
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
                                Text(text = station.name.take(2).uppercase(), color = Color.White, fontSize = 14.sp)
                            }
                        }

                        Text(
                            text = station.name,
                            color = if (isCentered) accentColor else Color.White,
                            fontSize = if (isCentered) 20.sp else 16.sp,
                            fontWeight = if (isCentered) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Indicador fixo mostrando o "slot" central de seleção
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(itemHeight)
                    .border(width = 2.dp, color = accentColor.copy(alpha = 0.5f))
            )
        }
    }
}