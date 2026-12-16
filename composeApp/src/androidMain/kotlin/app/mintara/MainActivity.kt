package app.mintara

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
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
        ensureNetworkPermissionOnHardenedOs()
        val deps = AndroidMintaraDepsHolder.get(applicationContext)
        setContent {
            MintaraApp(deps = deps)
        }
    }

    private fun ensureNetworkPermissionOnHardenedOs() {
        // GrapheneOS treats INTERNET as a toggleable runtime permission (can be denied after upgrade from offline build)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.INTERNET) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.INTERNET), 1001)
        }
    }
}
