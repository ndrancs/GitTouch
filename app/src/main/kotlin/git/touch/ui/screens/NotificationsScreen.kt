@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Notification
import git.touch.data.errMsg
import git.touch.ui.Routes
import git.touch.ui.common.MenuBar
import git.touch.ui.common.PagedList
import git.touch.ui.common.PagedLoader
import git.touch.ui.common.StateHolder
import git.touch.util.timeAgo
import git.touch.util.toast
import kotlinx.coroutines.launch

private val SUBJECT_RE = Regex("repos/([^/]+)/([^/]+)/(issues|pulls|commits)/([^/]+)")

@Composable
fun NotificationsScreen(nav: NavController, onMenu: () -> Unit) {
    val holder: StateHolder = viewModel()
    val loader = holder.remember("notifs") { PagedLoader<Notification>(holder.scope) { p -> Api.notifications(p) } }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            MenuBar("Notifications", onMenu) {
                IconButton(onClick = {
                    scope.launch {
                        try {
                            Api.markAllRead()
                            loader.refresh(false)
                        } catch (e: Exception) {
                            ctx.toast(errMsg(e))
                        }
                    }
                }) { Icon(Icons.Default.DoneAll, "Mark all as read") }
            }
        },
    ) { pad ->
        PagedList(
            loader = loader,
            modifier = Modifier.padding(pad).fillMaxSize(),
            emptyText = "No notifications",
            emptyIcon = Icons.Default.Notifications,
            key = { it.id },
        ) { n ->
            ListItem(
                headlineContent = { Text(n.subject.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                supportingContent = { Text("${n.repository.full_name} · ${timeAgo(n.updated_at)}") },
                leadingContent = {
                    Icon(
                        when (n.subject.type) {
                            "PullRequest" -> Icons.Default.CallSplit
                            "Issue" -> Icons.Default.ErrorOutline
                            "Release" -> Icons.Default.NewReleases
                            "Commit" -> Icons.Default.History
                            else -> Icons.Default.Notifications
                        },
                        null,
                    )
                },
                trailingContent = {
                    if (n.unread) Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable {
                    scope.launch { try { Api.markRead(n.id) } catch (e: Exception) { /* не критично */ } }
                    val m = n.subject.url?.let { SUBJECT_RE.find(it) }
                    if (m != null) {
                        val (o, r, kind, id) = m.destructured
                        when (kind) {
                            "issues" -> nav.navigate(Routes.issue(o, r, id.toIntOrNull() ?: 0, false))
                            "pulls" -> nav.navigate(Routes.issue(o, r, id.toIntOrNull() ?: 0, true))
                            else -> nav.navigate(Routes.commit(o, r, id))
                        }
                    } else {
                        val full = n.repository.full_name.split("/")
                        if (full.size == 2) nav.navigate(Routes.repo(full[0], full[1]))
                    }
                },
            )
        }
    }
}
