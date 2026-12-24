package git.touch

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import git.touch.data.Downloader
import git.touch.ui.GitTouchRoot
import git.touch.ui.theme.GitTouchTheme

class MainActivity : ComponentActivity() {

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Downloader.resumePending(this)

        // Уведомления о загрузках (Android 13+) и запись в «Загрузки» (Android 9 и ниже).
        val wanted = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT <= 28) wanted += Manifest.permission.WRITE_EXTERNAL_STORAGE
        if (wanted.isNotEmpty() && savedInstanceState == null) permissions.launch(wanted.toTypedArray())

        setContent {
            GitTouchTheme {
                GitTouchRoot()
            }
        }
    }
}
