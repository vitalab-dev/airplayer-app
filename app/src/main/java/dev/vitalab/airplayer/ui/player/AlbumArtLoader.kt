package dev.vitalab.airplayer.ui.player

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object AlbumArtCache {
  private val cache = LruCache<String, ImageBitmap>(12)
  private val missingUris = LinkedHashSet<String>()

  fun get(uri: String): ImageBitmap? = synchronized(this) { cache.get(uri) }

  fun isKnownMissing(uri: String): Boolean = synchronized(this) { uri in missingUris }

  fun put(uri: String, bitmap: ImageBitmap?) {
    synchronized(this) {
      if (bitmap != null) {
        missingUris.remove(uri)
        cache.put(uri, bitmap)
      } else {
        if (missingUris.size > 64) {
          missingUris.iterator().let { it.next(); it.remove() }
        }
        missingUris.add(uri)
      }
    }
  }
}

@Composable
fun rememberEmbeddedAlbumArt(trackUri: String?): ImageBitmap? {
  val context = LocalContext.current
  var bitmap by remember(trackUri) {
    mutableStateOf(trackUri?.let { AlbumArtCache.get(it) })
  }

  LaunchedEffect(trackUri) {
    if (trackUri.isNullOrBlank()) {
      bitmap = null
      return@LaunchedEffect
    }
    AlbumArtCache.get(trackUri)?.let { cached ->
      bitmap = cached
      return@LaunchedEffect
    }
    if (AlbumArtCache.isKnownMissing(trackUri)) {
      bitmap = null
      return@LaunchedEffect
    }
    val decoded = loadEmbeddedArtwork(context, trackUri)
    AlbumArtCache.put(trackUri, decoded)
    bitmap = decoded
  }

  return bitmap
}

private suspend fun loadEmbeddedArtwork(
  context: Context,
  uriString: String,
): ImageBitmap? =
  withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
      retriever.setDataSource(context, Uri.parse(uriString))
      val bytes = retriever.embeddedPicture ?: return@withContext null
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)

      val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
      var sampleSize = 1
      while (maxSide / sampleSize > 512) {
        sampleSize *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()
    } catch (_: Exception) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }
