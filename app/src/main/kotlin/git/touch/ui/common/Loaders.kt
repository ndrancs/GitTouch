package git.touch.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import git.touch.data.Page
import git.touch.data.errMsg
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Универсальный ViewModel-контейнер. Привязан к записи навигации, поэтому состояние
 * экрана (загруженные списки, позиции) живёт, пока экран в back stack.
 */
class StateHolder : ViewModel() {
    private val map = HashMap<String, Any>()
    val scope: CoroutineScope get() = viewModelScope

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> remember(key: String, create: () -> T): T =
        map.getOrPut(key) { create() } as T
}

/** Постраничный список с pull-to-refresh и дозагрузкой. */
class PagedLoader<T>(
    private val scope: CoroutineScope,
    private val fetch: suspend (Int) -> Page<T>,
) {
    var items by mutableStateOf<List<T>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var endReached by mutableStateOf(false)
        private set
    var started by mutableStateOf(false)
        private set

    private var page = 1
    private var job: Job? = null

    fun ensureLoaded() {
        if (!started) refresh(false)
    }

    fun refresh(pull: Boolean = true) {
        job?.cancel()
        started = true
        page = 1
        loading = true
        refreshing = pull
        error = null
        job = scope.launch {
            try {
                val p = fetch(1)
                items = p.items
                endReached = !p.hasMore
                page = 2
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = errMsg(e)
            }
            if (isActive) {
                loading = false
                refreshing = false
            }
        }
    }

    fun loadMore() {
        if (!started || loading || endReached || error != null) return
        loading = true
        job = scope.launch {
            try {
                val p = fetch(page)
                items = items + p.items
                endReached = !p.hasMore
                page++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = errMsg(e)
            }
            if (isActive) loading = false
        }
    }

    fun retry() {
        error = null
        if (items.isEmpty()) refresh(false) else loadMore()
    }
}

/** Загрузчик одного значения. */
class ValueLoader<T>(
    private val scope: CoroutineScope,
    private val fetch: suspend () -> T,
) {
    var value by mutableStateOf<T?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var started by mutableStateOf(false)
        private set

    private var job: Job? = null

    fun ensureLoaded() {
        if (!started) reload()
    }

    fun reload() {
        job?.cancel()
        started = true
        loading = true
        error = null
        job = scope.launch {
            try {
                value = fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = errMsg(e)
            }
            if (isActive) loading = false
        }
    }

    fun update(v: T) {
        value = v
    }
}
