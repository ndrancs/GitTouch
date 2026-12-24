package git.touch.data

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.ContextCompat
import git.touch.GitTouchApp
import org.json.JSONObject

internal data class DownloadTask(
    val id: Int,
    val url: String,
    val fileName: String,
    val accept: String?,
)

internal object DownloadQueue {
    private const val PREFS = "download_queue"
    private const val TASK_PREFIX = "task_"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun nextId(context: Context): Int {
        val preferences = prefs(context)
        val id = preferences.getInt("next_id", 1000) + 1
        check(preferences.edit().putInt("next_id", id).commit()) { "Could not save download ID" }
        return id
    }

    fun add(context: Context, task: DownloadTask) {
        val json = JSONObject()
            .put("url", task.url)
            .put("fileName", task.fileName)
            .put("accept", task.accept)
        check(prefs(context).edit().putString("$TASK_PREFIX${task.id}", json.toString()).commit()) {
            "Could not save download task"
        }
    }

    fun remove(context: Context, id: Int) {
        check(prefs(context).edit().remove("$TASK_PREFIX$id").commit()) { "Could not update download queue" }
    }

    fun tasks(context: Context): List<DownloadTask> =
        prefs(context).all.entries.mapNotNull { (key, value) ->
            if (!key.startsWith(TASK_PREFIX) || value !is String) return@mapNotNull null
            val id = key.removePrefix(TASK_PREFIX).toIntOrNull() ?: return@mapNotNull null
            val json = JSONObject(value)
            DownloadTask(id, json.getString("url"), json.getString("fileName"), json.optString("accept").ifEmpty { null })
        }.sortedBy { it.id }
}

/** Starts the app-owned download manager. Partial transfers are persisted and resumed automatically. */
object Downloader {
    /** Name safe for the public Downloads directory. */
    fun safeName(s: String): String = s.replace(Regex("[\\\\/:*?\"<>|]"), "_")

    fun download(url: String, fileName: String, accept: String? = null) {
        val context = GitTouchApp.instance
        val id = DownloadQueue.nextId(context)
        DownloadQueue.add(context, DownloadTask(id, url, safeName(fileName), accept))
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DownloadService::class.java).setAction(DownloadService.ACTION_PROCESS),
            )
            Toast.makeText(context, "Queued: ${safeName(fileName)}", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            DownloadQueue.remove(context, id)
            Toast.makeText(context, "Could not start download: ${errMsg(e)}", Toast.LENGTH_LONG).show()
            throw e
        }
    }

    internal fun resumePending(context: Context) {
        if (DownloadQueue.tasks(context).isEmpty()) return
        ContextCompat.startForegroundService(
            context,
            Intent(context, DownloadService::class.java).setAction(DownloadService.ACTION_PROCESS),
        )
    }
}
