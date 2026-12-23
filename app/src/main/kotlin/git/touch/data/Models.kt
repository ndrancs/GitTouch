package git.touch.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class User(
    val login: String = "",
    val id: Long = 0,
    val avatar_url: String? = null,
    val name: String? = null,
    val bio: String? = null,
    val company: String? = null,
    val location: String? = null,
    val blog: String? = null,
    val email: String? = null,
    val html_url: String? = null,
    val public_repos: Int = 0,
    val public_gists: Int = 0,
    val followers: Int = 0,
    val following: Int = 0,
    val type: String? = null,
    val created_at: String? = null,
)

@Serializable
data class Permissions(
    val admin: Boolean = false,
    val maintain: Boolean = false,
    val push: Boolean = false,
    val triage: Boolean = false,
    val pull: Boolean = false,
)

@Serializable
data class License(val name: String? = null, val spdx_id: String? = null)

@Serializable
data class Repo(
    val id: Long = 0,
    val name: String = "",
    val full_name: String = "",
    @SerialName("private") val isPrivate: Boolean = false,
    val owner: User = User(),
    val description: String? = null,
    val fork: Boolean = false,
    val parent: RepoParent? = null,
    val html_url: String = "",
    val language: String? = null,
    val stargazers_count: Int = 0,
    val forks_count: Int = 0,
    val watchers_count: Int = 0,
    val subscribers_count: Int = 0,
    val open_issues_count: Int = 0,
    val default_branch: String = "main",
    val updated_at: String? = null,
    val pushed_at: String? = null,
    val size: Long = 0,
    val archived: Boolean = false,
    val topics: List<String> = emptyList(),
    val license: License? = null,
    val permissions: Permissions? = null,
    val homepage: String? = null,
    val visibility: String? = null,
)

@Serializable
data class RepoParent(
    val name: String = "",
    val full_name: String = "",
    val owner: User = User(),
    val html_url: String = "",
    val default_branch: String = "main",
)

@Serializable
data class BranchCommit(val sha: String = "")

@Serializable
data class Branch(
    val name: String = "",
    @SerialName("protected") val isProtected: Boolean = false,
    val commit: BranchCommit = BranchCommit(),
)

@Serializable
data class ContentItem(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    val size: Long = 0,
    val type: String = "file",
    val download_url: String? = null,
    val html_url: String? = null,
)

@Serializable
data class FileContent(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    val size: Long = 0,
    val content: String? = null,
    val encoding: String? = null,
    val download_url: String? = null,
    val html_url: String? = null,
)

@Serializable
data class Label(val name: String = "", val color: String = "888888")

@Serializable
data class Issue(
    val number: Int = 0,
    val title: String = "",
    val state: String = "open",
    val body: String? = null,
    val user: User = User(),
    val labels: List<Label> = emptyList(),
    val comments: Int = 0,
    val created_at: String? = null,
    val updated_at: String? = null,
    val closed_at: String? = null,
    val pull_request: JsonObject? = null,
    val html_url: String = "",
    val locked: Boolean = false,
    val assignees: List<User> = emptyList(),
    val state_reason: String? = null,
)

@Serializable
data class Comment(
    val id: Long = 0,
    val body: String? = null,
    val user: User = User(),
    val created_at: String? = null,
    val html_url: String? = null,
    val author_association: String? = null,
)

@Serializable
data class PrRef(val ref: String = "", val sha: String = "", val label: String? = null)

@Serializable
data class PullRequest(
    val number: Int = 0,
    val title: String = "",
    val state: String = "open",
    val body: String? = null,
    val user: User = User(),
    val merged: Boolean = false,
    val mergeable: Boolean? = null,
    val mergeable_state: String? = null,
    val draft: Boolean = false,
    val head: PrRef = PrRef(),
    val base: PrRef = PrRef(),
    val commits: Int = 0,
    val additions: Int = 0,
    val deletions: Int = 0,
    val changed_files: Int = 0,
    val comments: Int = 0,
    val created_at: String? = null,
    val merged_at: String? = null,
    val html_url: String = "",
)

@Serializable
data class PrFile(
    val filename: String = "",
    val status: String = "",
    val additions: Int = 0,
    val deletions: Int = 0,
    val changes: Int = 0,
    val patch: String? = null,
)

@Serializable
data class CommitPerson(val name: String = "", val email: String? = null, val date: String? = null)

@Serializable
data class CommitInfo(
    val message: String = "",
    val author: CommitPerson = CommitPerson(),
    val committer: CommitPerson = CommitPerson(),
)

@Serializable
data class CommitStats(val total: Int = 0, val additions: Int = 0, val deletions: Int = 0)

@Serializable
data class GitCommit(
    val sha: String = "",
    val commit: CommitInfo = CommitInfo(),
    val author: User? = null,
    val html_url: String = "",
    val files: List<PrFile> = emptyList(),
    val stats: CommitStats? = null,
)

@Serializable
data class Asset(
    val id: Long = 0,
    val name: String = "",
    val size: Long = 0,
    val download_count: Int = 0,
    val content_type: String? = null,
    val created_at: String? = null,
)

@Serializable
data class Release(
    val id: Long = 0,
    val tag_name: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val published_at: String? = null,
    val created_at: String? = null,
    val assets: List<Asset> = emptyList(),
    val html_url: String = "",
    val author: User = User(),
)

@Serializable
data class Run(
    val id: Long = 0,
    val name: String? = null,
    val display_title: String? = null,
    val status: String? = null,
    val conclusion: String? = null,
    val head_branch: String? = null,
    val event: String? = null,
    val run_number: Int = 0,
    val created_at: String? = null,
    val html_url: String = "",
)

@Serializable
data class RunsResp(val total_count: Int = 0, val workflow_runs: List<Run> = emptyList())

@Serializable
data class GistFile(
    val filename: String = "",
    val language: String? = null,
    val size: Long = 0,
    val raw_url: String? = null,
    val content: String? = null,
    val truncated: Boolean = false,
)

@Serializable
data class Gist(
    val id: String = "",
    val description: String? = null,
    @SerialName("public") val isPublic: Boolean = true,
    val files: Map<String, GistFile> = emptyMap(),
    val created_at: String? = null,
    val updated_at: String? = null,
    val html_url: String = "",
    val owner: User? = null,
)

@Serializable
data class NotifSubject(val title: String = "", val type: String = "", val url: String? = null)

@Serializable
data class Notification(
    val id: String = "",
    val unread: Boolean = false,
    val reason: String = "",
    val updated_at: String? = null,
    val subject: NotifSubject = NotifSubject(),
    val repository: Repo = Repo(),
)

@Serializable
data class SearchResp<T>(val total_count: Int = 0, val items: List<T> = emptyList())

@Serializable
data class CodeHit(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    val html_url: String = "",
    val repository: Repo = Repo(),
)
