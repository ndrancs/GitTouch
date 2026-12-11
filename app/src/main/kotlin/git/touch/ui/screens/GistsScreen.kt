@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Gist
import git.touch.data.errMsg
import git.touch.ui.Routes
import git.touch.ui.common.BackBar
import git.touch.ui.common.CenterLoading
import git.touch.ui.common.ConfirmDialog
import git.touch.ui.common.ErrorBox
import git.touch.ui.common.MenuBar
import git.touch.ui.common.PagedList
import git.touch.ui.common.PagedLoader
import git.touch.ui.common.StateHolder
import git.touch.ui.common.ValueLoader
import git.touch.util.copyText
import git.touch.util.openUrl
import git.touch.util.timeAgo
import git.touch.util.toast
import kotlinx.coroutines.launch

@Composable
fun GistsScreen(nav: NavController, onMenu: () -> Unit) {
    val holder: StateHolder = viewModel()
    val loader = holder.remember("gists") { PagedLoader<Gist>(holder.scope) { p -> Api.gists(p) } }
    Scaffold(
        topBar = { MenuBar("Gists", onMenu) },
        floatingActionButton = {
            FloatingActionButton(onClick = { nav.navigate(Routes.NEW_GIST) }) { Icon(Icons.Default.Add, "Новый gist") }
        },
    ) { pad ->
        PagedList(
            loader = loader,
            modifier = Modifier.padding(pad).fillMaxSize(),
            emptyText = "Gists пока нет",
            emptyIcon = Icons.Default.Code,
            key = { it.id },
        ) { g ->
            val first = g.files.values.firstOrNull()?.filename ?: "(пусто)"
            ListItem(
                headlineContent = { Text(first, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                supportingContent = {
                    Text(
                        (g.description?.takeIf { it.isNotBlank() } ?: "Без описания") +
                            " · ${g.files.size} файл(ов) · ${timeAgo(g.updated_at)}",
                        maxLines = 2,
                    )
                },
                leadingContent = { Icon(if (g.isPublic) Icons.Default.Code else Icons.Default.Lock, null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { nav.navigate(Routes.gist(g.id)) },
            )
        }
    }
}

@Composable
fun GistScreen(nav: NavController, id: String) {
    val holder: StateHolder = viewModel()
    val loader = holder.remember("gist") { ValueLoader(holder.scope) { Api.gist(id) } }
    LaunchedEffect(loader) { loader.ensureLoaded() }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    val g = loader.value
    val err = loader.error

    Scaffold(
        topBar = {
            BackBar("Gist", onBack = { nav.popBackStack() }, actions = {
                if (g != null) {
                    IconButton(onClick = { ctx.openUrl(g.html_url) }) { Icon(Icons.AutoMirrored.Filled.OpenInNew, "В браузере") }
                    IconButton(onClick = { confirm = true }) { Icon(Icons.Default.Delete, "Удалить") }
                }
            })
        },
    ) { pad ->
        when {
            g != null -> LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
                if (!g.description.isNullOrBlank()) {
                    item("desc") { Text(g.description, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge) }
                }
                items(g.files.values.toList()) { f ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column {
                            Row(Modifier.padding(start = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(f.filename, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                IconButton(onClick = { ctx.copyText(f.filename, f.content ?: "") }) {
                                    Icon(Icons.Default.ContentCopy, "Копировать")
                                }
                            }
                            SelectionContainer {
                                Text(
                                    f.content ?: "(содержимое слишком большое — откройте в браузере)",
                                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
            err != null -> ErrorBox(err, Modifier.padding(pad).fillMaxSize()) { loader.reload() }
            else -> CenterLoading(Modifier.padding(pad).fillMaxSize())
        }
    }

    if (confirm) {
        ConfirmDialog(
            title = "Удалить gist?",
            text = "Это действие необратимо.",
            confirmLabel = "Удалить",
            destructive = true,
            onDismiss = { confirm = false },
            onConfirm = {
                confirm = false
                scope.launch {
                    try {
                        Api.deleteGist(id)
                        nav.popBackStack()
                    } catch (e: Exception) {
                        ctx.toast(errMsg(e))
                    }
                }
            },
        )
    }
}

@Composable
fun NewGistScreen(nav: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var desc by remember { mutableStateOf("") }
    var filename by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(topBar = { BackBar("Новый gist", onBack = { nav.popBackStack() }) }) { pad ->
        Column(
            Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Описание") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = filename, onValueChange = { filename = it },
                label = { Text("Имя файла (например main.kt)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = content, onValueChange = { content = it },
                label = { Text("Код") }, minLines = 8, modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Публичный", Modifier.weight(1f))
                Switch(checked = isPublic, onCheckedChange = { isPublic = it })
            }
            Button(
                enabled = filename.isNotBlank() && content.isNotBlank() && !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            val g = Api.createGist(desc.trim(), isPublic, filename.trim(), content)
                            nav.navigate(Routes.gist(g.id)) { popUpTo(Routes.NEW_GIST) { inclusive = true } }
                        } catch (e: Exception) {
                            ctx.toast(errMsg(e))
                        }
                        busy = false
                    }
                },
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Создать gist")
            }
        }
    }
}
