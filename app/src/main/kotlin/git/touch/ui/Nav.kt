@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import git.touch.data.Session
import git.touch.ui.common.Avatar
import git.touch.ui.screens.CommitScreen
import git.touch.ui.screens.EditProfileScreen
import git.touch.ui.screens.ExploreScreen
import git.touch.ui.screens.FileScreen
import git.touch.ui.screens.GistScreen
import git.touch.ui.screens.GistsScreen
import git.touch.ui.screens.IssueScreen
import git.touch.ui.screens.LoginScreen
import git.touch.ui.screens.NewGistScreen
import git.touch.ui.screens.NewIssueScreen
import git.touch.ui.screens.NewRepoScreen
import git.touch.ui.screens.NotificationsScreen
import git.touch.ui.screens.ProfileScreen
import git.touch.ui.screens.ReposScreen
import git.touch.ui.screens.RepoScreen
import git.touch.ui.screens.SearchScreen
import git.touch.ui.screens.SettingsScreen
import git.touch.util.b64
import git.touch.util.unb64
import kotlinx.coroutines.launch

object Routes {
    const val LOGIN = "login"
    const val HOME = "home"
    const val STARRED = "starred"
    const val SEARCH = "search"
    const val NOTIFS = "notifications"
    const val GISTS = "gists"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val NEW_REPO = "newrepo"
    const val NEW_GIST = "newgist"
    const val EXPLORE = "explore"
    const val EDIT_PROFILE = "editprofile"

    const val USER = "user/{login}"
    const val REPO = "repo/{owner}/{name}"
    const val FILE = "file/{owner}/{name}?ref={ref}&path={path}&new={new}"
    const val ISSUE = "issue/{owner}/{name}/{number}?pr={pr}"
    const val NEW_ISSUE = "newissue/{owner}/{name}"
    const val COMMIT = "commit/{owner}/{name}/{sha}"
    const val GIST = "gist/{id}"

    fun user(login: String) = "user/$login"
    fun repo(owner: String, name: String) = "repo/$owner/$name"
    fun file(owner: String, name: String, ref: String, path: String, isNew: Boolean = false) =
        "file/$owner/$name?ref=${ref.b64()}&path=${path.b64()}&new=${if (isNew) 1 else 0}"

    fun issue(owner: String, name: String, number: Int, isPr: Boolean) =
        "issue/$owner/$name/$number?pr=${if (isPr) 1 else 0}"

    fun newIssue(owner: String, name: String) = "newissue/$owner/$name"
    fun commit(owner: String, name: String, sha: String) = "commit/$owner/$name/$sha"
    fun gist(id: String) = "gist/$id"
}

private val TOP_LEVEL = setOf(
    Routes.HOME, Routes.STARRED, Routes.EXPLORE, Routes.SEARCH, Routes.NOTIFS,
    Routes.GISTS, Routes.PROFILE, Routes.SETTINGS,
)

private class DrawerEntry(val route: String, val label: String, val icon: ImageVector)

private val DRAWER_ITEMS = listOf(
    DrawerEntry(Routes.HOME, "Repositories", Icons.Default.Book),
    DrawerEntry(Routes.STARRED, "Starred", Icons.Default.Star),
    DrawerEntry(Routes.EXPLORE, "Explore", Icons.Default.Explore),
    DrawerEntry(Routes.SEARCH, "Search", Icons.Default.Search),
    DrawerEntry(Routes.NOTIFS, "Notifications", Icons.Default.Notifications),
    DrawerEntry(Routes.GISTS, "Gists", Icons.Default.Code),
    DrawerEntry(Routes.PROFILE, "Profile", Icons.Default.Person),
)

private fun NavController.goTop(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun GitTouchRoot() {
    val nav = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backEntry by nav.currentBackStackEntryAsState()
    val route = backEntry?.destination?.route
    val topLevel = route != null && route in TOP_LEVEL
    val token = Session.token
    val start = remember { if (Session.token != null) Routes.HOME else Routes.LOGIN }

    LaunchedEffect(token) {
        if (token == null) {
            nav.navigate(Routes.LOGIN) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        } else if (Session.me == null) {
            try {
                Session.refreshMe()
            } catch (e: Exception) {
                // без сети профиль подтянется позже
            }
        }
    }

    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = topLevel,
        drawerContent = {
            AppDrawer(
                current = route,
                onSelect = { r ->
                    scope.launch { drawerState.close() }
                    if (r == Routes.SETTINGS) nav.goTop(Routes.SETTINGS)
                    else if (r != route) nav.goTop(r)
                },
                onLogout = {
                    scope.launch { drawerState.close() }
                    Session.logout()
                },
            )
        },
    ) {
        AppNavHost(nav, start, openDrawer)
    }
}

