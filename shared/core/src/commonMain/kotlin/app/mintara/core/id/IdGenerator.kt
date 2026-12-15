package app.mintara.core.id

/**
 * Generates collision-resistant RFC 4122 UUIDv4 strings backed by platform CSPRNG.
 */
expect object IdGenerator {
    fun newUuid(): String
    fun randomHexToken(numBytes: Int = 32): String
}

internal fun formatUuidV4(bytes: ByteArray): String {
    require(bytes.size == 16) { "UUID requires 16 bytes" }
    bytes[6] = ((bytes[6].toInt() and 0x0f) or 0x40).toByte() // version 4
    bytes[8] = ((bytes[8].toInt() and 0x3f) or 0x80).toByte() // RFC 4122 variant
    val hex = bytes.toHexLower()
    return buildString(36) {
        append(hex, 0, 8).append('-')
        append(hex, 8, 12).append('-')
        append(hex, 12, 16).append('-')
        append(hex, 16, 20).append('-')
        append(hex, 20, 32)
    }
}

internal fun ByteArray.toHexLower(): String {
    val chars = CharArray(size * 2)
    val digits = "0123456789abcdef"
    for (i in indices) {
        val v = this[i].toInt() and 0xFF
        chars[i * 2] = digits[v ushr 4]
        chars[i * 2 + 1] = digits[v and 0x0F]
    }
    return chars.concatToString()
}
