package app.mintara

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.mintara.database.AndroidDatabaseDriverFactory

private object AndroidMintaraDepsHolder {
    @Volatile
    private var instance: MintaraDependencies? = null

    fun get(context: Context): MintaraDependencies =
        instance ?: synchronized(this) {
            instance ?: MintaraDependencies(AndroidDatabaseDriverFactory(context.applicationContext)).also {
                instance = it
            }
        }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val deps = AndroidMintaraDepsHolder.get(applicationContext)
        setContent {
            MintaraApp(deps = deps)
        }
    }
}
