package git.touch.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Счётчик изменений содержимого репозиториев: экраны перезагружаются, когда он растёт. */
object Bus {
    var contentVersion by mutableIntStateOf(0)
    fun contentChanged() {
        contentVersion++
    }
}

// ---- Аргументы навигации: URL-safe base64, чтобы не зависеть от экранирования ----
fun String.b64(): String =
    Base64.encodeToString(toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

fun String.unb64(): String =
    if (isEmpty()) "" else String(
        Base64.decode(this, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING),
        Charsets.UTF_8
    )

// ---- Время ----
fun parseIso(s: String?): Long? {
    if (s.isNullOrBlank()) return null
    return try {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        f.timeZone = TimeZone.getTimeZone("UTC")
        f.parse(s)?.time
    } catch (e: Exception) {
        null
    }
}

fun timeAgo(s: String?): String {
    val t = parseIso(s) ?: return ""
    val d = (System.currentTimeMillis() - t) / 1000
    return when {
        d < 60 -> "just now"
        d < 3600 -> "${d / 60} min ago"
        d < 86400 -> "${d / 3600} hr ago"
        d < 86400L * 30 -> "${d / 86400} days ago"
        else -> SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(t))
    }
}

fun fmtDate(s: String?): String {
    val t = parseIso(s) ?: return ""
    return SimpleDateFormat("d MMM yyyy, HH:mm", Locale("ru")).format(Date(t))
}

fun fmtDateEnglish(s: String?): String {
    val t = parseIso(s) ?: return ""
    return SimpleDateFormat("d MMM yyyy, HH:mm", Locale.US).format(Date(t))
}

// ---- Числа ----
fun fmtCount(n: Int): String = when {
    n >= 1_000_000 -> String.format(Locale.US, "%.1fM", n / 1_000_000.0)
    n >= 1000 -> String.format(Locale.US, "%.1fk", n / 1000.0)
    else -> n.toString()
}

fun fmtSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    bytes >= 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

// ---- Цвета ----
fun langColor(lang: String?): Color {
    val c = when (lang) {
        null -> return Color(0xFF8B949E)
        "Kotlin" -> 0xFFA97BFF
        "Java" -> 0xFFB07219
        "JavaScript" -> 0xFFF1E05A
        "TypeScript" -> 0xFF3178C6
        "Python" -> 0xFF3572A5
        "Go" -> 0xFF00ADD8
        "Rust" -> 0xFFDEA584
        "C" -> 0xFF555555
        "C++" -> 0xFFF34B7D
        "C#" -> 0xFF178600
        "Swift" -> 0xFFF05138
        "Ruby" -> 0xFF701516
        "PHP" -> 0xFF4F5D95
        "HTML" -> 0xFFE34C26
        "CSS" -> 0xFF563D7C
        "Shell" -> 0xFF89E051
        "Dart" -> 0xFF00B4AB
        "Vue" -> 0xFF41B883
        "Lua" -> 0xFF000080
        else -> {
            val h = (Math.abs(lang.hashCode()) % 360).toFloat()
            return Color.hsv(h, 0.55f, 0.85f)
        }
    }
    return Color(c)
}

fun labelColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor("#$hex"))
} catch (e: Exception) {
    Color(0xFF888888)
}

fun onColor(c: Color): Color = if (c.luminance() > 0.5f) Color.Black else Color.White

// ---- Системные действия ----
fun Context.toast(msg: String) {
    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}

fun Context.copyText(label: String, text: String) {
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    toast("Copied")
}

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        toast("Could not open link")
    }
}

fun Context.shareText(text: String) {
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

// ---- Файлы ----
fun extOf(name: String): String = name.substringAfterLast('.', "").lowercase()

val IMAGE_EXT = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp")
val MARKDOWN_EXT = setOf("md", "markdown", "mdx")
val CODE_EXT = setOf(
    "kt", "kts", "java", "js", "jsx", "ts", "tsx", "py", "go", "rs", "c", "h", "cpp", "hpp", "cc", "cs",
    "swift", "rb", "php", "dart", "lua", "sh", "bash", "zsh", "gradle", "json", "yml", "yaml", "toml",
    "xml", "html", "css", "scss", "sql", "vue", "svelte", "properties", "ini", "bat", "ps1", "pl", "r"
)
