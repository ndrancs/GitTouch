package git.touch.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import git.touch.data.Api
import git.touch.data.ContentItem
import git.touch.data.GitCommit
import git.touch.data.Issue
import git.touch.data.PullRequest
import git.touch.data.Release
import git.touch.data.Run
import git.touch.data.errMsg
import git.touch.ui.common.PagedLoader
import git.touch.ui.common.ValueLoader
import git.touch.util.Bus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Состояние экрана репозитория: живёт в ViewModel записи навигации. */
class RepoVM(val owner: String, val name: String, private val scope: CoroutineScope) {
    val repo = ValueLoader(scope) { Api.repo(owner, name) }
    val branches = ValueLoader(scope) { Api.branches(owner, name) }

    var ref by mutableStateOf("")          // "" = ветка по умолчанию
    var path by mutableStateOf("")
    var starred by mutableStateOf<Boolean?>(null)

    var dirItems by mutableStateOf<List<ContentItem>?>(null)
    var dirLoading by mutableStateOf(false)
    var dirError by mutableStateOf<String?>(null)
    var readme by mutableStateOf<String?>(null)
    var readmeDir by mutableStateOf("")

    var seenVersion = Bus.contentVersion
    var branchRequest by mutableStateOf(false)

    private val cache = HashMap<String, List<ContentItem>>()
    private var dirJob: Job? = null
    private var readmeJob: Job? = null

    val effectiveRef: String get() = ref.ifEmpty { repo.value?.default_branch ?: "" }

    var commits by mutableStateOf(newCommits())
        private set

    private val issueLoaders = HashMap<String, PagedLoader<Issue>>()
    private val pullLoaders = HashMap<String, PagedLoader<PullRequest>>()
    var issueFilter by mutableStateOf("open")
    var pullFilter by mutableStateOf("open")

    var runs by mutableStateOf(newRuns())
        private set
    var releases by mutableStateOf(newReleases())
        private set

    init {
        repo.ensureLoaded()
        branches.ensureLoaded()
        scope.launch {
            try {
                starred = Api.isStarred(owner, name)
            } catch (e: Exception) {
                // неавторизованный/нет сети — звезда просто недоступна
            }
        }
    }

    private fun newCommits() = PagedLoader<GitCommit>(scope) { p ->
        val r = effectiveRef.ifEmpty { Api.repo(owner, name).default_branch }
        Api.commits(owner, name, r, p)
    }

    private fun newRuns() = PagedLoader<Run>(scope) { p -> Api.runs(owner, name, p) }
    private fun newReleases() = PagedLoader<Release>(scope) { p -> Api.releases(owner, name, p) }

    fun issueLoader(): PagedLoader<Issue> {
        val f = issueFilter
        return issueLoaders.getOrPut(f) { PagedLoader(scope) { p -> Api.issues(owner, name, f, p) } }
    }

    fun pullLoader(): PagedLoader<PullRequest> {
        val f = pullFilter
        return pullLoaders.getOrPut(f) { PagedLoader(scope) { p -> Api.pulls(owner, name, f, p) } }
    }

    fun selectRef(newRef: String) {
        ref = newRef
        path = ""
        commits = newCommits()
    }

    fun loadDir(force: Boolean = false) {
        val r = effectiveRef
        if (r.isEmpty()) return
        val p = path
        val key = "$r|$p"
        if (!force) {
            val hit = cache[key]
            if (hit != null) {
                dirItems = hit
                dirError = null
                dirLoading = false
                loadReadme(hit, r, p)
                return
            }
        }
        dirJob?.cancel()
        dirLoading = true
        dirError = null
        dirJob = scope.launch {
            try {
                val l = Api.contents(owner, name, p, r)
                cache[key] = l
                dirItems = l
                loadReadme(l, r, p)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                dirError = errMsg(e)
                dirItems = null
            }
            dirLoading = false
        }
    }

    private fun loadReadme(items: List<ContentItem>, r: String, dir: String) {
        readmeJob?.cancel()
        val re = Regex("(?i)^readme(\\.(md|markdown|txt|rst))?$")
        val item = items.firstOrNull { it.type == "file" && re.matches(it.name) }
        if (item == null) {
            readme = null
            return
        }
        readmeJob = scope.launch {
            try {
                readme = Api.fileText(owner, name, item.path, r)
                readmeDir = dir
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                readme = null
            }
        }
    }

    fun refreshAll() {
        cache.clear()
        repo.reload()
        branches.reload()
        loadDir(true)
        commits = newCommits()
        issueLoaders.clear()
        pullLoaders.clear()
        runs = newRuns()
        releases = newReleases()
    }

    fun toggleStar(onError: (String) -> Unit) {
        val cur = starred ?: return
        val r = repo.value
        starred = !cur
        if (r != null) repo.update(r.copy(stargazers_count = r.stargazers_count + if (!cur) 1 else -1))
        scope.launch {
            try {
                Api.star(owner, name, !cur)
            } catch (e: Exception) {
                starred = cur
                if (r != null) repo.update(r)
                onError(errMsg(e))
            }
        }
    }
}
