package git.touch.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.DownloadManager
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.PowerManager
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.math.pow

class DownloadService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var worker: Job? = null
    @Volatile private var latestStartId = 0
    @Volatile private var activeTaskId: Int? = null
    @Volatile private var activeTransfer: Job? = null
    @Volatile private var activeCall: okhttp3.Call? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        startForeground(SERVICE_NOTIFICATION_ID, serviceNotification("Preparing downloads…"))
        if (intent?.action == ACTION_CANCEL) {
            cancelDownload(intent.getIntExtra(EXTRA_DOWNLOAD_ID, -1))
        }
        processQueue()
        return START_STICKY
    }

    override fun onDestroy() {
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun processQueue() {
        if (worker?.isActive == true) return
        worker = serviceScope.launch {
            while (isActive) {
                val task = DownloadQueue.tasks(this@DownloadService).firstOrNull() ?: break
                activeTaskId = task.id
                val transfer = launch { runTask(task) }
                activeTransfer = transfer
                transfer.join()
                activeTransfer = null
                if (cancelledIds.remove(task.id)) {
                    partFile(task.id).delete()
                    DownloadQueue.remove(this@DownloadService, task.id)
                    showCancelled(task)
                }
                activeTaskId = null
            }
            worker = null
            if (DownloadQueue.tasks(this@DownloadService).isNotEmpty()) {
                processQueue()
                return@launch
            }
            val stopId = latestStartId
            if (DownloadQueue.tasks(this@DownloadService).isEmpty() && stopSelfResult(stopId)) {
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
            }
        }
    }

    private fun cancelDownload(id: Int) {
        val task = DownloadQueue.tasks(this).firstOrNull { it.id == id } ?: return
        if (activeTaskId == id) {
            cancelledIds.add(id)
            DownloadQueue.remove(this, id)
            activeCall?.cancel()
            activeTransfer?.cancel()
        } else {
            DownloadQueue.remove(this, id)
            partFile(id).delete()
            notifyCancelled(id, task.fileName)
        }
        processQueue()
    }

    private suspend fun runTask(task: DownloadTask) {
        val partial = partFile(task.id)
        var attempts = 0
        notify(task.id, downloadNotification(task, "Starting download…"))
        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                if (cancelledIds.contains(task.id)) throw CancellationException("Download cancelled")
                try {
                    acquireWakeLock()
                    transfer(task, partial)
                    currentCoroutineContext().ensureActive()
                    saveToDownloads(task, partial)
                    DownloadQueue.remove(this, task.id)
                    partial.delete()
                    showComplete(task)
                    return
                } catch (e: CancellationException) {
                    throw e
                } catch (e: DownloadHttpException) {
                    currentCoroutineContext().ensureActive()
                    if (!e.retryable) {
                        partial.delete()
                        DownloadQueue.remove(this, task.id)
                        showFailed(task, errMsg(e))
                        return
                    }
                    attempts++
                    val seconds = min(60L, 2.0.pow(min(attempts - 1, 6).toDouble()).toLong())
                    showRetrying(task, seconds)
                    releaseWakeLock()
                    delay(seconds * 1000)
                } catch (e: IOException) {
                    currentCoroutineContext().ensureActive()
                    attempts++
                    val seconds = min(60L, 2.0.pow(min(attempts - 1, 6).toDouble()).toLong())
                    showRetrying(task, seconds)
                    releaseWakeLock()
                    delay(seconds * 1000)
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    partial.delete()
                    DownloadQueue.remove(this, task.id)
                    showFailed(task, errMsg(e))
                    return
                }
            }
        } finally {
            releaseWakeLock()
        }
    }

    private suspend fun transfer(task: DownloadTask, partial: File) = withContext(Dispatchers.IO) {
        partial.parentFile?.mkdirs()
        val offset = if (partial.exists()) partial.length() else 0L
        val request = Request.Builder()
            .url(task.url)
            .header("X-GitHub-Api-Version", "2022-11-28")
            .apply {
                if (task.accept != null) header("Accept", task.accept)
                if (offset > 0) header("Range", "bytes=$offset-")
                val token = Session.token
                if (!token.isNullOrBlank() && task.url.startsWith(Api.BASE)) {
                    header("Authorization", "Bearer $token")
                }
            }
            .build()
        val call = Api.client.newCall(request)
        activeCall = call
        val job = currentCoroutineContext()[Job]
        val cancelHandle = job?.invokeOnCompletion { if (job.isCancelled) call.cancel() }
        try {
            call.execute().use { response ->
                if (response.code == 416) {
                    partial.delete()
                    throw IOException("Server rejected the resume offset")
                }
                if (!response.isSuccessful) {
                    throw DownloadHttpException(response.code, "Download failed: HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty download response")
                val range = response.header("Content-Range")
                val append = response.code == 206 && offset > 0
                val expectedTotal = if (response.code == 206) {
                    val match = CONTENT_RANGE.matchEntire(range.orEmpty())
                        ?: throw IOException("Invalid partial response range")
                    val start = match.groupValues[1].toLong()
                    if (start != offset) {
                        partial.delete()
                        throw IOException("Server returned a mismatched resume range")
                    }
                    match.groupValues[3].toLongOrNull()
                } else {
                    body.contentLength().takeIf { it >= 0 }
                }
                val startOffset = if (append) offset else 0L
                val output = FileOutputStream(partial, append)
                output.use { file ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var received = 0L
                        var lastPercent = -1
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            file.write(buffer, 0, count)
                            received += count
                            val total = expectedTotal ?: -1L
                            val percent = if (total > 0) {
                                ((startOffset + received) * 100 / total).toInt().coerceIn(0, 100)
                            } else -1
                            if (percent != lastPercent) {
                                lastPercent = percent
                                updateProgress(task, startOffset + received, total)
                            }
                        }
                        file.fd.sync()
                        if (expectedTotal != null && partial.length() != expectedTotal) {
                            throw IOException("Download ended before the file was complete")
                        }
                    }
                }
            }
        } finally {
            cancelHandle?.dispose()
            activeCall = null
        }
    }

    private suspend fun saveToDownloads(task: DownloadTask, partial: File) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, task.fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeOf(task.fileName))
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GitTouch")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Could not create file in Downloads")
        try {
            contentResolver.openOutputStream(uri)?.use { output ->
                partial.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                }
            } ?: throw IOException("Could not open file for writing")
            currentCoroutineContext().ensureActive()
            val completed = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            if (contentResolver.update(uri, completed, null, null) == 0) {
                throw IOException("Could not finish saving file to Downloads")
            }
        } catch (e: Exception) {
            contentResolver.delete(uri, null, null)
            throw e
        }
    }

    private fun partFile(id: Int): File = File(File(filesDir, "downloads"), "$id.part")

    private fun mimeOf(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        return when (extension) {
            "zip" -> "application/zip"
            "gz", "tgz" -> "application/gzip"
            "apk" -> "application/vnd.android.package-archive"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    private fun serviceNotification(title: String): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("GitTouch downloads")
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    @Synchronized
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GitTouch:downloads")
            .apply {
                setReferenceCounted(false)
                acquire()
            }
    }

    @Synchronized
    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    private fun notify(id: Int, notification: Notification) {
        try {
            NotificationManagerCompat.from(this).notify(id, notification)
        } catch (e: SecurityException) {
            // Foreground service still runs if notification permission is denied.
        }
    }

    private fun downloadNotification(task: DownloadTask, content: String, progress: Pair<Int, Int>? = null): Notification {
        val cancelIntent = Intent(this, DownloadService::class.java)
            .setAction(ACTION_CANCEL)
            .putExtra(EXTRA_DOWNLOAD_ID, task.id)
        val cancel = PendingIntent.getService(
            this,
            task.id,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(task.fileName)
            .setContentText(content)
            .setOnlyAlertOnce(true)
            .setOngoing(
                progress != null || content.startsWith("Connection lost") ||
                    content == "Starting download…" || content == "Downloading…",
            )
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancel)
            .apply {
                if (progress != null) setProgress(progress.second, progress.first, false)
            }
            .build()
    }

    private fun updateProgress(task: DownloadTask, done: Long, total: Long) {
        val progress = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) to 100 else null
        notify(task.id, downloadNotification(task, "Downloading…", progress))
    }

    private fun showRetrying(task: DownloadTask, seconds: Long) {
        notify(task.id, downloadNotification(task, "Connection lost. Resuming in ${seconds}s"))
    }

    private fun showComplete(task: DownloadTask) {
        val open = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(this, task.id, open, PendingIntent.FLAG_IMMUTABLE)
        notify(
            task.id,
            NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(task.fileName)
                .setContentText("Saved to Downloads/GitTouch")
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun showFailed(task: DownloadTask, message: String) {
        notify(
            task.id,
            NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle(task.fileName)
                .setContentText(message)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun showCancelled(task: DownloadTask) = notifyCancelled(task.id, task.fileName)

    private fun notifyCancelled(id: Int, name: String) {
        notify(
            id,
            NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(name)
                .setContentText("Download cancelled")
                .setAutoCancel(true)
                .build(),
        )
    }

    companion object {
        const val ACTION_PROCESS = "git.touch.download.PROCESS"
        const val ACTION_CANCEL = "git.touch.download.CANCEL"
        const val EXTRA_DOWNLOAD_ID = "download_id"
        private const val CHANNEL = "downloads"
        private const val SERVICE_NOTIFICATION_ID = 999
        private val CONTENT_RANGE = Regex("bytes (\\d+)-(\\d+)/(\\d+|\\*)")
        private val cancelledIds = ConcurrentHashMap.newKeySet<Int>()
    }
}

private class DownloadHttpException(val code: Int, message: String) : Exception(message) {
    val retryable: Boolean = code == 408 || code == 429 || code in 500..599
}
