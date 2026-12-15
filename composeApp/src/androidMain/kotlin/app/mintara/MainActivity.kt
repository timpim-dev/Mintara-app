package app.mintara

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.mintara.database.AndroidDatabaseDriverFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val deps = MintaraDependencies(AndroidDatabaseDriverFactory(applicationContext))
        setContent {
            MintaraApp(deps = deps)
        }
    }
}
