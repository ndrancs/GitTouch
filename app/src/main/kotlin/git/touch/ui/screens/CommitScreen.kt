@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Downloader
import git.touch.data.PrFile
import git.touch.ui.common.Avatar
import git.touch.ui.common.BackBar
import git.touch.ui.common.CenterLoading
import git.touch.ui.common.DiffFileCard
import git.touch.ui.common.ErrorBox
import git.touch.ui.common.StateHolder
import git.touch.ui.common.ValueLoader
import git.touch.ui.theme.Gh
import git.touch.util.copyText
import git.touch.util.fmtDate
import git.touch.util.openUrl

@Composable
fun CommitScreen(nav: NavController, owner: String, name: String, sha: String) {
    val holder: StateHolder = viewModel()
    val loader = holder.remember("commit") { ValueLoader(holder.scope) { Api.commit(owner, name, sha) } }
    LaunchedEffect(loader) { loader.ensureLoaded() }
    val ctx = LocalContext.current
    val c = loader.value
    val err = loader.error

    Scaffold(
        topBar = {
            BackBar(
                title = "Коммит ${sha.take(7)}",
                subtitle = "$owner/$name",
                onBack = { nav.popBackStack() },
                actions = {
                    IconButton(onClick = { ctx.copyText("sha", sha) }) { Icon(Icons.Default.ContentCopy, "Копировать SHA") }
                    IconButton(onClick = {
                        Downloader.download(Api.zipballUrl(owner, name, sha), "$name-${sha.take(7)}.zip")
                    }) { Icon(Icons.Default.Download, "Скачать ZIP на этом коммите") }
                    IconButton(onClick = { ctx.openUrl("https://github.com/$owner/$name/commit/$sha") }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, "В браузере")
                    }
                },
            )
        },
    ) { pad ->
        when {
            c != null -> LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
                item("info") {
                    Column(Modifier.padding(16.dp)) {
                        val lines = c.commit.message.split("\n", limit = 2)
                        Text(lines[0], style = MaterialTheme.typography.titleMedium)
                        if (lines.size > 1 && lines[1].isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(lines[1].trim(), style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(c.author?.avatar_url, 28.dp)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(c.author?.login ?: c.commit.author.name, style = MaterialTheme.typography.titleSmall)
                                Text(fmtDate(c.commit.author.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(c.sha, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val st = c.stats
                        if (st != null) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("${c.files.size} файл(ов)", style = MaterialTheme.typography.labelMedium)
                                Text("+${st.additions}", style = MaterialTheme.typography.labelMedium, color = Gh.green)
                                Text("−${st.deletions}", style = MaterialTheme.typography.labelMedium, color = Gh.red)
                            }
                        }
                    }
                    HorizontalDivider()
                }
                items(c.files) { f: PrFile -> DiffFileCard(f) }
            }
            err != null -> ErrorBox(err, Modifier.padding(pad).fillMaxSize()) { loader.reload() }
            else -> CenterLoading(Modifier.padding(pad).fillMaxSize())
        }
    }
}
