@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.CodeHit
import git.touch.data.Repo
import git.touch.data.User
import git.touch.data.errMsg
import git.touch.ui.Routes
import git.touch.ui.common.EmptyBox
import git.touch.ui.common.MenuBar
import git.touch.ui.common.PagedList
import git.touch.ui.common.PagedLoader
import git.touch.ui.common.StateHolder
import git.touch.util.toast
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(nav: NavController, onMenu: () -> Unit) {
    val holder: StateHolder = viewModel()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(0) }

    Scaffold(topBar = { MenuBar("Поиск", onMenu) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Репозитории, пользователи, код…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (input.isNotEmpty()) {
                        IconButton(onClick = { input = ""; submitted = "" }) { Icon(Icons.Default.Close, "Очистить") }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submitted = input.trim() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                shape = MaterialTheme.shapes.extraLarge,
            )
            TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                listOf("Репозитории", "Люди", "Код").forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                }
            }
            if (submitted.isEmpty()) {
                EmptyBox("Введите запрос и нажмите «Поиск»", Icons.Default.Search)
            } else {
                val q = submitted
                when (tab) {
                    0 -> {
                        val l = holder.remember("sr:$q") { PagedLoader<Repo>(holder.scope) { p -> Api.searchRepos(q, p) } }
                        PagedList(l, Modifier.fillMaxSize(), emptyText = "Ничего не найдено", key = { it.id }) { r ->
                            RepoCard(r, onClick = { nav.navigate(Routes.repo(r.owner.login, r.name)) })
                        }
                    }
                    1 -> {
                        val l = holder.remember("su:$q") { PagedLoader<User>(holder.scope) { p -> Api.searchUsers(q, p) } }
                        PagedList(l, Modifier.fillMaxSize(), emptyText = "Никого не найдено", key = { it.id }) { u ->
                            UserRow(u) { nav.navigate(Routes.user(u.login)) }
                        }
                    }
                    else -> {
                        val l = holder.remember("sc:$q") { PagedLoader<CodeHit>(holder.scope) { p -> Api.searchCode(q, p) } }
                        PagedList(l, Modifier.fillMaxSize(), emptyText = "Код не найден", key = { it.sha + it.path + it.repository.full_name }) { h ->
                            ListItem(
                                headlineContent = { Text(h.path, fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(h.repository.full_name) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable {
                                    val o = h.repository.owner.login
                                    val n = h.repository.name
                                    scope.launch {
                                        try {
                                            val branch = Api.repo(o, n).default_branch
                                            nav.navigate(Routes.file(o, n, branch, h.path))
                                        } catch (e: Exception) {
                                            ctx.toast(errMsg(e))
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
