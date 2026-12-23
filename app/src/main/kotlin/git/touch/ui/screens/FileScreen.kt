@file:OptIn(ExperimentalMaterial3Api::class)

package git.touch.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import git.touch.data.Api
import git.touch.data.Downloader
import git.touch.data.Session
import git.touch.data.errMsg
import git.touch.ui.common.BackBar
import git.touch.ui.common.CenterLoading
import git.touch.ui.common.CommitDialog
import git.touch.ui.common.ConfirmDialog
import git.touch.ui.common.EmptyBox
import git.touch.ui.common.ErrorBox
import git.touch.ui.common.Highlighter
import git.touch.ui.common.Markdown
import git.touch.ui.common.StateHolder
import git.touch.ui.common.SyntaxColors
import git.touch.util.Bus
import git.touch.util.CODE_EXT
import git.touch.util.IMAGE_EXT
import git.touch.util.MARKDOWN_EXT
import git.touch.util.copyText
import git.touch.util.extOf
import git.touch.util.fmtSize
import git.touch.util.openUrl
import git.touch.util.shareText
import git.touch.util.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_EDIT_BYTES = 400 * 1024

class FileData(
    val name: String,
    val sha: String,
    val size: Long,
    val bytes: ByteArray,
    val text: String?,
    val image: ImageBitmap?,
)

class FileVM(
    val owner: String,
    val repo: String,
    val ref: String,
    val path: String,
    val isNew: Boolean,
    private val scope: CoroutineScope,
) {
    var loading by mutableStateOf(!isNew)
    var error by mutableStateOf<String?>(null)
    var data by mutableStateOf<FileData?>(null)
    var editing by mutableStateOf(isNew)
    var text by mutableStateOf(TextFieldValue(""))
    var newName by mutableStateOf("")
    var preview by mutableStateOf(true)
    var saving by mutableStateOf(false)

    val dirty: Boolean
        get() = if (isNew) text.text.isNotEmpty() else (data?.text != null && text.text != data?.text)

    val targetPath: String
        get() = if (isNew) (path.trim('/') + "/" + newName.trim('/')).trim('/') else path

    init {
        if (!isNew) load()
    }

    fun load() {
        loading = true
        error = null
        scope.launch {
            try {
                val fc = Api.file(owner, repo, path, ref)
                val bytes = withContext(Dispatchers.IO) {
                    val c = fc.content
                    if (!c.isNullOrBlank() && fc.encoding == "base64") Base64.decode(c, Base64.DEFAULT)
                    else Api.fileBytes(owner, repo, path, ref)
                }
                val name = fc.name.ifEmpty { path.substringAfterLast('/') }
                val ext = extOf(name)
                val image = if (ext in IMAGE_EXT) {
                    withContext(Dispatchers.IO) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }
                } else null
                val binary = bytes.take(8000).any { it == 0.toByte() }
                val t = if (image == null && !binary) String(bytes, Charsets.UTF_8) else null
                data = FileData(name, fc.sha, fc.size, bytes, t, image)
                text = TextFieldValue(t ?: "")
                preview = ext in MARKDOWN_EXT
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = errMsg(e)
            }
            loading = false
        }
    }

    fun insert(s: String, cursorBack: Int = 0) {
        val t = text
        val sel = t.selection
        val newText = t.text.replaceRange(sel.min, sel.max, s)
        text = TextFieldValue(newText, TextRange(sel.min + s.length - cursorBack))
    }

    /** Коммит изменений (или удаление файла). onDone получает текст ошибки либо null. */
    fun commit(message: String, newBranch: String?, delete: Boolean, onDone: (String?) -> Unit) {
        scope.launch {
            saving = true
            var err: String? = null
            try {
                var branch = ref
                if (newBranch != null) {
                    Api.createBranch(owner, repo, newBranch, ref)
                    branch = newBranch
                }
                if (delete) {
                    Api.deleteFile(owner, repo, path, message, data?.sha ?: "", branch)
                } else {
                    Api.putFile(
                        owner, repo, targetPath, message,
                        text.text.toByteArray(Charsets.UTF_8),
                        if (isNew) null else data?.sha,
                        branch,
                    )
                }
                Bus.contentChanged()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                err = errMsg(e)
            }
            saving = false
            onDone(err)
        }
    }
}

