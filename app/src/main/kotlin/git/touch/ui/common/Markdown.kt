package git.touch.ui.common

import android.content.Context
import android.text.method.LinkMovementMethod
import android.widget.TextView
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import io.noties.markwon.Markwon
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.ext.tasklist.TaskListPlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.ImagesPlugin
import io.noties.markwon.linkify.LinkifyPlugin

private fun buildMarkwon(ctx: Context): Markwon =
    Markwon.builder(ctx)
        .usePlugin(HtmlPlugin.create())
        .usePlugin(ImagesPlugin.create())
        .usePlugin(StrikethroughPlugin.create())
        .usePlugin(TablePlugin.create(ctx))
        .usePlugin(TaskListPlugin.create(ctx))
        .usePlugin(LinkifyPlugin.create())
        .build()

/**
 * Превращает относительные ссылки на картинки в README в абсолютные (raw.githubusercontent.com).
 * [rawBase] — например https://raw.githubusercontent.com/owner/repo/main/dir
 */
fun resolveRelativeImages(md: String, rawBase: String?): String {
    if (rawBase == null) return md
    fun abs(p: String): String {
        if (Regex("^(https?:|data:|#|mailto:)").containsMatchIn(p)) return p
        val clean = p.removePrefix("./")
        return if (clean.startsWith("/")) {
            rawBase.split("/").take(6).joinToString("/") + clean
        } else {
            "$rawBase/$clean"
        }
    }
    var out = Regex("!\\[([^\\]]*)\\]\\(([^)\\s]+)\\)").replace(md) { m ->
        "![${m.groupValues[1]}](${abs(m.groupValues[2])})"
    }
    out = Regex("src=\"([^\"]+)\"").replace(out) { m -> "src=\"${abs(m.groupValues[1])}\"" }
    return out
}

@Composable
fun Markdown(text: String, modifier: Modifier = Modifier, rawBase: String? = null) {
    val ctx = LocalContext.current
    val markwon = remember { buildMarkwon(ctx) }
    val color = MaterialTheme.colorScheme.onSurface.toArgb()
    val link = MaterialTheme.colorScheme.primary.toArgb()
    val prepared = remember(text, rawBase) { resolveRelativeImages(text, rawBase) }
    AndroidView(
        modifier = modifier,
        factory = { c ->
            TextView(c).apply {
                textSize = 14f
                movementMethod = LinkMovementMethod.getInstance()
            }
        },
        update = { tv ->
            tv.setTextColor(color)
            tv.setLinkTextColor(link)
            if (tv.tag != prepared) {
                tv.tag = prepared
                markwon.setMarkdown(tv, prepared)
            }
        },
    )
}
