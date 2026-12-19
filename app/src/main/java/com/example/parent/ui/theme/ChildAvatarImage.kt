package com.example.parent.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object InMemoryAvatarCache {
    private const val MAX_ENTRIES = 24
    private val map: MutableMap<String, ImageBitmap> = Collections.synchronizedMap(
        object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean {
                return size > MAX_ENTRIES
            }
        },
    )

    fun get(url: String): ImageBitmap? = map[url]
    fun put(url: String, image: ImageBitmap) {
        map[url] = image
    }

    fun clear() {
        map.clear()
    }
}

internal fun clearChildAvatarCache() {
    InMemoryAvatarCache.clear()
}

/**
 * Dependency-free HTTPS child avatar loader with in-memory LRU caching and clean
 * Material 3 fallback icon when offline, loading, or when [photoUrl] is absent/untrusted.
 */
@Composable
fun ChildAvatarImage(
    photoUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    testTag: String = "child_avatar_image",
) {
    val cleanUrl = photoUrl?.trim()?.takeIf { it.startsWith("https://") }
    var loadedBitmap by remember(cleanUrl) {
        mutableStateOf(cleanUrl?.let { InMemoryAvatarCache.get(it) })
    }

    LaunchedEffect(cleanUrl) {
        if (cleanUrl == null || loadedBitmap != null) return@LaunchedEffect
        val fetched = fetchBitmapOverHttps(cleanUrl)
        if (fetched != null) {
            InMemoryAvatarCache.put(cleanUrl, fetched)
            loadedBitmap = fetched
        }
    }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier
            .size(size)
            .testTag(testTag),
    ) {
        val image = loadedBitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

private suspend fun fetchBitmapOverHttps(urlString: String): ImageBitmap? = withContext(Dispatchers.IO) {
    var conn: HttpURLConnection? = null
    try {
        val url = URL(urlString)
        if (!url.protocol.equals("https", ignoreCase = true)) return@withContext null
        conn = (url.openConnection() as? HttpURLConnection)?.apply {
            connectTimeout = 5_000
            readTimeout = 6_000
            instanceFollowRedirects = true
            useCaches = true
        } ?: return@withContext null

        if (conn.responseCode !in 200..299) return@withContext null
        val bytes = conn.inputStream.use { input ->
            val buffer = ByteArray(8 * 1024)
            val out = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_AVATAR_BYTES) return@withContext null
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
        decodeSampledBitmap(bytes, targetPx = 192)?.asImageBitmap()
    } catch (_: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}

private fun decodeSampledBitmap(bytes: ByteArray, targetPx: Int): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

    var sampleSize = 1
    while (boundsOpts.outWidth / (sampleSize * 2) >= targetPx &&
        boundsOpts.outHeight / (sampleSize * 2) >= targetPx
    ) {
        sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
}

private const val MAX_AVATAR_BYTES = 512 * 1024
