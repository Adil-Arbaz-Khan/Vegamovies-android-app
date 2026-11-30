package com.example.vegamovies.data.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class DownloadStatus {
  PENDING,
  RUNNING,
  PAUSED,
  SUCCESSFUL,
  FAILED,
}

@Serializable
private data class PersistedDownloadEntry(
  val downloadId: Long,
  val title: String,
  val fileName: String,
  val url: String,
)

data class ActiveDownloadItem(
  val downloadId: Long,
  val title: String,
  val fileName: String,
  val url: String,
  val bytesDownloaded: Long,
  val totalBytes: Long,
  val status: DownloadStatus,
  val localUri: String? = null,
) {
  val progressPercent: Int
    get() =
      if (totalBytes > 0L) ((bytesDownloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
      else if (status == DownloadStatus.SUCCESSFUL) 100 else 0
}

class VegaDownloadManager(private val context: Context) {

  private val systemDm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val storeFile = File(context.filesDir, "vega_downloads_v1.json")
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

  private val _downloads = MutableStateFlow<List<ActiveDownloadItem>>(emptyList())
  val downloads: StateFlow<List<ActiveDownloadItem>> = _downloads.asStateFlow()

  private val tracked = mutableMapOf<Long, PersistedDownloadEntry>()

  init {
    scope.launch {
      loadPersisted()
      while (isActive) {
        refreshDownloads()
        val hasActive =
          _downloads.value.any {
            it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.PENDING
          }
        delay(if (hasActive) 900L else 4000L)
      }
    }
  }

  private fun loadPersisted() {
    runCatching {
      if (storeFile.exists()) {
        val list = json.decodeFromString<List<PersistedDownloadEntry>>(storeFile.readText())
        synchronized(tracked) {
          list.forEach { tracked[it.downloadId] = it }
        }
      }
    }
  }

  private fun savePersisted() {
    runCatching {
      val snapshot = synchronized(tracked) { tracked.values.toList() }
      storeFile.writeText(json.encodeToString(snapshot))
    }
  }

  fun enqueueDownload(
    url: String,
    title: String? = null,
    userAgent: String? = null,
    contentDisposition: String? = null,
    mimeType: String? = null,
  ): Long? {
    return runCatching {
      val guessedName =
        URLUtil.guessFileName(url, contentDisposition, mimeType)
          .let { name ->
            if (!name.contains('.') && url.contains(".mkv", ignoreCase = true)) "$name.mkv"
            else if (!name.contains('.') && url.contains(".mp4", ignoreCase = true)) "$name.mp4"
            else name
          }
          .replace(Regex("""[^a-zA-Z0-9._\-() ]"""), "_")

      val displayTitle = title?.takeIf { it.isNotBlank() } ?: guessedName
      val resolvedMime =
        mimeType
          ?: MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(guessedName.substringAfterLast('.', "").lowercase())
          ?: "video/x-matroska"

      val request =
        DownloadManager.Request(Uri.parse(url))
          .setTitle(displayTitle)
          .setDescription("Downloading via Vegamovies")
          .setMimeType(resolvedMime)
          .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
          .setAllowedOverMetered(true)
          .setAllowedOverRoaming(true)
          .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Vegamovies/$guessedName")
          .apply {
            if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
          }

      val id = systemDm.enqueue(request)
      val entry = PersistedDownloadEntry(id, displayTitle, guessedName, url)
      synchronized(tracked) { tracked[id] = entry }
      savePersisted()

      // Emit immediately so Downloads(N) badge and list update with zero delay
      val optimistic =
        ActiveDownloadItem(
          downloadId = id,
          title = displayTitle,
          fileName = guessedName,
          url = url,
          bytesDownloaded = 0L,
          totalBytes = -1L,
          status = DownloadStatus.PENDING,
        )
      _downloads.value =
        (listOf(optimistic) + _downloads.value.filterNot { it.downloadId == id })
          .sortedByDescending { it.downloadId }

      scope.launch { refreshDownloads() }
      id
    }.getOrNull()
  }

  fun removeDownload(downloadId: Long) {
    runCatching { systemDm.remove(downloadId) }
    synchronized(tracked) { tracked.remove(downloadId) }
    savePersisted()
    _downloads.value = _downloads.value.filterNot { it.downloadId == downloadId }
    scope.launch { refreshDownloads() }
  }

  fun refreshDownloads() {
    runCatching {
      val trackedSnapshot = synchronized(tracked) { tracked.toMap() }
      val foundIds = mutableSetOf<Long>()
      val items = mutableListOf<ActiveDownloadItem>()

      systemDm.query(DownloadManager.Query())?.use { cursor ->
        val idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
        val titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
        val uriCol = cursor.getColumnIndex(DownloadManager.COLUMN_URI)
        val localUriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
        val bytesCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
        val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
        val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
        val descCol = cursor.getColumnIndex(DownloadManager.COLUMN_DESCRIPTION)

        while (cursor.moveToNext()) {
          val id = if (idCol >= 0) cursor.getLong(idCol) else continue
          val desc = if (descCol >= 0) cursor.getString(descCol).orEmpty() else ""
          val meta = trackedSnapshot[id]
          if (meta == null && !desc.contains("Vegamovies", ignoreCase = true)) continue

          foundIds.add(id)
          val title =
            meta?.title
              ?: (if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else "Movie")
          val url =
            meta?.url
              ?: (if (uriCol >= 0) cursor.getString(uriCol).orEmpty() else "")
          val localUri = if (localUriCol >= 0) cursor.getString(localUriCol) else null
          val bytes = if (bytesCol >= 0) cursor.getLong(bytesCol).coerceAtLeast(0L) else 0L
          val total = if (totalCol >= 0) cursor.getLong(totalCol) else -1L
          val rawStatus = if (statusCol >= 0) cursor.getInt(statusCol) else DownloadManager.STATUS_PENDING
          val status =
            when (rawStatus) {
              DownloadManager.STATUS_RUNNING -> DownloadStatus.RUNNING
              DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
              DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.SUCCESSFUL
              DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
              else -> DownloadStatus.PENDING
            }
          val fileName = localUri?.substringAfterLast('/') ?: meta?.fileName ?: title
          items.add(
            ActiveDownloadItem(
              downloadId = id,
              title = title,
              fileName = fileName,
              url = url,
              bytesDownloaded = bytes,
              totalBytes = total,
              status = status,
              localUri = localUri,
            )
          )
        }
      }

      // Preserve freshly enqueued optimistic entries until system DownloadManager exposes them
      val existingOptimistic =
        _downloads.value.filter { it.downloadId in trackedSnapshot && it.downloadId !in foundIds && it.status == DownloadStatus.PENDING }
      _downloads.value = (items + existingOptimistic).distinctBy { it.downloadId }.sortedByDescending { it.downloadId }
    }
  }
}
