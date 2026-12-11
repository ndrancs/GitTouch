@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package git.touch.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Comment
import git.touch.data.Issue
import git.touch.data.PrFile
import git.touch.data.PullRequest
import git.touch.data.errMsg
import git.touch.ui.Routes
import git.touch.ui.common.Avatar
import git.touch.ui.common.BackBar
import git.touch.ui.common.CenterLoading
import git.touch.ui.common.DiffFileCard
import git.touch.ui.common.ErrorBox
import git.touch.ui.common.Markdown
import git.touch.ui.common.PagedList
import git.touch.ui.common.PagedLoader
import git.touch.ui.common.StateHolder
import git.touch.ui.common.ValueLoader
import git.touch.ui.theme.Gh
import git.touch.util.Bus
import git.touch.util.fmtDate
import git.touch.util.labelColor
import git.touch.util.onColor
import git.touch.util.openUrl
import git.touch.util.shareText
import git.touch.util.timeAgo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class IssueVM(
    val owner: String,
    val repo: String,
    val number: Int,
    val isPr: Boolean,
    private val scope: CoroutineScope,
) {
    val issue = ValueLoader(scope) { Api.issue(owner, repo, number) }
    val pull = ValueLoader(scope) { Api.pull(owner, repo, number) }
    val files = ValueLoader(scope) { Api.pullFiles(owner, repo, number) }
    val comments = PagedLoader<Comment>(scope) { p -> Api.issueComments(owner, repo, number, p) }

    var draft by mutableStateOf("")
    var sending by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var tab by mutableStateOf(0)

    init {
        issue.ensureLoaded()
        if (isPr) pull.ensureLoaded()
    }

    fun send(onError: (String) -> Unit) {
        val text = draft.trim()
        if (text.isEmpty() || sending) return
        sending = true
        scope.launch {
            try {
                Api.addComment(owner, repo, number, text)
                draft = ""
                comments.refresh(false)
                issue.reload()
            } catch (e: Exception) {
                onError(errMsg(e))
            }
            sending = false
        }
    }

    fun toggleState(onError: (String) -> Unit) {
        val open = issue.value?.state == "open"
        busy = true
        scope.launch {
            try {
                Api.setIssueState(owner, repo, number, if (open) "closed" else "open")
                issue.reload()
                if (isPr) pull.reload()
                comments.refresh(false)
                Bus.contentChanged()
            } catch (e: Exception) {
                onError(errMsg(e))
            }
            busy = false
        }
    }

    fun merge(method: String, onError: (String) -> Unit) {
        busy = true
        scope.launch {
            try {
                Api.mergePull(owner, repo, number, method)
                issue.reload()
                pull.reload()
                comments.refresh(false)
                Bus.contentChanged()
            } catch (e: Exception) {
                onError(errMsg(e))
            }
            busy = false
        }
    }
}