private val EXTRA_KEYS = listOf(
    "Tab" to ("    " to 0), "{}" to ("{}" to 1), "()" to ("()" to 1), "[]" to ("[]" to 1),
    "\"\"" to ("\"\"" to 1), "'" to ("'" to 0), ";" to (";" to 0), ":" to (":" to 0), "=" to ("=" to 0),
    "<" to ("<" to 0), ">" to (">" to 0), "/" to ("/" to 0), "\\" to ("\\" to 0), "#" to ("#" to 0),
    "$" to ("$" to 0), "&" to ("&" to 0), "|" to ("|" to 0), "!" to ("!" to 0), "_" to ("_" to 0), "-" to ("-" to 0),
)

@Composable
fun FileScreen(nav: NavController, owner: String, name: String, ref: String, path: String, isNew: Boolean) {
    val holder: StateHolder = viewModel()
    val vm = holder.remember("file") { FileVM(owner, name, ref, path, isNew, holder.scope) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }
    var showCommit by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var replacementText by remember { mutableStateOf("") }
    var findReplaceMessage by remember { mutableStateOf<String?>(null) }

    val data = vm.data
    val fileName = if (isNew) "New file" else path.substringAfterLast('/')
    val canEdit = data?.text != null && data.size <= MAX_EDIT_BYTES

    fun msg(s: String) {
        scope.launch { snack.showSnackbar(s) }
    }

    fun exitEdit() {
        if (isNew) nav.popBackStack() else {
            vm.editing = false
            vm.text = TextFieldValue(vm.data?.text ?: "")
        }
    }

    BackHandler(enabled = vm.editing && vm.dirty) { showDiscard = true }
    BackHandler(enabled = vm.editing && !vm.dirty && !isNew) { exitEdit() }

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            BackBar(
                title = fileName,
                subtitle = if (isNew) "$owner/$name · $ref" else "$owner/$name · $ref",
                onBack = {
                    if (vm.editing && vm.dirty) showDiscard = true else nav.popBackStack()
                },
                actions = {
                    if (vm.editing) {
                        TextButton(
                            onClick = {
                                findReplaceMessage = null
                                showFindReplace = true
                            },
                        ) { Text("Find & replace") }
                        IconButton(
                            onClick = { deleting = false; showCommit = true },
                            enabled = vm.dirty && (!isNew || vm.newName.isNotBlank()) && !vm.saving,
                        ) { Icon(Icons.Default.Check, "Commit") }
                        IconButton(onClick = { if (vm.dirty) showDiscard = true else exitEdit() }) {
                            Icon(Icons.Default.Close, "Discard changes")
                        }
                    } else if (data != null) {
                        if (canEdit) {
                            IconButton(onClick = { vm.editing = true }) { Icon(Icons.Default.Edit, "Edit") }
                        }
                        if (data.text != null) {
                            IconButton(onClick = { ctx.copyText(fileName, data.text) }) {
                                Icon(Icons.Default.ContentCopy, "Copy")
                            }
                        }
                        IconButton(onClick = {
                            Downloader.download(
                                "${Api.BASE}/repos/$owner/$name/contents/${Api.enc(path)}?ref=${Uri.encode(ref)}",
                                fileName,
                                Api.ACCEPT_RAW,
                            )
                        }) { Icon(Icons.Default.Download, "Download") }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Open on GitHub") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) },
                                    onClick = { menu = false; ctx.openUrl("https://github.com/$owner/$name/blob/$ref/$path") },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share link") },
                                    leadingIcon = { Icon(Icons.Default.Share, null) },
                                    onClick = { menu = false; ctx.shareText("https://github.com/$owner/$name/blob/$ref/$path") },
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Delete file", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menu = false; deleting = true; showCommit = true },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize()) {
            val err = vm.error
            when {
                vm.loading -> CenterLoading()
                err != null -> ErrorBox(err) { vm.load() }
                vm.editing -> Editor(
                    vm = vm,
                    showFindReplace = showFindReplace,
                    onDismissFindReplace = { showFindReplace = false },
                    findText = findText,
                    onFindTextChange = {
                        findText = it
                        findReplaceMessage = null
                    },
                    replacementText = replacementText,
                    onReplacementTextChange = { replacementText = it },
                    findReplaceMessage = findReplaceMessage,
                    onFindReplaceMessageChange = { findReplaceMessage = it },
                )
                data == null -> Unit
                data.image != null -> {
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), contentAlignment = Alignment.TopCenter) {
                        Image(data.image, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                    }
                }
                data.text == null -> {
                    EmptyBox("Binary file · ${fmtSize(data.size)}", Icons.Default.InsertDriveFile)
                }
                else -> {
                    val dir = path.substringBeforeLast('/', "")
                    val base = "https://raw.githubusercontent.com/$owner/$name/$ref" + if (dir.isEmpty()) "" else "/$dir"
                    Viewer(vm, data.text, extOf(data.name), base)
                }
            }
        }
    }

    if (showCommit) {
        val target = vm.targetPath
        CommitDialog(
            title = if (deleting) "Delete file" else "Save changes",
            defaultMessage = when {
                deleting -> "Delete ${path.substringAfterLast('/')}"
                isNew -> "Create ${target.substringAfterLast('/')}"
                else -> "Update ${path.substringAfterLast('/')}"
            },
            branch = ref,
            busy = vm.saving,
            onDismiss = { showCommit = false },
            onConfirm = { message, newBranch ->
                vm.commit(message, newBranch, deleting) { err ->
                    if (err != null) {
                        msg(err)
                    } else {
                        showCommit = false
                        ctx.toast(if (deleting) "File deleted" else "Changes committed")
                        if (isNew || deleting) nav.popBackStack() else {
                            vm.editing = false
                            vm.load()
                        }
                    }
                }
            },
        )
    }

    if (showDiscard) {
        ConfirmDialog(
            title = "Discard changes?",
            text = "Unsaved changes will be lost.",
            confirmLabel = "Discard",
            destructive = true,
            onDismiss = { showDiscard = false },
            onConfirm = {
                showDiscard = false
                if (isNew) nav.popBackStack() else exitEdit()
            },
        )
    }
}

