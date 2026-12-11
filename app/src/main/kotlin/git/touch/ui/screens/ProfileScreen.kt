@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Repo
import git.touch.data.Session
import git.touch.data.User
import git.touch.ui.Routes
import git.touch.ui.common.Avatar
import git.touch.ui.common.BackBar
import git.touch.ui.common.CenterLoading
import git.touch.ui.common.ErrorBox
import git.touch.ui.common.MenuBar
import git.touch.ui.common.PagedList
import git.touch.ui.common.PagedLoader
import git.touch.ui.common.StateHolder
import git.touch.ui.common.ValueLoader
import git.touch.util.fmtCount
import git.touch.util.openUrl
import kotlinx.coroutines.launch

@Composable
fun UserRow(user: User, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(user.avatar_url, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(user.login, style = MaterialTheme.typography.titleMedium)
            if (!user.type.isNullOrBlank()) {
                Text(user.type, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun InfoLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** login == null → свой профиль (с кнопкой меню). */
@Composable
fun ProfileScreen(nav: NavController, login: String?, onMenu: (() -> Unit)?) {
    val holder: StateHolder = viewModel()
    val me = Session.me
    val target = login ?: me?.login
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val isMe = login == null || login == me?.login

    Scaffold(
        topBar = {
            val title = target?.let { "@$it" } ?: "Профиль"
            val actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                if (isMe) {
                    IconButton(onClick = { nav.navigate(Routes.EDIT_PROFILE) }) {
                        Icon(Icons.Default.Edit, "Редактировать профиль")
                    }
                }
                if (target != null) {
                    IconButton(onClick = { ctx.openUrl("https://github.com/$target") }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, "В браузере")
                    }
                }
            }
            if (onMenu != null) MenuBar(title, onMenu, actions) else BackBar(title, { nav.popBackStack() }, actions = actions)
        },
    ) { pad ->
        if (target == null) {
            CenterLoading(Modifier.padding(pad).fillMaxSize())
            return@Scaffold
        }
        val userLoader = holder.remember("user:$target") {
            ValueLoader(holder.scope) { if (isMe) Api.me().also { Session.updateMe(it) } else Api.user(target) }
        }
        val repos = holder.remember("repos:$target") {
            PagedLoader<Repo>(holder.scope) { p -> if (isMe) Api.myRepos(p) else Api.userRepos(target, p) }
        }
        val starred = holder.remember("starred:$target") {
            PagedLoader<Repo>(holder.scope) { p -> if (isMe) Api.myStarred(p) else Api.userStarred(target, p) }
        }
        LaunchedEffect(userLoader) { userLoader.ensureLoaded() }
        val meNow = Session.me
        LaunchedEffect(meNow) {
            if (isMe && meNow != null) userLoader.update(meNow)
        }
        var following by remember { mutableStateOf<Boolean?>(null) }
        LaunchedEffect(target) {
            if (!isMe) {
                try {
                    following = Api.isFollowing(target)
                } catch (e: Exception) {
                    following = null
                }
            }
        }
        val user = userLoader.value
        val pager = rememberPagerState(pageCount = { 2 })

        Column(Modifier.padding(pad).fillMaxSize()) {
            if (user == null) {
                val err = userLoader.error
                if (err != null) ErrorBox(err, Modifier.fillMaxSize()) { userLoader.reload() }
                else CenterLoading(Modifier.fillMaxSize())
            } else {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(user.avatar_url, 72.dp)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(user.name ?: user.login, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("@${user.login}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (!user.bio.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(user.bio, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    if (!user.company.isNullOrBlank()) InfoLine(Icons.Default.Business, user.company)
                    if (!user.location.isNullOrBlank()) InfoLine(Icons.Default.LocationOn, user.location)
                    if (!user.blog.isNullOrBlank()) InfoLine(Icons.Default.Link, user.blog)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${fmtCount(user.followers)} подписчиков", style = MaterialTheme.typography.labelLarge)
                        Text("${fmtCount(user.following)} подписок", style = MaterialTheme.typography.labelLarge)
                        Text("${fmtCount(user.public_repos)} репо", style = MaterialTheme.typography.labelLarge)
                    }
                    val f = following
                    if (!isMe && f != null) {
                        Spacer(Modifier.height(8.dp))
                        val onClick = {
                            val want = !f
                            following = want
                            scope.launch {
                                try {
                                    Api.follow(target, want)
                                } catch (e: Exception) {
                                    following = f
                                }
                            }
                            Unit
                        }
                        if (f) OutlinedButton(onClick = onClick) { Text("Отписаться") }
                        else FilledTonalButton(onClick = onClick) { Text("Подписаться") }
                    }
                }
                TabRow(selectedTabIndex = pager.currentPage, containerColor = MaterialTheme.colorScheme.background) {
                    Tab(selected = pager.currentPage == 0, onClick = { scope.launch { pager.animateScrollToPage(0) } }, text = { Text("Репозитории") })
                    Tab(selected = pager.currentPage == 1, onClick = { scope.launch { pager.animateScrollToPage(1) } }, text = { Text("Избранное") })
                }
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    PagedList(
                        loader = if (page == 0) repos else starred,
                        modifier = Modifier.fillMaxSize(),
                        emptyText = if (page == 0) "Репозиториев нет" else "Нет избранных репозиториев",
                        key = { it.id },
                    ) { r ->
                        RepoCard(r, onClick = { nav.navigate(Routes.repo(r.owner.login, r.name)) }, showOwner = page == 1 || r.owner.login != target)
                    }
                }
            }
        }
    }
}
