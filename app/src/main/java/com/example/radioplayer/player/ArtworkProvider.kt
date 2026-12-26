package com.example.radioplayer.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import com.example.radioplayer.manager.AssetStorage
import com.example.radioplayer.models.RadioStation
import java.io.ByteArrayOutputStream

class ArtworkProvider(private val context: Context) {

    private val cache = mutableMapOf<String, ByteArray>()

    fun getArtwork(station: RadioStation?): ByteArray? {
        val iconPath = station?.iconPath ?: return null
        cache[iconPath]?.let { return it }

        return try {
            val originalBitmap = AssetStorage.open(context, iconPath).use { BitmapFactory.decodeStream(it) } ?: return null

            val maxDimension = 512
            val scale = minOf(1f, maxDimension.toFloat() / maxOf(originalBitmap.width, originalBitmap.height))
            val resizedBitmap = if (scale < 1f) {
                originalBitmap.scale(
                    (originalBitmap.width * scale).toInt().coerceAtLeast(1),
                    (originalBitmap.height * scale).toInt().coerceAtLeast(1)
                )
            } else {
                originalBitmap
            }

            val outputStream = ByteArrayOutputStream()
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            val bytes = outputStream.toByteArray()

            if (resizedBitmap !== originalBitmap) resizedBitmap.recycle()
            originalBitmap.recycle()

            cache[iconPath] = bytes
            bytes
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
