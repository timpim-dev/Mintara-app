package app.mintara

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.writeToFile

actual object MintaraFileExporter {
    @OptIn(ExperimentalForeignApi::class)
    actual fun exportJsonFile(filename: String, jsonContent: String): Result<String> = runCatching {
        val safeName = filename.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "mintara-export.json" }
        val urls = NSFileManager.defaultManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask)
        val docPath = (urls.firstOrNull() as? platform.Foundation.NSURL)?.path
            ?: error("iOS Documents directory unavailable")
        val fullPath = "$docPath/$safeName"
        @Suppress("CAST_NEVER_SUCCEEDS")
        val nsText = jsonContent as NSString
        val ok = nsText.writeToFile(fullPath, atomically = true, encoding = NSUTF8StringEncoding, error = null)
        require(ok) { "Failed to write export file" }
        fullPath
    }
}
