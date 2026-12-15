package app.mintara

import androidx.compose.ui.window.ComposeUIViewController
import app.mintara.database.IosDatabaseDriverFactory
import platform.UIKit.UIViewController

fun createMainViewController(): UIViewController {
    val deps = MintaraDependencies(IosDatabaseDriverFactory())
    return ComposeUIViewController {
        MintaraApp(deps = deps)
    }
}