@Composable
fun IssueScreen(nav: NavController, owner: String, name: String, number: Int, isPr: Boolean) {
    val holder: StateHolder = viewModel()
    val vm = holder.remember("issue") { IssueVM(owner, name, number, isPr, holder.scope) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var mergeDialog by remember { mutableStateOf(false) }
    var method by remember { mutableStateOf("merge") }

    fun msg(s: String) {
        scope.launch { snack.showSnackbar(s) }
    }

    val issue = vm.issue.value
    val pull = vm.pull.value
    val url = "https://github.com/$owner/$name/${if (isPr) "pull" else "issues"}/$number"

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            BackBar(
                title = (if (isPr) "Pull request #" else "Issue #") + number,
                subtitle = "$owner/$name",
                onBack = { nav.popBackStack() },
                actions = {
                    IconButton(onClick = { ctx.shareText(url) }) { Icon(Icons.Default.Share, "Поделиться") }
                    IconButton(onClick = { ctx.openUrl(url) }) { Icon(Icons.AutoMirrored.Filled.OpenInNew, "В браузере") }
                },
            )
        },
        bottomBar = {
            if (issue != null) {
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier.navigationBarsPadding().imePadding(),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
                        OutlinedTextField(
                            value = vm.draft,
                            onValueChange = { vm.draft = it },
                            placeholder = { Text("Комментарий…") },
                            modifier = Modifier.weight(1f),
                            maxLines = 4,
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = { vm.send(::msg) }, enabled = vm.draft.isNotBlank() && !vm.sending) {
                            if (vm.sending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Icon(Icons.AutoMirrored.Filled.Send, "Отправить", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
    ) { pad ->
        val err = vm.issue.error
        if (issue == null) {
            if (err != null) ErrorBox(err, Modifier.padding(pad).fillMaxSize()) { vm.issue.reload() }
            else CenterLoading(Modifier.padding(pad).fillMaxSize())
        } else {
            val header: LazyListScope.() -> Unit = {
                issueHeader(vm, issue, pull, ::msg) { mergeDialog = true }
                if (vm.isPr) {
                    item("tabs") {
                        TabRow(selectedTabIndex = vm.tab, containerColor = MaterialTheme.colorScheme.background) {
                            Tab(selected = vm.tab == 0, onClick = { vm.tab = 0 }, text = { Text("Обсуждение") })
                            Tab(selected = vm.tab == 1, onClick = { vm.tab = 1; vm.files.ensureLoaded() }, text = {
                                Text("Файлы" + (pull?.changed_files?.let { " ($it)" } ?: ""))
                            })
                        }
                    }
                }
            }
            Column(Modifier.padding(pad).consumeWindowInsets(pad).fillMaxSize()) {
                if (vm.isPr && vm.tab == 1) {
                    val files = vm.files.value
                    val ferr = vm.files.error
                    LazyColumn(Modifier.fillMaxSize()) {
                        header()
                        when {
                            files != null -> items(files) { f: PrFile -> DiffFileCard(f) }
                            ferr != null -> item { ErrorBox(ferr, Modifier.fillMaxWidth().padding(24.dp)) { vm.files.reload() } }
                            else -> item { CenterLoading(Modifier.fillMaxWidth().height(160.dp)) }
                        }
                    }
                } else {
                    PagedList(
                        loader = vm.comments,
                        modifier = Modifier.fillMaxSize(),
                        emptyText = "Комментариев пока нет",
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp),
                        key = { it.id },
                        header = header,
                    ) { c: Comment -> CommentCard(c) }
                }
            }
        }
    }

    if (mergeDialog) {
        AlertDialog(
            onDismissRequest = { mergeDialog = false },
            title = { Text("Merge pull request") },
            text = {
                Column {
                    listOf(
                        "merge" to "Merge commit",
                        "squash" to "Squash and merge",
                        "rebase" to "Rebase and merge",
                    ).forEach { (k, label) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { method = k },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = method == k, onClick = { method = k })
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { mergeDialog = false; vm.merge(method, ::msg) }) { Text("Merge") }
            },
            dismissButton = { TextButton(onClick = { mergeDialog = false }) { Text("Отмена") } },
        )
    }
}

private fun LazyListScope.issueHeader(
    vm: IssueVM,
    issue: Issue,
    pull: PullRequest?,
    msg: (String) -> Unit,
    onMerge: () -> Unit,
) {
    item("title") {
        val merged = pull?.merged == true || pull?.merged_at != null
        val open = issue.state == "open"
        val (icon, color, label) = when {
            merged -> Triple(Icons.Default.CallMerge, Gh.purple, "Merged")
            open -> Triple(if (vm.isPr) Icons.Default.CallSplit else Icons.Default.ErrorOutline, Gh.green, "Open")
            else -> Triple(if (vm.isPr) Icons.Default.Cancel else Icons.Default.CheckCircle, if (vm.isPr) Gh.red else Gh.purple, "Closed")
        }
        Column(Modifier.padding(16.dp)) {
            Text(issue.title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(50), color = color) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, Modifier.size(16.dp), tint = androidx.compose.ui.graphics.Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium, color = androidx.compose.ui.graphics.Color.White)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "${issue.user.login} · ${timeAgo(issue.created_at)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (issue.labels.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    issue.labels.forEach { l ->
                        val c = labelColor(l.color)
                        Surface(shape = RoundedCornerShape(50), color = c) {
                            Text(l.name, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = onColor(c))
                        }
                    }
                }
            }
            if (pull != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "${pull.head.label ?: pull.head.ref} → ${pull.base.ref}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "${pull.commits} коммит(ов) · +${pull.additions} −${pull.deletions} · ${pull.changed_files} файл(ов)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!merged) {
                    OutlinedButton(onClick = { vm.toggleState(msg) }, enabled = !vm.busy) {
                        Text(if (open) "Закрыть" else "Открыть снова")
                    }
                }
                if (vm.isPr && open && !merged && pull != null && pull.mergeable != false && !pull.draft) {
                    FilledTonalButton(onClick = onMerge, enabled = !vm.busy) {
                        Icon(Icons.Default.CallMerge, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Merge")
                    }
                }
            }
            if (pull != null && pull.mergeable == false && open) {
                Spacer(Modifier.height(6.dp))
                Text("Есть конфликты — слияние недоступно", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
    item("body") {
        val body = issue.body
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(issue.user.avatar_url, 28.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(issue.user.login, style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(8.dp))
                if (body.isNullOrBlank()) {
                    Text("Описание не указано", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Markdown(body, Modifier.fillMaxWidth())
                }
            }
        }
    }
    item("sep") { Spacer(Modifier.height(4.dp)) }
}

@Composable
private fun CommentCard(c: Comment) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(c.user.avatar_url, 28.dp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(c.user.login, style = MaterialTheme.typography.titleSmall)
                    Text(fmtDate(c.created_at), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            Markdown(c.body ?: "", Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun NewIssueScreen(nav: NavController, owner: String, name: String) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = { BackBar("Новый issue", subtitle = "$owner/$name", onBack = { nav.popBackStack() }) }) { pad ->
        Column(
            Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("Заголовок") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = body, onValueChange = { body = it },
                label = { Text("Описание (Markdown)") }, minLines = 6, modifier = Modifier.fillMaxWidth(),
            )
            if (error != null) Text(error ?: "", color = MaterialTheme.colorScheme.error)
            Button(
                enabled = title.isNotBlank() && !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            val i = Api.createIssue(owner, name, title.trim(), body)
                            Bus.contentChanged()
                            nav.navigate(Routes.issue(owner, name, i.number, false)) {
                                popUpTo(Routes.NEW_ISSUE) { inclusive = true }
                            }
                        } catch (e: Exception) {
                            error = errMsg(e)
                        }
                        busy = false
                    }
                },
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Создать issue")
            }
        }
    }
}
