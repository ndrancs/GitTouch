package git.touch.data

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import git.touch.GitTouchApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicInteger

/**
 * Скачивание ZIP / tar.gz / файлов релизов / файлов репозитория.
 * Работает в scope приложения, поэтому не прерывается при выходе с экрана.
 * Файлы попадают в «Загрузки/GitTouch».
 */
object Downloader {
    private const val CHANNEL = "downloads"
    private val ids = AtomicInteger(1000)
    private val main = Handler(Looper.getMainLooper())

    private fun toast(ctx: Context, msg: String) {
        main.post { Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show() }
    }

    private fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW)
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun mimeOf(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "zip" -> "application/zip"
            "gz", "tgz" -> "application/gzip"
            "apk" -> "application/vnd.android.package-archive"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    private fun notify(ctx: Context, id: Int, b: NotificationCompat.Builder) {
        try {
            NotificationManagerCompat.from(ctx).notify(id, b.build())
        } catch (e: SecurityException) {
            // нет разрешения на уведомления — не критично
        }
    }

    /** Имя файла, безопасное для файловой системы. */
    fun safeName(s: String): String = s.replace(Regex("[\\\\/:*?\"<>|]"), "_")

    fun download(url: String, fileName: String, accept: String? = null) {
        val ctx = GitTouchApp.instance
        val name = safeName(fileName)
        val id = ids.incrementAndGet()
        ensureChannel(ctx)
        toast(ctx, "Downloading: $name")
        GitTouchApp.scope.launch(Dispatchers.IO) {
            val base = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(name)
                .setOnlyAlertOnce(true)
            try {
                notify(ctx, id, base.setProgress(0, 0, true).setOngoing(true))
                val rb = Request.Builder().url(url).header("X-GitHub-Api-Version", "2022-11-28")
                if (accept != null) rb.header("Accept", accept)
                val token = Session.token
                if (!token.isNullOrBlank() && url.startsWith(Api.BASE)) {
                    rb.header("Authorization", "Bearer $token")
                }
                Api.client.newCall(rb.build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw ApiException(resp.code, "Download failed: HTTP ${resp.code}")
                    val body = resp.body ?: throw ApiException(resp.code, "Empty response")
                    val total = body.contentLength()
                    val (out, finish) = openOutput(ctx, name)
                    var done = 0L
                    var lastPct = -1
                    out.use { o ->
                        body.byteStream().use { input ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                o.write(buf, 0, n)
                                done += n
                                if (total > 0) {
                                    val pct = (done * 100 / total).toInt()
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        notify(ctx, id, base.setProgress(100, pct, false).setOngoing(true))
                                    }
                                }
                            }
                        }
                    }
                    finish()
                }
                val open = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val pi = PendingIntent.getActivity(ctx, id, open, PendingIntent.FLAG_IMMUTABLE)
                notify(
                    ctx, id,
                    NotificationCompat.Builder(ctx, CHANNEL)
                        .setSmallIcon(android.R.drawable.stat_sys_download_done)
                        .setContentTitle(name)
                        .setContentText("Saved to Downloads/GitTouch")
                        .setContentIntent(pi)
                        .setAutoCancel(true)
                )
                toast(ctx, "Downloaded: $name")
            } catch (e: Exception) {
                notify(
                    ctx, id,
                    NotificationCompat.Builder(ctx, CHANNEL)
                        .setSmallIcon(android.R.drawable.stat_notify_error)
                        .setContentTitle(name)
                        .setContentText(errMsg(e))
                        .setAutoCancel(true)
                )
                toast(ctx, "Error: ${errMsg(e)}")
            }
        }
    }

    /** Возвращает поток записи и функцию «завершить» (нужна для MediaStore). */
    private fun openOutput(ctx: Context, name: String): Pair<OutputStream, () -> Unit> {
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mimeOf(name))
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GitTouch")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw ApiException(0, "Could not create file in Downloads")
            val stream = ctx.contentResolver.openOutputStream(uri)
                ?: throw ApiException(0, "Could not open file for writing")
            val finish: () -> Unit = {
                val v = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                ctx.contentResolver.update(uri, v, null, null)
            }
            return Pair(stream, finish)
        }
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "GitTouch")
        dir.mkdirs()
        var f = File(dir, name)
        var i = 1
        while (f.exists()) {
            val stem = name.substringBeforeLast('.', name)
            val ext = name.substringAfterLast('.', "")
            f = File(dir, if (ext.isEmpty()) "$stem ($i)" else "$stem ($i).$ext")
            i++
        }
        val stream = FileOutputStream(f)
        val noop: () -> Unit = { }
        return Pair(stream, noop)
    }
}