@Composable
private fun Viewer(vm: FileVM, text: String, ext: String, rawBase: String) {
    val isMd = ext in MARKDOWN_EXT
    val lineCount = remember(text) { text.count { it == '\n' } + 1 }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isMd) {
                FilterChip(selected = vm.preview, onClick = { vm.preview = true }, label = { Text("Preview") })
                FilterChip(selected = !vm.preview, onClick = { vm.preview = false }, label = { Text("Code") })
            }
            Text(
                "$lineCount lines · ${fmtSize(text.length.toLong())}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider()
        if (isMd && vm.preview) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Markdown(text, Modifier.fillMaxWidth(), rawBase = rawBase)
            }
        } else {
            CodeView(text, ext)
        }
    }
}

@Composable
private fun CodeView(text: String, ext: String) {
    val lines = remember(text) { text.split("\n") }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val colors = if (dark) SyntaxColors.Dark else SyntaxColors.Light
    val highlight = ext in CODE_EXT
    val digits = lines.size.toString().length
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val fg = MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
        LazyColumn(Modifier.fillMaxHeight(), contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)) {
            itemsIndexed(lines) { i, line ->
                Row {
                    Text(
                        (i + 1).toString().padStart(digits),
                        modifier = Modifier.padding(start = 6.dp, end = 12.dp),
                        style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = muted),
                    )
                    val shown = line.ifEmpty { " " }
                    Text(
                        if (highlight) Highlighter.highlight(shown, colors) else AnnotatedString(shown),
                        style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = fg),
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun Editor(
    vm: FileVM,
    showFindReplace: Boolean,
    onDismissFindReplace: () -> Unit,
    findText: String,
    onFindTextChange: (String) -> Unit,
    replacementText: String,
    onReplacementTextChange: (String) -> Unit,
    findReplaceMessage: String?,
    onFindReplaceMessageChange: (String?) -> Unit,
) {
    val ext = extOf(vm.data?.name ?: vm.newName)
    val syntaxColors = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        SyntaxColors.Dark
    } else {
        SyntaxColors.Light
    }
    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()
    val editorFocusRequester = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()
    var focusEditorAfterFind by remember { mutableStateOf(false) }
    val lineHeightPx = with(LocalDensity.current) { 19.sp.toPx() }
    val topPaddingPx = with(LocalDensity.current) { 12.dp.toPx() }

    LaunchedEffect(showFindReplace, focusEditorAfterFind) {
        if (!showFindReplace && focusEditorAfterFind) {
            editorFocusRequester.requestFocus()
            focusEditorAfterFind = false
        }
    }

    fun selectMatch(index: Int, queryLength: Int) {
        vm.text = vm.text.copy(selection = TextRange(index, index + queryLength))
        focusEditorAfterFind = true
        val line = vm.text.text.substring(0, index).count { it == '\n' }
        coroutineScope.launch {
            verticalScroll.animateScrollTo((line * lineHeightPx + topPaddingPx).toInt())
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Word wrap", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = Session.wordWrap,
                onCheckedChange = { Session.updateWordWrap(it) },
            )
        }
        if (vm.isNew) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                val dir = vm.path.trim('/')
                if (dir.isNotEmpty()) {
                    Text("$dir/", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(
                    value = vm.newName,
                    onValueChange = { vm.newName = it },
                    label = { Text("File name (folders allowed)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(verticalScroll)
                .then(if (Session.wordWrap) Modifier else Modifier.horizontalScroll(horizontalScroll))
        ) {
            BasicTextField(
                value = vm.text,
                onValueChange = { vm.text = it },
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                visualTransformation = VisualTransformation { source ->
                    val transformed = if (ext in CODE_EXT) {
                        Highlighter.highlightDocument(source.text, syntaxColors)
                    } else {
                        AnnotatedString(source.text)
                    }
                    TransformedText(transformed, OffsetMapping.Identity)
                },
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 400.dp)
                    .padding(12.dp)
                    .focusRequester(editorFocusRequester),
            )
        }
        HorizontalDivider()
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                EXTRA_KEYS.forEach { (label, ins) ->
                    TextButton(
                        onClick = { vm.insert(ins.first, ins.second) },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Text(label, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        if (showFindReplace) {
            AlertDialog(
                onDismissRequest = onDismissFindReplace,
                title = { Text("Find and replace") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = findText,
                            onValueChange = onFindTextChange,
                            label = { Text("Find") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = replacementText,
                            onValueChange = onReplacementTextChange,
                            label = { Text("Replace with") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        findReplaceMessage?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    Column(horizontalAlignment = Alignment.End) {
                        Row {
                            TextButton(
                                onClick = onDismissFindReplace,
                            ) { Text("Done") }
                            TextButton(
                                enabled = findText.isNotEmpty(),
                                onClick = {
                                    val query = findText
                                    val current = vm.text
                                    val from = current.selection.end.coerceIn(0, current.text.length)
                                    val index = current.text.indexOf(query, from).let {
                                        if (it >= 0) it else current.text.indexOf(query)
                                    }
                                    if (index >= 0) {
                                        selectMatch(index, query.length)
                                        onFindReplaceMessageChange(null)
                                    } else {
                                        onFindReplaceMessageChange("No matches found")
                                    }
                                },
                            ) { Text("Find next") }
                        }
                        Row {
                            TextButton(
                                enabled = findText.isNotEmpty(),
                                onClick = {
                                    val query = findText
                                    val current = vm.text
                                    val selection = current.selection
                                    val selectedMatch = selection.min < selection.max &&
                                        current.text.substring(selection.min, selection.max) == query
                                    val from = if (selectedMatch) selection.min else selection.end
                                    val index = if (selectedMatch) from else current.text.indexOf(query, from)
                                        .let { if (it >= 0) it else current.text.indexOf(query) }
                                    if (index >= 0) {
                                        val updated = current.text.replaceRange(
                                            index,
                                            index + query.length,
                                            replacementText,
                                        )
                                        val cursor = index + replacementText.length
                                        vm.text = TextFieldValue(updated, TextRange(cursor))
                                        onFindReplaceMessageChange("Replaced one match")
                                    } else {
                                        onFindReplaceMessageChange("No matches found")
                                    }
                                },
                            ) { Text("Replace") }
                            TextButton(
                                enabled = findText.isNotEmpty(),
                                onClick = {
                                    val query = findText
                                    val content = vm.text.text
                                    var count = 0
                                    var index = content.indexOf(query)
                                    while (index >= 0) {
                                        count++
                                        index = content.indexOf(query, index + query.length)
                                    }
                                    if (count > 0) {
                                        val updated = content.replace(query, replacementText)
                                        vm.text = TextFieldValue(updated, TextRange(updated.length))
                                        onFindReplaceMessageChange("Replaced $count ${if (count == 1) "match" else "matches"}")
                                    } else {
                                        onFindReplaceMessageChange("No matches found")
                                    }
                                },
                            ) { Text("Replace all") }
                        }
                    }
                },
                dismissButton = {},
            )
        }
    }
}
