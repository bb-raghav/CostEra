package com.costera.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_IMAGE_BYTES = 12 * 1024 * 1024
private const val MAX_DECODED_DIMENSION = 1024

private data class ProductImageState(
    val bitmap: ImageBitmap? = null,
    val isLoading: Boolean = false,
    val hasSourceUrl: Boolean = false
)

private val imageCache = object : LruCache<String, Bitmap>(
    (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
}

@Composable
fun RemoteProductImage(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val validUrl = imageUrl?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }
    val imageState by produceState(
        initialValue = ProductImageState(
            isLoading = validUrl != null,
            hasSourceUrl = !imageUrl.isNullOrBlank()
        ),
        key1 = imageUrl
    ) {
        if (validUrl == null) {
            value = ProductImageState(hasSourceUrl = !imageUrl.isNullOrBlank())
        } else {
            value = ProductImageState(isLoading = true, hasSourceUrl = true)
            value = withContext(Dispatchers.IO) {
                val cached = imageCache.get(validUrl)
                val bitmap = cached ?: loadProductBitmap(validUrl)?.also { imageCache.put(validUrl, it) }
                ProductImageState(bitmap = bitmap?.asImageBitmap(), hasSourceUrl = true)
            }
        }
    }

    val loadedBitmap = imageState.bitmap
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        when {
            loadedBitmap != null -> Image(
                bitmap = loadedBitmap,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )
            imageState.isLoading -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp
            )
            else -> Text(
                text = if (imageState.hasSourceUrl) "Image unavailable" else "No photo",
                modifier = Modifier.fillMaxSize(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun loadProductBitmap(url: String): Bitmap? = runCatching {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5_000
        readTimeout = 8_000
        instanceFollowRedirects = true
        requestMethod = "GET"
        setRequestProperty("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.8")
        setRequestProperty("User-Agent", "Costera/1.0 (Android; product image)")
    }
    try {
        val responseCode = connection.responseCode
        val contentType = connection.contentType.orEmpty().substringBefore(';').lowercase(Locale.ROOT)
        if (connection.url.protocol != "https" || responseCode !in 200..299 || !contentType.startsWith("image/")) return null
        if (connection.contentLengthLong > MAX_IMAGE_BYTES) return null

        val bytes = connection.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > MAX_IMAGE_BYTES) return null
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        if (bytes.isEmpty()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (
            maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_DECODED_DIMENSION &&
            sampleSize <= (1 shl 29)
        ) {
            sampleSize *= 2
        }
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        )
    } finally {
        connection.disconnect()
    }
}.getOrNull()
