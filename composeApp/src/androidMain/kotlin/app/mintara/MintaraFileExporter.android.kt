package app.mintara

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

internal object AndroidFileExporterBridge {
    @Volatile
    var appContext: Context? = null
}

actual object MintaraFileExporter {
    actual fun exportJsonFile(filename: String, jsonContent: String): Result<String> = runCatching {
        val ctx = requireNotNull(AndroidFileExporterBridge.appContext) { "File exporter not initialized" }
        val safeName = filename.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "mintara-export.json" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Mintara")
            }
            val resolver = ctx.contentResolver
            val uri = requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)) {
                "Unable to create Downloads entry"
            }
            resolver.openOutputStream(uri)?.use { out ->
                out.write(jsonContent.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open Downloads output stream")
            "Downloads/Mintara/$safeName"
        } else {
            val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: ctx.filesDir
            val outDir = File(dir, "MintaraExports").apply { mkdirs() }
            val file = File(outDir, safeName)
            file.writeText(jsonContent, Charsets.UTF_8)
            file.absolutePath
        }
    }
}
