package ru.piterkronstadt.guide.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.padding
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val thumbnails = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
}
private val thumbnailRequest = Mutex()

@Composable
internal fun CatalogPhoto(source: String?, name: String) {
    val uri = source?.let(Uri::parse) ?: return
    if (uri.host != "commons.wikimedia.org") return
    val filename = uri.lastPathSegment?.takeIf { it.startsWith("File:") }?.removePrefix("File:") ?: return
    val result by produceState<Pair<Boolean, Bitmap?>>(false to null, filename) {
        value = false to null
        val bitmap = withContext(Dispatchers.IO) {
            thumbnailRequest.withLock {
                thumbnails.get(filename) ?: fetchThumbnail(filename)?.also { thumbnails.put(filename, it) }
            }
        }
        value = true to bitmap
    }
    if (!result.first) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 4.dp))
    result.second?.let {
        Image(it.asImageBitmap(), name, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop)
    }
}

private fun fetchThumbnail(filename: String): Bitmap? =
    try {
        val path = Uri.encode(filename)
        val connection = URL("https://commons.wikimedia.org/wiki/Special:FilePath/$path?width=640")
            .openConnection() as HttpURLConnection
        connection.connectTimeout = 5_000
        connection.readTimeout = 6_000
        connection.setRequestProperty("User-Agent", "NevskyCourse/1.0 (Android tourist guide)")
        try {
            if (connection.responseCode in 200..299) {
                val bytes = connection.inputStream.use { stream ->
                    val buffer = ByteArray(3_000_001)
                    var size = 0
                    while (size < buffer.size) {
                        val count = stream.read(buffer, size, buffer.size - size)
                        if (count < 0) break
                        size += count
                    }
                    if (size >= buffer.size) null else buffer.copyOf(size)
                }
                bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            } else null
        } finally {
            connection.disconnect()
        }
    } catch (_: IOException) { null }
