package app.mintara

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import app.mintara.database.AndroidDatabaseDriverFactory
import app.mintara.database.AndroidSecureKeyStore

private object AndroidMintaraDepsHolder {
    @Volatile
    private var instance: MintaraDependencies? = null

    fun get(context: Context): MintaraDependencies =
        instance ?: synchronized(this) {
            val appCtx = context.applicationContext
            instance ?: MintaraDependencies(
                driverFactory = AndroidDatabaseDriverFactory(appCtx),
                keyStore = AndroidSecureKeyStore(appCtx),
            ).also {
                instance = it
            }
        }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AndroidNotificationBridge.init(applicationContext)
        AndroidFileExporterBridge.appContext = applicationContext
        ensureRuntimePermissions()
        val deps = AndroidMintaraDepsHolder.get(applicationContext)
        installOptInCrashHandler(deps)
        setContent {
            MintaraApp(
                deps = deps,
                onRequestNotificationPermission = { ensureRuntimePermissions() },
            )
        }
    }

    private fun installOptInCrashHandler(deps: MintaraDependencies) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                if (AuthSessionUiMemory.crashReportsEnabled) {
                    val topFrame = throwable.stackTrace
                        .firstOrNull { it.className.startsWith("app.mintara") }
                        ?.let { "${it.className.substringAfterLast('.')}:${it.lineNumber}" }
                        ?: "unknown"
                    val summary = "${throwable::class.simpleName ?: "Exception"} at $topFrame"
                    PrivacyPreferencesStore.savePendingCrashSummary(deps.keyStore, summary)
                }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun ensureRuntimePermissions() {
        val needed = mutableListOf<String>()
        // GrapheneOS treats INTERNET as a toggleable runtime permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.INTERNET) != PackageManager.PERMISSION_GRANTED) {
            needed += Manifest.permission.INTERNET
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1001)
        }
    }
}
