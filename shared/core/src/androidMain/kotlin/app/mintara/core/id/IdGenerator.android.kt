package app.mintara.core.id

import java.security.SecureRandom

actual object IdGenerator {
    private val secureRandom = SecureRandom()

    actual fun newUuid(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return formatUuidV4(bytes)
    }

    actual fun randomHexToken(numBytes: Int): String {
        require(numBytes >= 16) { "Token entropy must be at least 16 bytes (128 bits)" }
        val bytes = ByteArray(numBytes)
        secureRandom.nextBytes(bytes)
        return bytes.toHexLower()
    }
}
