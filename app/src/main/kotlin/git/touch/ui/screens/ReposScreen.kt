@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Repo
import git.touch.data.errMsg
import git.touch.ui.Routes
import git.touch.ui.common.Avatar
import git.touch.ui.common.BackBar
import git.touch.ui.common.MenuBar
import git.touch.ui.common.PagedList
import git.touch.ui.common.PagedLoader
import git.touch.ui.common.StateHolder
import git.touch.util.fmtCount
import git.touch.util.langColor
import git.touch.util.timeAgo
import kotlinx.coroutines.launch

@Composable
fun Stat(icon: ImageVector, text: String, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), tint = tint)
        Spacer(Modifier.width(3.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun RepoCard(repo: Repo, onClick: () -> Unit, showOwner: Boolean = true) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(repo.owner.avatar_url, 22.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (showOwner) repo.full_name else repo.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (repo.fork) {
                    Icon(Icons.Default.CallSplit, "fork", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (repo.isPrivate) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Default.Lock, "private", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!repo.description.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    repo.description,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (repo.language != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(langColor(repo.language), CircleShape))
                        Spacer(Modifier.width(4.dp))
                        Text(repo.language, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Stat(Icons.Default.Star, fmtCount(repo.stargazers_count))
                Stat(Icons.Default.CallSplit, fmtCount(repo.forks_count))
                Text(
                    timeAgo(repo.pushed_at ?: repo.updated_at),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val SORTS = listOf(
    "updated" to "По обновлению",
    "created" to "По созданию",
    "pushed" to "По последнему push",
    "full_name" to "По имени",
)

@Composable
fun ReposScreen(nav: NavController, onMenu: () -> Unit, starred: Boolean) {
    val holder: StateHolder = viewModel()
    var sort by rememberSaveable { mutableStateOf("updated") }
    val loader = holder.remember("repos-$starred-$sort") {
        PagedLoader(holder.scope) { p -> if (starred) Api.myStarred(p) else Api.myRepos(p, sort) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val repoFilter: (Repo) -> Boolean = { r ->
        r.full_name.contains(query, true) || (r.description ?: "").contains(query, true)
    }

    LaunchedEffect(searching) {
        if (searching) focus.requestFocus()
    }

    Scaffold(
        topBar = {
            if (searching) {
                TopAppBar(
                    title = {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Фильтр по названию") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { searching = false; query = "" }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Закрыть поиск")
                        }
                    },
                    actions = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Очистить") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            } else {
                MenuBar(if (starred) "Избранное" else "Репозитории", onMenu) {
                    IconButton(onClick = { searching = true }) { Icon(Icons.Default.Search, "Фильтр") }
                    if (!starred) {
                        Box {
                            IconButton(onClick = { sortMenu = true }) { Icon(Icons.Default.Sort, "Сортировка") }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                SORTS.forEach { (k, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = { sort = k; sortMenu = false },
                                        trailingIcon = { if (sort == k) Text("✓") },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (!starred) {
                FloatingActionButton(onClick = { nav.navigate(Routes.NEW_REPO) }) {
                    Icon(Icons.Default.Add, "Новый репозиторий")
                }
            }
        },
    ) { pad ->
        PagedList(
            loader = loader,
            modifier = Modifier.padding(pad).fillMaxSize(),
            emptyText = if (starred) "Вы пока ничего не отметили звёздочкой" else "Репозиториев нет",
            key = { it.id },
            filter = if (query.isBlank()) null else repoFilter,
        ) { repo ->
            RepoCard(repo, onClick = { nav.navigate(Routes.repo(repo.owner.login, repo.name)) })
        }
    }
}

@Composable
fun NewRepoScreen(nav: NavController) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(false) }
    var readme by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = { BackBar("Новый репозиторий", onBack = { nav.popBackStack() }) }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.replace(" ", "-") },
                label = { Text("Название") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it },
                label = { Text("Описание (необязательно)") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Приватный", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (isPrivate) "Видите и вносите изменения только вы и приглашённые" else "Виден всем",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Добавить README", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Сразу создаст первый коммит",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = readme, onCheckedChange = { readme = it })
            }
            AnimatedVisibility(error != null) {
                Text(error ?: "", color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            val r = Api.createRepo(name.trim(), desc.trim(), isPrivate, readme)
                            nav.navigate(Routes.repo(r.owner.login, r.name)) {
                                popUpTo(Routes.NEW_REPO) { inclusive = true }
                            }
                        } catch (e: Exception) {
                            error = errMsg(e)
                        }
                        busy = false
                    }
                },
                enabled = name.isNotBlank() && !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Создать репозиторий")
            }
        }
    }
}
