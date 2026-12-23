package dev.vitalab.airplayer.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import dev.vitalab.airplayer.R
import java.io.ByteArrayOutputStream
import kotlin.math.min

data class WidgetPlaybackSnapshot(
  val trackId: Long? = null,
  val trackUri: String? = null,
  val title: String = "",
  val artist: String = "",
  val isPlaying: Boolean = false,
  val isFavorite: Boolean = false,
  val repeatShuffleMode: RepeatShuffleMode = RepeatShuffleMode.OFF,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
)

object WidgetArtworkHelper {

  private val bitmapCache = LruCache<String, Bitmap>(12)
  private val bytesCache = LruCache<String, ByteArray>(12)

  @Volatile
  private var cachedVinylBitmap: Bitmap? = null

  @Volatile
  private var cachedVinylBytes: ByteArray? = null

  fun getVinylPlaceholderBitmap(sizePx: Int = 256): Bitmap {
    cachedVinylBitmap?.let { if (it.width == sizePx && !it.isRecycled) return it }
    val created = createVinylDiscBitmap(sizePx)
    if (sizePx == 256) {
      cachedVinylBitmap = created
    }
    return created
  }

  fun getVinylPlaceholderPngBytes(): ByteArray {
    cachedVinylBytes?.let { return it }
    val bmp = getVinylPlaceholderBitmap(256)
    val stream = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.PNG, 95, stream)
    return stream.toByteArray().also { cachedVinylBytes = it }
  }

  fun extractArtworkBytesOrVinyl(context: Context, trackUri: String?): ByteArray {
    if (trackUri.isNullOrBlank()) return getVinylPlaceholderPngBytes()
    bytesCache.get(trackUri)?.let { return it }

    val embedded = extractEmbeddedBytes(context, trackUri)
    val result =
      if (embedded != null) {
        downscaleBytesIfNeeded(embedded, maxSidePx = 320) ?: embedded
      } else {
        getVinylPlaceholderPngBytes()
      }
    bytesCache.put(trackUri, result)
    return result
  }

  fun loadRoundedWidgetBitmap(
    context: Context,
    trackUri: String?,
    sizePx: Int = 192,
    cornerRadiusPx: Float = 28f,
  ): Bitmap? {
    if (trackUri.isNullOrBlank()) return null
    val cacheKey = "${trackUri}_${sizePx}_${cornerRadiusPx.toInt()}"
    bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

    val rawBytes = extractEmbeddedBytes(context, trackUri) ?: return null
    val decoded = decodeSampledBitmap(rawBytes, sizePx, sizePx) ?: return null
    val rounded = cropToRoundedBitmap(decoded, sizePx, cornerRadiusPx)
    if (decoded !== rounded) decoded.recycle()
    bitmapCache.put(cacheKey, rounded)
    return rounded
  }

  fun createVinylDiscBitmap(sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = sizePx * 0.5f
    val cy = sizePx * 0.5f
    val radius = sizePx * 0.48f

    // Lavender-to-steel-blue outer vinyl ring
    val ringPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          SweepGradient(
            cx,
            cy,
            intArrayOf(
              0xFF9E8CEB.toInt(),
              0xFF7B93CA.toInt(),
              0xFFB6A8F0.toInt(),
              0xFF6F86BF.toInt(),
              0xFF9E8CEB.toInt(),
            ),
            null,
          )
      }
    canvas.drawCircle(cx, cy, radius, ringPaint)

    // Subtle concentric vinyl grooves
    val groovePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (sizePx / 180f).coerceAtLeast(1f)
        color = 0x33FFFFFF
      }
    for (fraction in floatArrayOf(0.91f, 0.84f, 0.77f, 0.70f, 0.63f)) {
      canvas.drawCircle(cx, cy, radius * fraction, groovePaint)
    }

    // Crisp white inner bezel
    val bezelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
      }
    canvas.drawCircle(cx, cy, radius * 0.55f, bezelPaint)

    // Center pink-purple label
    val labelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          SweepGradient(
            cx,
            cy,
            intArrayOf(
              0xFFF072B6.toInt(),
              0xFF7C5CE6.toInt(),
              0xFF9375EB.toInt(),
              0xFFF072B6.toInt(),
            ),
            null,
          )
      }
    canvas.drawCircle(cx, cy, radius * 0.49f, labelPaint)

    // Inner decorative ring & white spindle hole
    val innerRing =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (sizePx / 140f).coerceAtLeast(1f)
        color = 0x48FFFFFF
      }
    canvas.drawCircle(cx, cy, radius * 0.34f, innerRing)
    canvas.drawCircle(cx, cy, radius * 0.12f, bezelPaint)

    return bmp
  }

  private fun extractEmbeddedBytes(context: Context, trackUri: String): ByteArray? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, Uri.parse(trackUri))
      retriever.embeddedPicture
    } catch (_: Exception) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun downscaleBytesIfNeeded(raw: ByteArray, maxSidePx: Int): ByteArray? {
    if (raw.size <= 160_000) return raw
    val decoded = decodeSampledBitmap(raw, maxSidePx, maxSidePx) ?: return null
    val out = ByteArrayOutputStream()
    decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
    decoded.recycle()
    return out.toByteArray()
  }

  private fun decodeSampledBitmap(bytes: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    var inSampleSize = 1
    if (options.outHeight > reqHeight || options.outWidth > reqWidth) {
      val halfH = options.outHeight / 2
      val halfW = options.outWidth / 2
      while (halfH / inSampleSize >= reqHeight && halfW / inSampleSize >= reqWidth) {
        inSampleSize *= 2
      }
    }
    val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
  }

  private fun cropToRoundedBitmap(source: Bitmap, targetSize: Int, radiusPx: Float): Bitmap {
    val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val clipPath =
      Path().apply {
        addRoundRect(
          RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat()),
          radiusPx,
          radiusPx,
          Path.Direction.CW,
        )
      }
    canvas.clipPath(clipPath)

    val minSide = min(source.width, source.height)
    val srcLeft = (source.width - minSide) / 2
    val srcTop = (source.height - minSide) / 2
    val srcRect = android.graphics.Rect(srcLeft, srcTop, srcLeft + minSide, srcTop + minSide)
    val dstRect = android.graphics.Rect(0, 0, targetSize, targetSize)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(source, srcRect, dstRect, paint)
    return out
  }

  fun defaultTrackTitle(context: Context): String =
    context.getString(R.string.player_no_track_selected)

  fun defaultTrackArtist(context: Context): String =
    context.getString(R.string.player_subtitle_ready)
}
