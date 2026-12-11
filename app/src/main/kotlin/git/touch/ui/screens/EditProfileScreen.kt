@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Session
import git.touch.data.errMsg
import git.touch.ui.common.Avatar
import git.touch.ui.common.BackBar
import kotlinx.coroutines.launch

@Composable
fun EditProfileScreen(nav: NavController) {
    val me = Session.me
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(me?.name ?: "") }
    var bio by rememberSaveable { mutableStateOf(me?.bio ?: "") }
    var company by rememberSaveable { mutableStateOf(me?.company ?: "") }
    var location by rememberSaveable { mutableStateOf(me?.location ?: "") }
    var blog by rememberSaveable { mutableStateOf(me?.blog ?: "") }
    var email by rememberSaveable { mutableStateOf(me?.email ?: "") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = { BackBar("Редактировать профиль", onBack = { nav.popBackStack() }) }) { pad ->
        Column(
            Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(me?.avatar_url, 64.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("@${me?.login ?: ""}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Фото профиля GitHub API изменить не позволяет — его меняют на github.com/settings/profile",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("Имя") }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.Person, null) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = bio, onValueChange = { bio = it },
                label = { Text("О себе") }, minLines = 3, maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = company, onValueChange = { company = it },
                label = { Text("Компания") }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.Business, null) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = location, onValueChange = { location = it },
                label = { Text("Местоположение") }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.LocationOn, null) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = blog, onValueChange = { blog = it },
                label = { Text("Сайт") }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.Link, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = email, onValueChange = { email = it },
                label = { Text("Публичный email") }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.Email, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            if (error != null) Text(error ?: "", color = MaterialTheme.colorScheme.error)
            Button(
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            val u = Api.updateProfile(
                                name.trim(), bio.trim(), company.trim(), location.trim(), blog.trim(), email.trim(),
                            )
                            Session.updateMe(u)
                            nav.popBackStack()
                        } catch (e: Exception) {
                            error = errMsg(e)
                        }
                        busy = false
                    }
                },
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Сохранить")
            }
            Text(
                "Для редактирования нужен токен со scope «user».",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
