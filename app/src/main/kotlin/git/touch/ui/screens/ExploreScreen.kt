@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Repo
import git.touch.ui.Routes
import git.touch.ui.common.MenuBar
import git.touch.ui.common.PagedList
import git.touch.ui.common.PagedLoader
import git.touch.ui.common.StateHolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SORT_OPTIONS = listOf("stars" to "Звёзды", "forks" to "Форки", "updated" to "Недавно обновлённые")
private val PERIODS = listOf(0 to "За всё время", 7 to "Неделя", 30 to "Месяц", 365 to "Год")
private val LANGUAGES = listOf(
    "", "Kotlin", "Java", "Python", "JavaScript", "TypeScript", "Go", "Rust",
    "C++", "C#", "Swift", "PHP", "Dart", "Ruby", "Shell", "HTML",
)

private fun buildQuery(text: String, lang: String, days: Int): String {
    val parts = ArrayList<String>()
    if (text.isNotBlank()) parts += text.trim()
    if (lang.isNotEmpty()) parts += "language:$lang"
    if (days > 0) {
        val from = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() - days * 86_400_000L))
        parts += "created:>$from"
    }
    if (text.isBlank()) parts += if (days > 0) "stars:>5" else "stars:>1000"
    return parts.joinToString(" ")
}

/** Обзор всех публичных репозиториев GitHub: популярные, новые, по языку и периоду. */
@Composable
fun ExploreScreen(nav: NavController, onMenu: () -> Unit) {
    val holder: StateHolder = viewModel()
    var input by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var lang by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("stars") }
    var days by rememberSaveable { mutableStateOf(0) }

    val q = buildQuery(text, lang, days)
    val loader = holder.remember("explore:$q|$sort") {
        PagedLoader<Repo>(holder.scope) { p -> Api.searchRepos(q, p, sort) }
    }

    Scaffold(topBar = { MenuBar("Обзор", onMenu) }) { pad ->
        PagedList(
            loader = loader,
            modifier = Modifier.padding(pad).fillMaxSize(),
            emptyText = "Ничего не найдено — попробуйте изменить фильтры",
            emptyIcon = Icons.Default.Search,
            key = { it.id },
            header = {
                item("controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextField(
                            value = input,
                            onValueChange = { input = it },
                            placeholder = { Text("Название, тема или слово…") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            trailingIcon = {
                                if (input.isNotEmpty()) {
                                    IconButton(onClick = { input = ""; text = "" }) { Icon(Icons.Default.Close, "Очистить") }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { text = input.trim() }),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SORT_OPTIONS.forEach { (k, label) ->
                                FilterChip(selected = sort == k, onClick = { sort = k }, label = { Text(label) })
                            }
                        }
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PERIODS.forEach { (d, label) ->
                                FilterChip(selected = days == d, onClick = { days = d }, label = { Text("Созданы: $label".takeIf { d != 0 } ?: label) })
                            }
                        }
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LANGUAGES.forEach { l ->
                                FilterChip(selected = lang == l, onClick = { lang = l }, label = { Text(l.ifEmpty { "Все языки" }) })
                            }
                        }
                    }
                }
            },
        ) { r ->
            RepoCard(r, onClick = { nav.navigate(Routes.repo(r.owner.login, r.name)) })
        }
    }
}
