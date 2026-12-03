package ru.piterkronstadt.guide.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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

@Composable
internal fun CatalogPhoto(source: String?, name: String) {
    val uri = source?.let(Uri::parse) ?: return
    if (uri.host != "commons.wikimedia.org") return
    val filename = uri.lastPathSegment?.takeIf { it.startsWith("File:") }?.removePrefix("File:") ?: return
    val bitmap by produceState<Bitmap?>(null, filename) {
        value = null
        value = withContext(Dispatchers.IO) {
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
        }
    }
    bitmap?.let {
        Image(it.asImageBitmap(), name, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop)
    }
}
