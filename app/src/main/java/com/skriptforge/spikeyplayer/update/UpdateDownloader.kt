package com.skriptforge.spikeyplayer.update

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lädt die Update-APK per DownloadManager in getExternalFilesDir(DIRECTORY_DOWNLOADS).
 * Dieses Verzeichnis gehört der App, es braucht keine Speicher-Berechtigung.
 */
class UpdateDownloader(context: Context) {

    private val appContext = context.applicationContext
    private val downloadManager = appContext.getSystemService(DownloadManager::class.java)

    private val downloadDir: File?
        get() = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)

    private fun apkFiles(): List<File> =
        downloadDir?.listFiles { file -> file.isFile && file.name.endsWith(".apk", ignoreCase = true) }
            ?.toList().orEmpty()

    private fun targetFile(info: UpdateInfo): File? =
        downloadDir?.let { File(it, "$FILE_PREFIX${info.version}.apk") }

    /** Löscht alle bisher heruntergeladenen Update-APKs. */
    fun deleteOldApks() {
        apkFiles().forEach { it.delete() }
    }

    /** Räumt APKs auf, deren Version nicht neuer ist als die installierte (z. B. nach erfolgreichem Update). */
    fun deleteApksNotNewerThan(installedVersion: String) {
        apkFiles().forEach { file ->
            val version = file.name.removePrefix(FILE_PREFIX).removeSuffix(".apk")
            if (!file.name.startsWith(FILE_PREFIX) || VersionComparator.compare(version, installedVersion) <= 0) {
                file.delete()
            }
        }
    }

    /** Eine bereits vollständig geladene APK für [info], falls vorhanden (Größe stimmt mit GitHub überein). */
    fun existingDownload(info: UpdateInfo): File? =
        targetFile(info)?.takeIf { info.apkSize > 0 && it.isFile && it.length() == info.apkSize }

    /**
     * Startet den Download und wartet auf das Ende. [onProgress] bekommt 0..1 oder null,
     * solange die Gesamtgröße unbekannt ist. Liefert die Datei oder null bei einem Fehler.
     * Wird die Coroutine abgebrochen, wird auch der Download entfernt.
     */
    suspend fun download(info: UpdateInfo, onProgress: (Float?) -> Unit): File? = withContext(Dispatchers.IO) {
        val target = targetFile(info) ?: return@withContext null
        val dm = downloadManager ?: return@withContext null
        deleteOldApks()

        val fileName = target.name
        val request = DownloadManager.Request(info.apkUrl.toUri())
            .setTitle("Spikey Player ${info.version}")
            .setMimeType(APK_MIME_TYPE)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, fileName)

        val id = try {
            dm.enqueue(request)
        } catch (_: Exception) {
            return@withContext null
        }

        try {
            awaitDownload(dm, id, target, onProgress)
        } catch (e: CancellationException) {
            dm.remove(id)
            throw e
        }
    }

    private suspend fun awaitDownload(
        dm: DownloadManager,
        id: Long,
        target: File,
        onProgress: (Float?) -> Unit
    ): File? {
        while (true) {
            val status = queryStatus(dm, id) ?: return null // Download wurde entfernt
            when (status.state) {
                DownloadManager.STATUS_SUCCESSFUL -> return target.takeIf { it.isFile && it.length() > 0 }
                DownloadManager.STATUS_FAILED -> {
                    dm.remove(id)
                    return null
                }
                else -> onProgress(
                    if (status.total > 0) (status.downloaded.toFloat() / status.total).coerceIn(0f, 1f) else null
                )
            }
            delay(POLL_INTERVAL_MS)
        }
    }

    private class Status(val state: Int, val downloaded: Long, val total: Long)

    private fun queryStatus(dm: DownloadManager, id: Long): Status? =
        dm.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            Status(
                state = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            )
        }

    companion object {
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val FILE_PREFIX = "spikey-player-update-"
        private const val POLL_INTERVAL_MS = 500L
    }
}
