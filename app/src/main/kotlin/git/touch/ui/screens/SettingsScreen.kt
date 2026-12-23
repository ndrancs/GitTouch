@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import git.touch.data.Session
import git.touch.data.ThemeMode
import git.touch.ui.common.Avatar
import git.touch.ui.common.MenuBar
import git.touch.ui.common.SectionLabel

@Composable
fun SettingsScreen(nav: NavController, onMenu: () -> Unit) {
    val me = Session.me
    Scaffold(topBar = { MenuBar("Settings", onMenu) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionLabel("Account")
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(me?.avatar_url, 48.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(me?.name ?: me?.login ?: "—", style = MaterialTheme.typography.titleMedium)
                    Text(
                        me?.login?.let { "@$it" } ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SectionLabel("Theme")
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.DARK to "Dark", ThemeMode.LIGHT to "Light", ThemeMode.SYSTEM to "System").forEach { (m, label) ->
                    FilterChip(selected = Session.themeMode == m, onClick = { Session.setTheme(m) }, label = { Text(label) })
                }
            }
            Spacer(Modifier.height(8.dp))
            val dynamicAvailable = Build.VERSION.SDK_INT >= 31
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Material You", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (dynamicAvailable) "Accent colors from wallpaper (surfaces retain the GitHub Dark look)"
                        else "Requires Android 12 or later",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = Session.dynamicColor && dynamicAvailable,
                    onCheckedChange = { Session.setDynamic(it) },
                    enabled = dynamicAvailable,
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SectionLabel("Downloads")
            Text(
                "ZIP archives, releases, and files are saved to Downloads/GitTouch. Downloads run in the background, with progress shown in a notification.",
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            SectionLabel("About")
            Text(
                "GitTouch 1.0 — a full-featured GitHub client: code, editor, issues, pull requests, releases, Actions, and gists.",
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { Session.logout() },
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            ) { Text("Log out") }
            Spacer(Modifier.height(24.dp))
        }
    }
}
