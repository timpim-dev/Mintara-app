package app.mintara

import androidx.compose.ui.window.ComposeUIViewController
import app.mintara.database.IosDatabaseDriverFactory
import app.mintara.database.IosSecureKeyStore
import platform.UIKit.UIViewController

fun createMainViewController(): UIViewController {
    val deps = MintaraDependencies(
        driverFactory = IosDatabaseDriverFactory(),
        keyStore = IosSecureKeyStore(),
    )
    return ComposeUIViewController {
        MintaraApp(deps = deps)
    }
}
