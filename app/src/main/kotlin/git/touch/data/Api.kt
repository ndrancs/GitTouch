package git.touch.data

import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class ApiException(val code: Int, message: String) : Exception(message)

class Page<T>(val items: List<T>, val hasMore: Boolean)

class Resp(val code: Int, val bytes: ByteArray) {
    val text: String get() = String(bytes, Charsets.UTF_8)
}

fun errMsg(e: Throwable): String = when (e) {
    is ApiException -> when (e.code) {
        401 -> "Authentication required"
        404 -> "Not found"
        else -> e.message ?: "Error ${e.code}"
    }
    is java.net.UnknownHostException,
    is java.net.SocketTimeoutException,
    is java.net.ConnectException -> "No internet connection"
    else -> e.message ?: e.javaClass.simpleName
}

object Api {
    const val BASE = "https://api.github.com"
    const val PER = 30
    const val ACCEPT_JSON = "application/vnd.github+json"
    const val ACCEPT_RAW = "application/vnd.github.raw"

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        explicitNulls = false
    }

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    /** Кодирует каждый сегмент пути, сохраняя «/». */
    fun enc(path: String): String = path.split("/").joinToString("/") { Uri.encode(it) }

    suspend fun raw(
        method: String,
        path: String,
        body: JsonElement? = null,
        accept: String = ACCEPT_JSON,
        query: Map<String, String> = emptyMap(),
        token: String? = Session.token,
    ): Resp = withContext(Dispatchers.IO) {
        val base = if (path.startsWith("http")) path else BASE + path
        val url = base.toHttpUrl().newBuilder().apply {
            query.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        val rb = if (method == "GET" || (method == "DELETE" && body == null)) {
            null
        } else {
            (body?.toString() ?: "").toRequestBody(JSON_MEDIA)
        }
        val builder = Request.Builder().url(url).method(method, rb)
            .header("Accept", accept)
            .header("X-GitHub-Api-Version", "2022-11-28")
        if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer $token")
        client.newCall(builder.build()).execute().use { r ->
            Resp(r.code, r.body?.bytes() ?: ByteArray(0))
        }
    }

    private fun errorOf(r: Resp): String {
        val m = try {
            json.parseToJsonElement(r.text).jsonObject["message"]?.jsonPrimitive?.content
        } catch (e: Exception) {
            null
        }
        return m ?: "HTTP ${r.code}"
    }

    suspend fun call(
        method: String,
        path: String,
        body: JsonElement? = null,
        accept: String = ACCEPT_JSON,
        query: Map<String, String> = emptyMap(),
        token: String? = Session.token,
    ): String {
        val r = raw(method, path, body, accept, query, token)
        if (r.code in 200..299) return r.text
        if (r.code == 401 && token != null && token == Session.token) Session.onUnauthorized()
        throw ApiException(r.code, errorOf(r))
    }

    private suspend inline fun <reified T> get(path: String, vararg q: Pair<String, String>): T =
        json.decodeFromString<T>(call("GET", path, query = q.toMap()))

    private suspend inline fun <reified T> list(
        path: String,
        page: Int,
        vararg q: Pair<String, String>,
    ): Page<T> {
        val items = get<List<T>>(path, "per_page" to "$PER", "page" to "$page", *q)
        return Page(items, items.size >= PER)
    }

    private suspend fun status(method: String, path: String): Int = raw(method, path).code

    // ---------- Пользователи ----------

    suspend fun validate(token: String): User =
        json.decodeFromString<User>(call("GET", "/user", token = token))

    suspend fun me(): User = get("/user")
    suspend fun user(login: String): User = get("/users/$login")

    suspend fun updateProfile(
        name: String, bio: String, company: String, location: String, blog: String, email: String,
    ): User = json.decodeFromString<User>(
        call("PATCH", "/user", buildJsonObject {
            put("name", name)
            put("bio", bio)
            put("company", company)
            put("location", location)
            put("blog", blog)
            put("email", email)
        })
    )
    suspend fun isFollowing(login: String): Boolean = status("GET", "/user/following/$login") == 204
    suspend fun follow(login: String, on: Boolean) {
        call(if (on) "PUT" else "DELETE", "/user/following/$login")
    }

    // ---------- Репозитории ----------

    suspend fun myRepos(page: Int, sort: String = "updated"): Page<Repo> =
        list("/user/repos", page, "sort" to sort, "affiliation" to "owner,collaborator,organization_member")

    suspend fun myStarred(page: Int): Page<Repo> =
        list("/user/starred", page, "sort" to "created")

    suspend fun userRepos(login: String, page: Int): Page<Repo> =
        list("/users/$login/repos", page, "sort" to "updated")

    suspend fun userStarred(login: String, page: Int): Page<Repo> =
        list("/users/$login/starred", page)

    suspend fun repo(o: String, r: String): Repo = get("/repos/$o/$r")

    suspend fun isStarred(o: String, r: String): Boolean = status("GET", "/user/starred/$o/$r") == 204
    suspend fun star(o: String, r: String, on: Boolean) {
        call(if (on) "PUT" else "DELETE", "/user/starred/$o/$r")
    }

    suspend fun fork(o: String, r: String): Repo =
        json.decodeFromString<Repo>(call("POST", "/repos/$o/$r/forks", buildJsonObject { }))

    suspend fun syncFork(o: String, r: String, branch: String) {
        call("POST", "/repos/$o/$r/merge-upstream", buildJsonObject {
            put("branch", branch)
        })
    }

    suspend fun deleteRepo(o: String, r: String) {
        call("DELETE", "/repos/$o/$r")
    }

    suspend fun createRepo(name: String, description: String, isPrivate: Boolean, readme: Boolean): Repo =
        json.decodeFromString<Repo>(
            call("POST", "/user/repos", buildJsonObject {
                put("name", name)
                put("description", description)
                put("private", isPrivate)
                put("auto_init", readme)
            })
        )

    suspend fun branches(o: String, r: String): List<Branch> =
        get("/repos/$o/$r/branches", "per_page" to "100")

    suspend fun createBranch(o: String, r: String, newName: String, fromRef: String) {
        val sha = call("GET", "/repos/$o/$r/commits/${enc(fromRef)}", accept = "application/vnd.github.sha").trim()
        call("POST", "/repos/$o/$r/git/refs", buildJsonObject {
            put("ref", "refs/heads/$newName")
            put("sha", sha)
        })
    }

    // ---------- Файлы ----------

    suspend fun contents(o: String, r: String, path: String, ref: String): List<ContentItem> {
        val p = if (path.isEmpty()) "/repos/$o/$r/contents" else "/repos/$o/$r/contents/${enc(path)}"
        return get(p, "ref" to ref)
    }

    suspend fun file(o: String, r: String, path: String, ref: String): FileContent =
        get("/repos/$o/$r/contents/${enc(path)}", "ref" to ref)

    suspend fun fileBytes(o: String, r: String, path: String, ref: String): ByteArray {
        val resp = raw("GET", "/repos/$o/$r/contents/${enc(path)}", accept = ACCEPT_RAW, query = mapOf("ref" to ref))
        if (resp.code !in 200..299) throw ApiException(resp.code, errorOf(resp))
        return resp.bytes
    }

    suspend fun fileText(o: String, r: String, path: String, ref: String): String =
        String(fileBytes(o, r, path, ref), Charsets.UTF_8)

    suspend fun putFile(
        o: String, r: String, path: String, message: String,
        content: ByteArray, sha: String?, branch: String,
    ) {
        call("PUT", "/repos/$o/$r/contents/${enc(path)}", buildJsonObject {
            put("message", message)
            put("content", Base64.encodeToString(content, Base64.NO_WRAP))
            if (sha != null) put("sha", sha)
            put("branch", branch)
        })
    }

    suspend fun deleteFile(o: String, r: String, path: String, message: String, sha: String, branch: String) {
        call("DELETE", "/repos/$o/$r/contents/${enc(path)}", buildJsonObject {
            put("message", message)
            put("sha", sha)
            put("branch", branch)
        })
    }

    // ---------- Коммиты ----------

    suspend fun commits(o: String, r: String, ref: String, page: Int): Page<GitCommit> =
        list("/repos/$o/$r/commits", page, "sha" to ref)

    suspend fun commit(o: String, r: String, sha: String): GitCommit = get("/repos/$o/$r/commits/$sha")

    // ---------- Issues / PR ----------

    suspend fun issues(o: String, r: String, state: String, page: Int): Page<Issue> {
        val raw = get<List<Issue>>(
            "/repos/$o/$r/issues", "per_page" to "$PER", "page" to "$page", "state" to state
        )
        return Page(raw.filter { it.pull_request == null }, raw.size >= PER)
    }

    suspend fun pulls(o: String, r: String, state: String, page: Int): Page<PullRequest> =
        list("/repos/$o/$r/pulls", page, "state" to state)

    suspend fun issue(o: String, r: String, n: Int): Issue = get("/repos/$o/$r/issues/$n")

    suspend fun issueComments(o: String, r: String, n: Int, page: Int): Page<Comment> =
        list("/repos/$o/$r/issues/$n/comments", page)

    suspend fun addComment(o: String, r: String, n: Int, body: String): Comment =
        json.decodeFromString<Comment>(
            call("POST", "/repos/$o/$r/issues/$n/comments", buildJsonObject { put("body", body) })
        )

    suspend fun setIssueState(o: String, r: String, n: Int, state: String) {
        call("PATCH", "/repos/$o/$r/issues/$n", buildJsonObject { put("state", state) })
    }

    suspend fun createIssue(o: String, r: String, title: String, body: String): Issue =
        json.decodeFromString<Issue>(
            call("POST", "/repos/$o/$r/issues", buildJsonObject {
                put("title", title)
                put("body", body)
            })
        )

    suspend fun pull(o: String, r: String, n: Int): PullRequest = get("/repos/$o/$r/pulls/$n")

    suspend fun pullFiles(o: String, r: String, n: Int): List<PrFile> {
        val all = ArrayList<PrFile>()
        for (page in 1..3) {
            val l = get<List<PrFile>>("/repos/$o/$r/pulls/$n/files", "per_page" to "100", "page" to "$page")
            all += l
            if (l.size < 100) break
        }
        return all
    }

    suspend fun mergePull(o: String, r: String, n: Int, method: String) {
        call("PUT", "/repos/$o/$r/pulls/$n/merge", buildJsonObject { put("merge_method", method) })
    }

    // ---------- Релизы / Actions ----------

    suspend fun releases(o: String, r: String, page: Int): Page<Release> = list("/repos/$o/$r/releases", page)

    suspend fun runs(o: String, r: String, page: Int): Page<Run> {
        val resp = get<RunsResp>("/repos/$o/$r/actions/runs", "per_page" to "$PER", "page" to "$page")
        return Page(resp.workflow_runs, resp.workflow_runs.size >= PER)
    }

    // ---------- Поиск ----------

    suspend fun searchRepos(q: String, page: Int, sort: String? = null): Page<Repo> {
        val params = mutableListOf("q" to q, "per_page" to "$PER", "page" to "$page")
        if (sort != null) {
            params += "sort" to sort
            params += "order" to "desc"
        }
        val r = get<SearchResp<Repo>>("/search/repositories", *params.toTypedArray())
        return Page(r.items, r.items.size >= PER)
    }

    suspend fun searchUsers(q: String, page: Int): Page<User> {
        val r = get<SearchResp<User>>("/search/users", "q" to q, "per_page" to "$PER", "page" to "$page")
        return Page(r.items, r.items.size >= PER)
    }

    suspend fun searchCode(q: String, page: Int): Page<CodeHit> {
        val r = get<SearchResp<CodeHit>>("/search/code", "q" to q, "per_page" to "$PER", "page" to "$page")
        return Page(r.items, r.items.size >= PER)
    }

    // ---------- Уведомления ----------

    suspend fun notifications(page: Int): Page<Notification> =
        list("/notifications", page, "all" to "true")

    suspend fun markRead(id: String) {
        call("PATCH", "/notifications/threads/$id")
    }

    suspend fun markAllRead() {
        call("PUT", "/notifications", buildJsonObject { })
    }

    // ---------- Gists ----------

    suspend fun gists(page: Int): Page<Gist> = list("/gists", page)

    suspend fun gist(id: String): Gist = get("/gists/$id")

    suspend fun createGist(description: String, isPublic: Boolean, filename: String, content: String): Gist =
        json.decodeFromString<Gist>(
            call("POST", "/gists", buildJsonObject {
                put("description", description)
                put("public", isPublic)
                put("files", buildJsonObject {
                    put(filename, buildJsonObject { put("content", content) })
                })
            })
        )

    suspend fun deleteGist(id: String) {
        call("DELETE", "/gists/$id")
    }

    // ---------- Ссылки для скачивания ----------

    fun zipballUrl(o: String, r: String, ref: String) = "$BASE/repos/$o/$r/zipball/${enc(ref)}"
    fun tarballUrl(o: String, r: String, ref: String) = "$BASE/repos/$o/$r/tarball/${enc(ref)}"
    fun assetUrl(o: String, r: String, id: Long) = "$BASE/repos/$o/$r/releases/assets/$id"
}
