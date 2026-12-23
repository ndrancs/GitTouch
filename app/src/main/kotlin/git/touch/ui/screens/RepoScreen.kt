@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package git.touch.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Downloader
import git.touch.data.Issue
import git.touch.data.PullRequest
import git.touch.data.Release
import git.touch.data.Run
import git.touch.data.GitCommit
import git.touch.data.errMsg
import git.touch.ui.Routes
import git.touch.ui.common.Avatar
import git.touch.ui.common.BackBar
import git.touch.ui.common.CenterLoading
import git.touch.ui.common.CommitDialog
import git.touch.ui.common.ConfirmDialog
import git.touch.ui.common.ErrorBox
import git.touch.ui.common.Markdown
import git.touch.ui.common.PagedList
import git.touch.ui.common.StateHolder
import git.touch.ui.theme.Gh
import git.touch.util.Bus
import git.touch.util.copyText
import git.touch.util.fmtCount
import git.touch.util.fmtDate
import git.touch.util.fmtDateEnglish
import git.touch.util.fmtSize
import git.touch.util.labelColor
import git.touch.util.onColor
import git.touch.util.openUrl
import git.touch.util.shareText
import git.touch.util.timeAgo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TAB_TITLES = listOf("Code", "Issues", "Pull requests", "Commits", "Actions", "Releases")

private class PendingUpload(val name: String, val bytes: ByteArray)

