package git.touch

import android.app.Application
import git.touch.data.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class GitTouchApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        Session.init(this)
    }

    companion object {
        lateinit var instance: GitTouchApp
            private set

        /** Scope приложения для фоновых задач (скачивание). */
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
