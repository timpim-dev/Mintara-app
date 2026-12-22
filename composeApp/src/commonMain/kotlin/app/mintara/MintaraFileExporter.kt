package app.mintara

/**
 * Cross-platform JSON file exporter for both offline local workspace exports
 * and cloud account data exports.
 */
expect object MintaraFileExporter {
    fun exportJsonFile(filename: String, jsonContent: String): Result<String>
}
