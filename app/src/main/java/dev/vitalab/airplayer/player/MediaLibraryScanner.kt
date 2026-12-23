package dev.vitalab.airplayer.player

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.data.db.FolderDao
import dev.vitalab.airplayer.data.db.FolderNodeEntity
import dev.vitalab.airplayer.data.db.TrackDao
import dev.vitalab.airplayer.data.db.TrackEntity
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaLibraryScanner {

  private val audioExtensions =
    setOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "opus", "wma", "alac")

  suspend fun scanMediaStore(
    context: Context,
    trackDao: TrackDao,
  ): Int =
    withContext(Dispatchers.IO) {
      val discovered = mutableListOf<TrackEntity>()
      val unknownArtist = context.getString(R.string.player_unknown_artist)
      val projection =
        arrayOf(
          MediaStore.Audio.Media._ID,
          MediaStore.Audio.Media.TITLE,
          MediaStore.Audio.Media.DISPLAY_NAME,
          MediaStore.Audio.Media.MIME_TYPE,
          MediaStore.Audio.Media.ARTIST,
          MediaStore.Audio.Media.DURATION,
          MediaStore.Audio.Media.DATE_ADDED,
          MediaStore.Audio.Media.IS_MUSIC,
          MediaStore.Audio.Media.IS_RINGTONE,
          MediaStore.Audio.Media.IS_ALARM,
          MediaStore.Audio.Media.IS_NOTIFICATION,
        )
      val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

      context.contentResolver
        .query(
          MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
          projection,
          null,
          null,
          sortOrder,
        )
        ?.use { cursor ->
          val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
          val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
          val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
          val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
          val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
          val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
          val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
          val isMusicCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_MUSIC)
          val isRingtoneCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_RINGTONE)
          val isAlarmCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_ALARM)
          val isNotifCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_NOTIFICATION)

          while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val isMusic = if (isMusicCol >= 0) cursor.getInt(isMusicCol) != 0 else false
            val isRingtone = if (isRingtoneCol >= 0) cursor.getInt(isRingtoneCol) != 0 else false
            val isAlarm = if (isAlarmCol >= 0) cursor.getInt(isAlarmCol) != 0 else false
            val isNotif = if (isNotifCol >= 0) cursor.getInt(isNotifCol) != 0 else false
            if (!isMusic && (isRingtone || isAlarm || isNotif)) continue

            val rawTitle = if (titleCol >= 0) cursor.getString(titleCol)?.trim().orEmpty() else ""
            val displayName =
              if (displayNameCol >= 0) cursor.getString(displayNameCol)?.trim().orEmpty() else ""
            val mime = if (mimeCol >= 0) cursor.getString(mimeCol)?.trim() else null
            if (!isMusic && !isAudioFile(mime, displayName)) continue

            val rawDuration =
              if (durationCol >= 0 && !cursor.isNull(durationCol)) cursor.getLong(durationCol) else 0L
            if (rawDuration in 1L..999L) continue

            val contentUri =
              ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
            val rawArtist = if (artistCol >= 0) cursor.getString(artistCol)?.trim().orEmpty() else ""
            val dateAddedSec =
              if (dateAddedCol >= 0 && !cursor.isNull(dateAddedCol)) cursor.getLong(dateAddedCol)
              else 0L
            val dateAdded = dateAddedSec * 1000L

            val cleanArtist =
              if (rawArtist.isBlank() || rawArtist == "<unknown>") unknownArtist else rawArtist
            val cleanTitle =
              rawTitle.ifBlank {
                displayName.substringBeforeLast('.').takeIf { it.isNotBlank() } ?: "Аудио $id"
              }
            val meta =
              if (rawDuration <= 0L) {
                extractAudioMetadata(context, contentUri, cleanTitle, cleanArtist)
              } else {
                null
              }
            val finalDuration = (meta?.durationMs ?: rawDuration).coerceAtLeast(0L)
            val hasArt = meta?.hasEmbeddedArt ?: hasEmbeddedPicture(context, contentUri)

            discovered +=
              TrackEntity(
                uri = contentUri.toString(),
                title = meta?.title ?: cleanTitle,
                artist = meta?.artist ?: cleanArtist,
                durationMs = finalDuration,
                folderId = null,
                hasEmbeddedArt = hasArt,
                isFavorite = false,
                dateAdded = if (dateAdded > 0L) dateAdded else System.currentTimeMillis(),
              )
          }
        }

      if (discovered.isEmpty()) 0 else trackDao.upsertPreservingUserFlags(discovered)
    }

  suspend fun scanSafFolder(
    context: Context,
    treeUri: Uri,
    folderDao: FolderDao,
    trackDao: TrackDao,
    parentFolderId: Long? = null,
  ): Int =
    withContext(Dispatchers.IO) {
      takeSafPersistablePermission(context, treeUri)

      val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
      val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
      val rootDisplayName =
        resolveDocumentDisplayName(context, rootDocUri)
          ?: treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
          ?: "Папка"

      val unknownArtist = context.getString(R.string.player_unknown_artist)
      val collectedTracks = mutableListOf<TrackEntity>()
      val visitedDocIds = HashSet<String>()
      val queue = ArrayDeque<Triple<String, Long?, String>>()

      visitedDocIds.add(rootDocId)
      queue.addLast(Triple(rootDocId, parentFolderId, rootDisplayName))

      val childProjection =
        arrayOf(
          DocumentsContract.Document.COLUMN_DOCUMENT_ID,
          DocumentsContract.Document.COLUMN_DISPLAY_NAME,
          DocumentsContract.Document.COLUMN_MIME_TYPE,
          DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

      while (queue.isNotEmpty()) {
        val (docId, currentParentId, dirName) = queue.removeFirst()
        val folderUriString =
          if (docId == rootDocId) {
            treeUri.toString()
          } else {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
          }

        val folderNode =
          folderDao.upsertFolder(
            FolderNodeEntity(
              treeUri = folderUriString,
              name = dirName.ifBlank { "Папка" },
              parentId = currentParentId,
            )
          )

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        context.contentResolver.query(childrenUri, childProjection, null, null, null)?.use { cursor
          ->
          val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
          val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
          val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
          val modifiedCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

          if (idCol < 0) return@use

          while (cursor.moveToNext()) {
            val childDocId = cursor.getString(idCol) ?: continue
            val rawName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
            val childName =
              rawName.ifBlank { childDocId.substringAfterLast('/').substringAfterLast(':') }
            val childMime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
            val lastModified =
              if (modifiedCol >= 0 && !cursor.isNull(modifiedCol)) cursor.getLong(modifiedCol)
              else 0L

            if (childMime == DocumentsContract.Document.MIME_TYPE_DIR) {
              if (visitedDocIds.add(childDocId)) {
                queue.addLast(
                  Triple(childDocId, folderNode.id, childName.ifBlank { "Папка" })
                )
              }
            } else if (isAudioFile(childMime, childName)) {
              val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
              val metadata = extractAudioMetadata(context, fileUri, childName, unknownArtist)
              collectedTracks +=
                TrackEntity(
                  uri = fileUri.toString(),
                  title = metadata.title,
                  artist = metadata.artist,
                  durationMs = metadata.durationMs,
                  folderId = folderNode.id,
                  hasEmbeddedArt = metadata.hasEmbeddedArt,
                  isFavorite = false,
                  dateAdded = lastModified.takeIf { it > 0L } ?: System.currentTimeMillis(),
                )
            }
          }
        }
      }

      if (collectedTracks.isEmpty()) 0 else trackDao.upsertPreservingUserFlags(collectedTracks)
    }

  suspend fun deleteSafDocument(
    context: Context,
    uriString: String,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val uri = Uri.parse(uriString)
      runCatching {
        DocumentsContract.deleteDocument(context.contentResolver, uri)
      }.getOrElse {
        runCatching {
          DocumentFile.fromSingleUri(context, uri)?.delete() == true
        }.getOrDefault(false)
      }
    }

  suspend fun deleteMediaStoreLegacy(
    context: Context,
    uriString: String,
  ): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.delete(Uri.parse(uriString), null, null) > 0
      }.getOrDefault(false)
    }

  fun takeSafPersistablePermission(context: Context, treeUri: Uri) {
    val rwFlags =
      Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    try {
      context.contentResolver.takePersistableUriPermission(treeUri, rwFlags)
    } catch (_: SecurityException) {
      try {
        context.contentResolver.takePersistableUriPermission(
          treeUri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      } catch (_: Exception) {
        // Provider may grant transient permission only; continue safely
      }
    } catch (_: Exception) {
      // Non-persistable URI; continue safely
    }
  }

  fun isAudioFile(mimeType: String?, fileName: String?): Boolean {
    val mime = mimeType?.trim()?.lowercase(Locale.ROOT)
    if (mime != null && (mime.startsWith("audio/") || mime == "application/ogg")) {
      return true
    }
    val ext =
      fileName?.trim()?.lowercase(Locale.ROOT)?.substringAfterLast('.', missingDelimiterValue = "")
    return !ext.isNullOrEmpty() && ext in audioExtensions
  }

  private fun resolveDocumentDisplayName(context: Context, docUri: Uri): String? {
    return runCatching {
      context.contentResolver
        .query(
          docUri,
          arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
          null,
          null,
          null,
        )
        ?.use { cursor ->
          val col = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
          if (col >= 0 && cursor.moveToFirst()) {
            cursor.getString(col)?.takeIf { it.isNotBlank() }
          } else {
            null
          }
        }
    }.getOrNull()
  }

  private fun hasEmbeddedPicture(
    context: Context,
    uri: Uri,
  ): Boolean {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      retriever.embeddedPicture != null
    } catch (_: Exception) {
      false
    } finally {
      runCatching { retriever.release() }
    }
  }

  private data class ExtractedMetadata(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val hasEmbeddedArt: Boolean,
  )

  private fun extractAudioMetadata(
    context: Context,
    fileUri: Uri,
    displayName: String,
    fallbackArtist: String,
  ): ExtractedMetadata {
    val fallbackTitle =
      displayName.substringBeforeLast('.').takeIf { it.isNotBlank() } ?: "Без названия"
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, fileUri)
      val title =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()
          ?.takeIf { it.isNotEmpty() } ?: fallbackTitle
      val artist =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()
          ?.takeIf { it.isNotEmpty() } ?: fallbackArtist
      val duration =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
          ?.coerceAtLeast(0L) ?: 0L
      val hasArt = retriever.embeddedPicture != null
      ExtractedMetadata(
        title = title,
        artist = artist,
        durationMs = duration,
        hasEmbeddedArt = hasArt,
      )
    } catch (_: Exception) {
      ExtractedMetadata(
        title = fallbackTitle,
        artist = fallbackArtist,
        durationMs = 0L,
        hasEmbeddedArt = false,
      )
    } finally {
      runCatching { retriever.release() }
    }
  }
}
