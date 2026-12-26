package com.example.radioplayer.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.radioplayer.manager.AssetStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val assetBitmapCache = LruCache<String, ImageBitmap>(32)

@Composable
fun rememberAssetBitmap(assetPath: String?): ImageBitmap? {
    val context = LocalContext.current
    val state = produceState<ImageBitmap?>(
        initialValue = assetPath?.let { assetBitmapCache.get(it) },
        key1 = assetPath
    ) {
        if (assetPath == null) {
            value = null
            return@produceState
        }
        assetBitmapCache.get(assetPath)?.let {
            value = it
            return@produceState
        }
        val decoded = withContext(Dispatchers.IO) {
            try {
                AssetStorage.open(context, assetPath).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
        if (decoded != null) {
            assetBitmapCache.put(assetPath, decoded)
        }
        value = decoded
    }
    return state.value
}

fun parseHexColorOrDefault(hex: String, default: Color): Color {
    return try {
        Color(hex.toColorInt())
    } catch (e: Exception) {
        default
    }
}

@Composable
fun SignalBarsIndicator(
    isActive: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val fractions = if (isActive) {
        val transition = rememberInfiniteTransition(label = "signalBars")
        listOf(
            transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "b0"
            ).value,
            transition.animateFloat(
                initialValue = 0.9f,
                targetValue = 0.3f,
                animationSpec = infiniteRepeatable(tween(540, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "b1"
            ).value,
            transition.animateFloat(
                initialValue = 0.4f,
                targetValue = 0.95f,
                animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "b2"
            ).value,
            transition.animateFloat(
                initialValue = 0.8f,
                targetValue = 0.25f,
                animationSpec = infiniteRepeatable(tween(490, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "b3"
            ).value
        )
    } else {
        listOf(0.25f, 0.45f, 0.25f, 0.45f)
    }

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        fractions.forEach { heightFraction ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16f * heightFraction).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isActive) color else color.copy(alpha = 0.4f))
            )
        }
    }
}