@Composable
fun RepoScreen(nav: NavController, owner: String, name: String) {
    val holder: StateHolder = viewModel()
    val vm = holder.remember("repo") { RepoVM(owner, name, holder.scope) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    val pager = rememberPagerState(pageCount = { TAB_TITLES.size })

    val repo = vm.repo.value
    val canPush = repo?.permissions?.push == true
    val isAdmin = repo?.permissions?.admin == true

    var menu by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var newBranchDialog by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<PendingUpload?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun msg(s: String) {
        scope.launch { snack.showSnackbar(s) }
    }

    // Загрузка содержимого папки при смене ветки / пути / готовности репозитория.
    val ref = vm.effectiveRef
    LaunchedEffect(ref, vm.path) {
        if (ref.isNotEmpty()) vm.loadDir()
    }
    // Перезагрузка после коммитов с других экранов.
    val busVersion = Bus.contentVersion
    LaunchedEffect(busVersion) {
        if (vm.seenVersion != busVersion) {
            vm.seenVersion = busVersion
            vm.refreshAll()
        }
    }

    BackHandler(enabled = pager.currentPage == 0 && vm.path.isNotEmpty()) {
        vm.path = vm.path.substringBeforeLast('/', "")
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val pu = withContext(Dispatchers.IO) {
                        var display = "file"
                        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (i >= 0 && c.moveToFirst()) display = c.getString(i) ?: "file"
                        }
                        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IllegalStateException("Failed to read file")
                        PendingUpload(display, bytes)
                    }
                    if (pu.bytes.size > 25 * 1024 * 1024) {
                        msg("Files larger than 25 MB cannot be uploaded through the GitHub contents API")
                    } else {
                        pending = pu
                    }
                } catch (e: Exception) {
                    msg(errMsg(e))
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            Column {
                BackBar(
                    title = name,
                    subtitle = owner,
                    onBack = { nav.popBackStack() },
                    actions = {
                        IconButton(onClick = { ctx.shareText("https://github.com/$owner/$name") }) {
                            Icon(Icons.Default.Share, "Share")
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Open in browser") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) },
                                    onClick = { menu = false; ctx.openUrl("https://github.com/$owner/$name") },
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy clone URL") },
                                    onClick = { menu = false; ctx.copyText("clone", "https://github.com/$owner/$name.git") },
                                )
                                DropdownMenuItem(
                                    text = { Text("Download .tar.gz") },
                                    onClick = {
                                        menu = false
                                        Downloader.download(Api.tarballUrl(owner, name, vm.effectiveRef), "$name-${vm.effectiveRef}.tar.gz")
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Refresh") },
                                    onClick = { menu = false; vm.refreshAll() },
                                )
                                if (isAdmin) {
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Delete repository", color = MaterialTheme.colorScheme.error) },
                                        onClick = { menu = false; confirmDelete = true },
                                    )
                                }
                            }
                        }
                    },
                )
                ScrollableTabRow(
                    selectedTabIndex = pager.currentPage,
                    edgePadding = 8.dp,
                    containerColor = MaterialTheme.colorScheme.background,
                ) {
                    TAB_TITLES.forEachIndexed { i, t ->
                        Tab(
                            selected = pager.currentPage == i,
                            onClick = { scope.launch { pager.animateScrollToPage(i) } },
                            text = { Text(t) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            val kind: Int? = when (pager.currentPage) {
                0 -> if (canPush) 1 else null
                1 -> 2
                else -> null
            }
            AnimatedContent(
                targetState = kind,
                transitionSpec = { scaleIn() togetherWith scaleOut() },
                label = "fab",
            ) { k ->
                when (k) {
                    1 -> Box {
                        FloatingActionButton(onClick = { addMenu = true }) { Icon(Icons.Default.Add, "Add") }
                        DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("New file") },
                                leadingIcon = { Icon(Icons.Default.Add, null) },
                                onClick = {
                                    addMenu = false
                                    nav.navigate(Routes.file(owner, name, vm.effectiveRef, vm.path, isNew = true))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Upload file…") },
                                leadingIcon = { Icon(Icons.Default.Upload, null) },
                                onClick = { addMenu = false; picker.launch(arrayOf("*/*")) },
                            )
                        }
                    }
                    2 -> ExtendedFloatingActionButton(
                        onClick = { nav.navigate(Routes.newIssue(owner, name)) },
                        icon = { Icon(Icons.Default.Add, null) },
                        text = { Text("Issue") },
                    )
                    else -> Spacer(Modifier.size(0.dp))
                }
            }
        },
    ) { pad ->
        val loadErr = vm.repo.error
        if (repo == null && loadErr != null) {
            ErrorBox(loadErr, Modifier.padding(pad).fillMaxSize()) { vm.repo.reload() }
        } else {
            HorizontalPager(state = pager, modifier = Modifier.padding(pad).fillMaxSize()) { page ->
                when (page) {
                    0 -> CodeTab(nav, vm, ::msg)
                    1 -> IssuesTab(nav, vm)
                    2 -> PullsTab(nav, vm)
                    3 -> CommitsTab(nav, vm)
                    4 -> ActionsTab(vm)
                    else -> ReleasesTab(vm)
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete $owner/$name?",
            text = "This action cannot be undone. The repository, issues, and pull requests will be deleted.",
            confirmLabel = "Delete",
            destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    try {
                        Api.deleteRepo(owner, name)
                        Bus.contentChanged()
                        nav.popBackStack()
                    } catch (e: Exception) {
                        msg(errMsg(e))
                    }
                }
            },
        )
    }

    if (newBranchDialog) {
        AlertDialog(
            onDismissRequest = { if (!busy) newBranchDialog = false },
            title = { Text("New branch") },
            text = {
                Column {
                    Text("Will be created from \"${vm.effectiveRef}\"", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newBranchName,
                        onValueChange = { newBranchName = it.replace(" ", "-") },
                        label = { Text("Branch name") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newBranchName.isNotBlank() && !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                val n = newBranchName.trim()
                                Api.createBranch(owner, name, n, vm.effectiveRef)
                                vm.branches.reload()
                                vm.selectRef(n)
                                newBranchDialog = false
                                newBranchName = ""
                                msg("Branch \"$n\" created")
                            } catch (e: Exception) {
                                msg(errMsg(e))
                            }
                            busy = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { newBranchDialog = false }) { Text("Cancel") } },
        )
    }

    val pu = pending
    if (pu != null) {
        val target = (vm.path + "/" + pu.name).trim('/')
        CommitDialog(
            title = "Upload \"${pu.name}\"",
            defaultMessage = "Add ${pu.name}",
            branch = vm.effectiveRef,
            busy = busy,
            onDismiss = { pending = null },
            onConfirm = { message, newBranch ->
                busy = true
                scope.launch {
                    try {
                        var branch = vm.effectiveRef
                        if (newBranch != null) {
                            Api.createBranch(owner, name, newBranch, branch)
                            branch = newBranch
                        }
                        val existing = vm.dirItems?.firstOrNull { it.path == target }?.sha
                        Api.putFile(owner, name, target, message, pu.bytes, existing, branch)
                        pending = null
                        if (newBranch != null) {
                            vm.branches.reload()
                            vm.selectRef(newBranch)
                        }
                        Bus.contentChanged()
                        msg("File uploaded")
                    } catch (e: Exception) {
                        msg(errMsg(e))
                    }
                    busy = false
                }
            },
        )
    }

    // Передаём наверх запрос на создание ветки из выпадающего списка (через общий state).
    LaunchedEffect(vm.branchRequest) {
        if (vm.branchRequest) {
            vm.branchRequest = false
            newBranchDialog = true
        }
    }
}

// ---------------------------------------------------------------- Code

@Composable
private fun CodeTab(nav: NavController, vm: RepoVM, msg: (String) -> Unit) {
    val ctx = LocalContext.current
    val items = vm.dirItems
    val sorted = remember(items) {
        items?.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
    }
    val dirError = vm.dirError
    PullToRefreshBox(
        isRefreshing = vm.dirLoading && items != null,
        onRefresh = { vm.refreshAll() },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item("header") { RepoHeader(vm, msg) }
            item("bar") { PathBar(vm) }
            if (vm.path.isNotEmpty()) {
                item("up") {
                    ListItem(
                        headlineContent = { Text("..") },
                        leadingContent = { Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { vm.path = vm.path.substringBeforeLast('/', "") },
                    )
                }
            }
            if (sorted == null && dirError == null) {
                item("loading") { CenterLoading(Modifier.fillMaxWidth().height(160.dp)) }
            } else if (sorted == null && dirError != null) {
                item("error") { ErrorBox(dirError, Modifier.fillMaxWidth().padding(24.dp)) { vm.loadDir(true) } }
            } else if (sorted != null) {
                items(sorted, key = { it.path }) { f ->
                    val isDir = f.type == "dir"
                    ListItem(
                        headlineContent = { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = {
                            Icon(
                                if (isDir) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                null,
                                tint = if (isDir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        supportingContent = if (isDir || f.size == 0L) null else {
                            { Text(fmtSize(f.size), style = MaterialTheme.typography.bodySmall) }
                        },
                        trailingContent = if (isDir) {
                            { Icon(Icons.Default.ChevronRight, null) }
                        } else null,
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable {
                            when (f.type) {
                                "dir" -> vm.path = f.path
                                "file" -> nav.navigate(Routes.file(vm.owner, vm.name, vm.effectiveRef, f.path))
                                else -> f.html_url?.let { ctx.openUrl(it) }
                            }
                        },
                    )
                }
            }
            val md = vm.readme
            if (md != null && sorted != null) {
                item("readme") {
                    val base = "https://raw.githubusercontent.com/${vm.owner}/${vm.name}/${vm.effectiveRef}" +
                        if (vm.readmeDir.isEmpty()) "" else "/${vm.readmeDir}"
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("README", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Markdown(md, Modifier.fillMaxWidth(), rawBase = base)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PathBar(vm: RepoVM) {
    var branchMenu by remember { mutableStateOf(false) }
    val canPush = vm.repo.value?.permissions?.push == true
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            AssistChip(
                onClick = { branchMenu = true },
                label = { Text(vm.effectiveRef.ifEmpty { "…" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Default.CallSplit, null, Modifier.size(18.dp)) },
            )
            DropdownMenu(expanded = branchMenu, onDismissRequest = { branchMenu = false }) {
                val list = vm.branches.value
                if (list == null) {
                    DropdownMenuItem(text = { Text("Loading…") }, onClick = { }, enabled = false)
                } else {
                    list.forEach { b ->
                        DropdownMenuItem(
                            text = { Text(b.name) },
                            trailingIcon = {
                                if (b.name == vm.effectiveRef) Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                                else if (b.isProtected) Icon(Icons.Default.Lock, null, Modifier.size(16.dp))
                            },
                            onClick = { branchMenu = false; vm.selectRef(b.name) },
                        )
                    }
                }
                if (canPush) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("New branch…") },
                        leadingIcon = { Icon(Icons.Default.Add, null) },
                        onClick = { branchMenu = false; vm.branchRequest = true },
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            val parts = vm.path.split('/').filter { it.isNotEmpty() }
            Text(
                vm.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { vm.path = "" }.padding(4.dp),
            )
            parts.forEachIndexed { i, p ->
                Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    p,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (i == parts.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { vm.path = parts.take(i + 1).joinToString("/") }.padding(4.dp),
                )
            }
        }
    }
}

@Composable
private fun RepoHeader(vm: RepoVM, msg: (String) -> Unit) {
    val repo = vm.repo.value
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var forking by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf(false) }

    if (repo == null) {
        CenterLoading(Modifier.fillMaxWidth().height(120.dp))
        return
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(repo.owner.avatar_url, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(repo.full_name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    buildString {
                        append(if (repo.isPrivate) "Private" else "Public")
                        if (repo.fork) append(" · fork")
                        if (repo.archived) append(" · archived")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                repo.parent?.let { parent ->
                    val parentName = parent.full_name.ifBlank { "${parent.owner.login}/${parent.name}" }
                    Text(
                        "Forked from $parentName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            ctx.openUrl(parent.html_url.ifBlank { "https://github.com/$parentName" })
                        },
                    )
                }
            }
        }
        if (!repo.description.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(repo.description, style = MaterialTheme.typography.bodyMedium)
        }
        if (repo.topics.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                repo.topics.forEach { t ->
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                        Text(t, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Stat(Icons.Default.Star, fmtCount(repo.stargazers_count))
            Stat(Icons.Default.CallSplit, fmtCount(repo.forks_count))
            Stat(Icons.Default.ErrorOutline, fmtCount(repo.open_issues_count))
            if (repo.language != null) Text(repo.language, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (repo.size > 0) Text(fmtSize(repo.size * 1024), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val st = vm.starred
            FilledTonalButton(onClick = { vm.toggleStar(msg) }, enabled = st != null) {
                Icon(if (st == true) Icons.Default.Star else Icons.Default.StarBorder, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (st == true) "Starred" else "Star")
            }
            FilledTonalButton(
                enabled = !forking,
                onClick = {
                    forking = true
                    scope.launch {
                        try {
                            val f = Api.fork(vm.owner, vm.name)
                            msg("Fork created: ${f.full_name}")
                        } catch (e: Exception) {
                            msg(errMsg(e))
                        }
                        forking = false
                    }
                },
            ) {
                Icon(Icons.Default.CallSplit, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Fork")
            }
            if (repo.fork && repo.parent != null) {
                FilledTonalButton(
                    enabled = !syncing,
                    onClick = {
                        syncing = true
                        scope.launch {
                            try {
                                Api.syncFork(vm.owner, vm.name, repo.parent.default_branch)
                                vm.refreshAll()
                                msg("Fork sync completed")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                msg(errMsg(e))
                            } finally {
                                syncing = false
                            }
                        }
                    },
                ) {
                    Icon(Icons.Default.Sync, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (syncing) "Syncing…" else "Sync fork")
                }
            }
            Button(
                onClick = {
                    Downloader.download(
                        Api.zipballUrl(vm.owner, vm.name, vm.effectiveRef),
                        "${vm.name}-${vm.effectiveRef}.zip",
                    )
                },
            ) {
                Icon(Icons.Default.Download, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Download ZIP")
            }
        }
    }
    HorizontalDivider(Modifier.padding(top = 8.dp))
}

// ---------------------------------------------------------------- Issues / PR

@Composable
private fun IssueLikeRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    meta: String,
    comments: Int,
    onClick: () -> Unit,
    labels: List<git.touch.data.Label> = emptyList(),
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, null, Modifier.padding(top = 2.dp).size(20.dp), tint = tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (labels.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    labels.forEach { l ->
                        val c = labelColor(l.color)
                        Surface(shape = RoundedCornerShape(50), color = c) {
                            Text(l.name, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = onColor(c))
                        }
                    }
                }
            }
        }
        if (comments > 0) {
            Spacer(Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.Comment, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(3.dp))
                Text("$comments", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StateFilter(current: String, onSelect: (String) -> Unit) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("open" to "Open", "closed" to "Closed", "all" to "All").forEach { (k, label) ->
            FilterChip(selected = current == k, onClick = { onSelect(k) }, label = { Text(label) })
        }
    }
}

@Composable
private fun IssuesTab(nav: NavController, vm: RepoVM) {
    val loader = vm.issueLoader()
    PagedList(
        loader = loader,
        modifier = Modifier.fillMaxSize(),
        emptyText = "No issues found",
        key = { it.number },
        header = { item("filter") { StateFilter(vm.issueFilter) { vm.issueFilter = it } } },
    ) { i: Issue ->
        val open = i.state == "open"
        IssueLikeRow(
            icon = if (open) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
            tint = if (open) Gh.green else Gh.purple,
            title = i.title,
            meta = "#${i.number} · ${i.user.login} · ${timeAgo(i.created_at)}",
            comments = i.comments,
            labels = i.labels,
            onClick = { nav.navigate(Routes.issue(vm.owner, vm.name, i.number, false)) },
        )
    }
}

@Composable
private fun PullsTab(nav: NavController, vm: RepoVM) {
    val loader = vm.pullLoader()
    PagedList(
        loader = loader,
        modifier = Modifier.fillMaxSize(),
        emptyText = "No pull requests found",
        key = { it.number },
        header = { item("filter") { StateFilter(vm.pullFilter) { vm.pullFilter = it } } },
    ) { p: PullRequest ->
        val merged = p.merged_at != null
        val open = p.state == "open"
        IssueLikeRow(
            icon = when {
                merged -> Icons.Default.CallMerge
                open -> Icons.Default.CallSplit
                else -> Icons.Default.Cancel
            },
            tint = when {
                merged -> Gh.purple
                open -> if (p.draft) MaterialTheme.colorScheme.outline else Gh.green
                else -> Gh.red
            },
            title = p.title,
            meta = "#${p.number} · ${p.user.login} · ${timeAgo(p.created_at)}" + if (p.draft) " · draft" else "",
            comments = 0,
            onClick = { nav.navigate(Routes.issue(vm.owner, vm.name, p.number, true)) },
        )
    }
}

// ---------------------------------------------------------------- Commits / Actions / Releases

@Composable
private fun CommitsTab(nav: NavController, vm: RepoVM) {
    PagedList(
        loader = vm.commits,
        modifier = Modifier.fillMaxSize(),
        emptyText = "No commits",
        key = { it.sha },
    ) { c: GitCommit ->
        Row(
            Modifier.fillMaxWidth()
                .clickable { nav.navigate(Routes.commit(vm.owner, vm.name, c.sha)) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(c.author?.avatar_url, 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.commit.message.lineSequence().firstOrNull() ?: "", maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "${c.author?.login ?: c.commit.author.name} · ${timeAgo(c.commit.author.date)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    c.sha.take(7),
                    Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun ActionsTab(vm: RepoVM) {
    val ctx = LocalContext.current
    PagedList(
        loader = vm.runs,
        modifier = Modifier.fillMaxSize(),
        emptyText = "No workflow runs yet",
        key = { it.id },
    ) { r: Run ->
        val (icon, tint) = when {
            r.status != "completed" -> Icons.Default.Sync to Gh.yellow
            r.conclusion == "success" -> Icons.Default.CheckCircle to Gh.green
            r.conclusion == "failure" || r.conclusion == "timed_out" -> Icons.Default.Cancel to Gh.red
            r.conclusion == "cancelled" || r.conclusion == "skipped" -> Icons.Default.PlayArrow to MaterialTheme.colorScheme.outline
            else -> Icons.Default.ErrorOutline to Gh.yellow
        }
        IssueLikeRow(
            icon = icon,
            tint = tint,
            title = r.display_title ?: r.name ?: "Workflow",
            meta = "${r.name ?: ""} #${r.run_number} · ${r.head_branch ?: ""} · ${r.event ?: ""} · ${timeAgo(r.created_at)}",
            comments = 0,
            onClick = { ctx.openUrl(r.html_url) },
        )
    }
}

@Composable
private fun ReleasesTab(vm: RepoVM) {
    PagedList(
        loader = vm.releases,
        modifier = Modifier.fillMaxSize(),
        emptyText = "No releases yet",
        key = { it.id },
    ) { rel: Release ->
        var showBody by remember { mutableStateOf(false) }
        val releaseDate = rel.published_at ?: rel.created_at
        val dateAndTime = fmtDate(releaseDate)
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NewReleases, null, tint = Gh.green)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(rel.name?.ifBlank { null } ?: rel.tag_name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            rel.tag_name + " · " + timeAgo(releaseDate) +
                                (dateAndTime.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "") +
                                (if (rel.prerelease) " · pre-release" else "") + (if (rel.draft) " · draft" else ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!rel.body.isNullOrBlank()) {
                        IconButton(onClick = { showBody = !showBody }) {
                            Icon(if (showBody) Icons.Default.ExpandLess else Icons.Default.ExpandMore, "Description")
                        }
                    }
                }
                AnimatedVisibility(showBody && !rel.body.isNullOrBlank()) {
                    Column {
                        Spacer(Modifier.height(8.dp))
                        Markdown(rel.body ?: "", Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(8.dp))
                rel.assets.forEach { a ->
                    val assetDate = fmtDateEnglish(a.created_at)
                    ReleaseFileItem(
                        title = a.name,
                        subtitle = "${fmtSize(a.size)} · ${a.download_count} downloads" +
                            (assetDate.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                        url = Api.assetUrl(vm.owner, vm.name, a.id),
                        fileName = a.name,
                        accept = "application/octet-stream",
                    )
                }
                ReleaseFileItem(
                    title = "Source code (zip)",
                    url = Api.zipballUrl(vm.owner, vm.name, rel.tag_name),
                    fileName = "${vm.name}-${rel.tag_name}.zip",
                    accept = "application/zip",
                )
                ReleaseFileItem(
                    title = "Source code (tar.gz)",
                    url = Api.tarballUrl(vm.owner, vm.name, rel.tag_name),
                    fileName = "${vm.name}-${rel.tag_name}.tar.gz",
                    accept = "application/gzip",
                )
            }
        }
    }
}

@Composable
private fun ReleaseFileItem(
    title: String,
    url: String,
    fileName: String,
    subtitle: String? = null,
    accept: String? = null,
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = {
            Text(
                title,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                maxLines = 1,
                softWrap = false,
            )
        },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, "File options")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Download") },
                        onClick = {
                            menu = false
                            Downloader.download(url, fileName, accept)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Copy link") },
                        onClick = {
                            menu = false
                            ctx.copyText(title, url)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Share link") },
                        onClick = {
                            menu = false
                            ctx.shareText(url)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Open link") },
                        onClick = {
                            menu = false
                            ctx.openUrl(url)
                        },
                    )
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { menu = true },
    )
}