@Composable
private fun AppNavHost(nav: NavHostController, start: String, openDrawer: () -> Unit) {
    NavHost(
        navController = nav,
        startDestination = start,
        enterTransition = { slideInHorizontally(tween(300)) { it / 8 } + fadeIn(tween(300)) },
        exitTransition = { slideOutHorizontally(tween(300)) { -it / 8 } + fadeOut(tween(150)) },
        popEnterTransition = { slideInHorizontally(tween(300)) { -it / 8 } + fadeIn(tween(300)) },
        popExitTransition = { slideOutHorizontally(tween(300)) { it / 8 } + fadeOut(tween(200)) },
    ) {
        composable(Routes.LOGIN) { LoginScreen(nav) }
        composable(Routes.HOME) { ReposScreen(nav, openDrawer, starred = false) }
        composable(Routes.STARRED) { ReposScreen(nav, openDrawer, starred = true) }
        composable(Routes.EXPLORE) { ExploreScreen(nav, openDrawer) }
        composable(Routes.SEARCH) { SearchScreen(nav, openDrawer) }
        composable(Routes.EDIT_PROFILE) { EditProfileScreen(nav) }
        composable(Routes.NOTIFS) { NotificationsScreen(nav, openDrawer) }
        composable(Routes.GISTS) { GistsScreen(nav, openDrawer) }
        composable(Routes.PROFILE) { ProfileScreen(nav, null, openDrawer) }
        composable(Routes.SETTINGS) { SettingsScreen(nav, openDrawer) }
        composable(Routes.NEW_REPO) { NewRepoScreen(nav) }
        composable(Routes.NEW_GIST) { NewGistScreen(nav) }

        composable(Routes.USER) { e ->
            ProfileScreen(nav, e.arguments?.getString("login") ?: "", null)
        }
        composable(Routes.REPO) { e ->
            RepoScreen(
                nav,
                e.arguments?.getString("owner") ?: "",
                e.arguments?.getString("name") ?: "",
            )
        }
        composable(
            Routes.FILE,
            arguments = listOf(
                navArgument("ref") { defaultValue = "" },
                navArgument("path") { defaultValue = "" },
                navArgument("new") { defaultValue = "0" },
            ),
        ) { e ->
            FileScreen(
                nav,
                owner = e.arguments?.getString("owner") ?: "",
                name = e.arguments?.getString("name") ?: "",
                ref = (e.arguments?.getString("ref") ?: "").unb64(),
                path = (e.arguments?.getString("path") ?: "").unb64(),
                isNew = e.arguments?.getString("new") == "1",
            )
        }
        composable(
            Routes.ISSUE,
            arguments = listOf(
                navArgument("pr") { defaultValue = "0" },
            ),
        ) { e ->
            IssueScreen(
                nav,
                owner = e.arguments?.getString("owner") ?: "",
                name = e.arguments?.getString("name") ?: "",
                number = (e.arguments?.getString("number") ?: "0").toIntOrNull() ?: 0,
                isPr = e.arguments?.getString("pr") == "1",
            )
        }
        composable(Routes.NEW_ISSUE) { e ->
            NewIssueScreen(
                nav,
                e.arguments?.getString("owner") ?: "",
                e.arguments?.getString("name") ?: "",
            )
        }
        composable(Routes.COMMIT) { e ->
            CommitScreen(
                nav,
                e.arguments?.getString("owner") ?: "",
                e.arguments?.getString("name") ?: "",
                e.arguments?.getString("sha") ?: "",
            )
        }
        composable(Routes.GIST) { e ->
            GistScreen(nav, e.arguments?.getString("id") ?: "")
        }
    }
}

@Composable
private fun AppDrawer(current: String?, onSelect: (String) -> Unit, onLogout: () -> Unit) {
    val me = Session.me
    ModalDrawerSheet {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 28.dp)) {
                Avatar(me?.avatar_url, 64.dp)
                Spacer(Modifier.height(12.dp))
                Text(
                    me?.name ?: me?.login ?: "GitTouch",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (me != null) {
                    Text(
                        "@${me.login}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(8.dp))
            DRAWER_ITEMS.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    icon = { Icon(item.icon, null) },
                    selected = current == item.route,
                    onClick = { onSelect(item.route) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(8.dp))
            NavigationDrawerItem(
                label = { Text("Settings") },
                icon = { Icon(Icons.Default.Settings, null) },
                selected = current == Routes.SETTINGS,
                onClick = { onSelect(Routes.SETTINGS) },
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
            )
            NavigationDrawerItem(
                label = { Text("Log out") },
                icon = { Icon(Icons.AutoMirrored.Filled.Logout, null) },
                selected = false,
                onClick = onLogout,
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
