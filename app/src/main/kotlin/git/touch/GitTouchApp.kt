package git.touch

import android.app.Application
import git.touch.data.Session

class GitTouchApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        Session.init(this)
    }

    companion object {
        lateinit var instance: GitTouchApp
            private set
    }
}
