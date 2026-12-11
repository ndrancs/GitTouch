package git.touch.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import git.touch.data.PrFile
import git.touch.ui.theme.Gh

private const val MAX_PATCH_LINES = 1500

@Composable
fun PatchText(patch: String, modifier: Modifier = Modifier) {
    val addBg = Gh.green.copy(alpha = 0.18f)
    val delBg = Gh.red.copy(alpha = 0.18f)
    val hunk = Gh.blue
    val normal = MaterialTheme.colorScheme.onSurface
    val text: AnnotatedString = remember(patch, addBg, delBg, hunk, normal) {
        val lines = patch.split("\n")
        buildAnnotatedString {
            for (l in lines.take(MAX_PATCH_LINES)) {
                val style = when {
                    l.startsWith("@@") -> SpanStyle(color = hunk)
                    l.startsWith("+") -> SpanStyle(background = addBg, color = normal)
                    l.startsWith("-") -> SpanStyle(background = delBg, color = normal)
                    else -> SpanStyle(color = normal)
                }
                withStyle(style) { append(l.ifEmpty { " " }) }
                append("\n")
            }
            if (lines.size > MAX_PATCH_LINES) append("… показаны первые $MAX_PATCH_LINES строк")
        }
    }
    Text(
        text,
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(8.dp),
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        softWrap = false,
    )
}

@Composable
fun DiffFileCard(file: PrFile, startExpanded: Boolean = false) {
    var expanded by remember { mutableStateOf(startExpanded) }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        file.filename,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row {
                        Text(file.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("  +${file.additions}", style = MaterialTheme.typography.labelSmall, color = Gh.green)
                        Text("  −${file.deletions}", style = MaterialTheme.typography.labelSmall, color = Gh.red)
                    }
                }
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
            }
            AnimatedVisibility(expanded) {
                val patch = file.patch
                if (patch.isNullOrEmpty()) {
                    Text(
                        "Нет текстового диффа (бинарный или слишком большой файл)",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    PatchText(patch)
                }
            }
        }
    }
}
