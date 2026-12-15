package app.mintara.core.id

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

@OptIn(ExperimentalForeignApi::class)
actual object IdGenerator {
    actual fun newUuid(): String {
        val bytes = randomBytes(16)
        return formatUuidV4(bytes)
    }

    actual fun randomHexToken(numBytes: Int): String {
        require(numBytes >= 16) { "Token entropy must be at least 16 bytes (128 bits)" }
        return randomBytes(numBytes).toHexLower()
    }

    private fun randomBytes(count: Int): ByteArray {
        val bytes = ByteArray(count)
        val status = bytes.usePinned { pinned ->
            SecRandomCopyBytes(kSecRandomDefault, count.toULong(), pinned.addressOf(0))
        }
        check(status == errSecSuccess) { "SecRandomCopyBytes failed with status $status" }
        return bytes
    }
}
