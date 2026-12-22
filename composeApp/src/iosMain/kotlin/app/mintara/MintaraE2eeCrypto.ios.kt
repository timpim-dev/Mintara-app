package app.mintara

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreCrypto.CCKeyDerivationPBKDF
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreCrypto.CC_SHA512
import platform.CoreCrypto.CC_SHA512_DIGEST_LENGTH
import platform.CoreCrypto.CCCrypt
import platform.CoreCrypto.CCHmac
import platform.CoreCrypto.kCCAlgorithmAES
import platform.CoreCrypto.kCCDecrypt
import platform.CoreCrypto.kCCEncrypt
import platform.CoreCrypto.kCCHmacAlgSHA256
import platform.CoreCrypto.kCCOptionPKCS7Padding
import platform.CoreCrypto.kCCPBKDF2
import platform.CoreCrypto.kCCPRFHmacAlgSHA256
import platform.CoreCrypto.kCCSuccess
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault
import platform.posix.size_tVar

@Suppress("TooManyFunctions")
@OptIn(ExperimentalForeignApi::class, ExperimentalEncodingApi::class)
actual object MintaraE2eeCrypto {
    private const val PREFIX_V1 = "e2ee-v1"
    private const val PREFIX_V2 = "e2ee-v2"
    private const val PBKDF2_ITERS = 100_000u

    actual fun deriveBackupKeyBase64(email: String, password: String): String {
        val salt = "mintara-e2ee-v1:${email.trim().lowercase()}".encodeToByteArray()
        return Base64.encode(deriveRawKey(password, salt))
    }

    private fun deriveRawKey(passphrase: String, salt: ByteArray): ByteArray {
        val passBytes = passphrase.encodeToByteArray()
        val derived = ByteArray(32)
        val status = derived.usePinned { outPin ->
            salt.usePinned { saltPin ->
                CCKeyDerivationPBKDF(
                    kCCPBKDF2,
                    passphrase,
                    passBytes.size.toULong(),
                    saltPin.addressOf(0).reinterpret(),
                    salt.size.toULong(),
                    kCCPRFHmacAlgSHA256,
                    PBKDF2_ITERS,
                    outPin.addressOf(0).reinterpret(),
                    derived.size.toULong(),
                )
            }
        }
        require(status == kCCSuccess) { "PBKDF2 failed ($status)" }
        return derived
    }

    actual fun encryptWithPassphraseUtf8(plaintext: String, passphrase: String): String {
        require(passphrase.length >= 8) { "Sync passphrase must be at least 8 characters" }
        val salt = randomBytes(16)
        val masterKey = deriveRawKey(passphrase, salt)
        val (encKey, macKey) = splitKeys(masterKey)
        val iv = randomBytes(16)
        val ct = aesCbc(kCCEncrypt, encKey, iv, plaintext.encodeToByteArray())
        val mac = computeMac(macKey, salt + iv + ct)
        return listOf(PREFIX_V2, Base64.encode(salt), Base64.encode(iv), Base64.encode(mac), Base64.encode(ct))
            .joinToString(":")
    }

    actual fun decryptWithPassphraseUtf8(envelope: String, passphrase: String, legacyEmail: String?): String {
        if (envelope.startsWith("$PREFIX_V2:")) {
            val parts = envelope.split(':', limit = 5)
            require(parts.size == 5 && parts[0] == PREFIX_V2) { "Unsupported v2 backup envelope format" }
            val salt = Base64.decode(parts[1])
            val iv = Base64.decode(parts[2])
            val expectedMac = Base64.decode(parts[3])
            val ct = Base64.decode(parts[4])
            val masterKey = deriveRawKey(passphrase, salt)
            val (encKey, macKey) = splitKeys(masterKey)
            val actualMac = computeMac(macKey, salt + iv + ct)
            require(constantTimeEquals(actualMac, expectedMac)) { "Backup authentication failed" }
            return aesCbc(kCCDecrypt, encKey, iv, ct).decodeToString()
        }
        val legacyKey = deriveBackupKeyBase64(legacyEmail.orEmpty(), passphrase)
        return decryptUtf8(envelope, legacyKey)
    }

    actual fun encryptUtf8(plaintext: String, keyBase64: String): String {
        val masterKey = Base64.decode(keyBase64)
        val (encKey, macKey) = splitKeys(masterKey)
        val iv = randomBytes(16)
        val plainBytes = plaintext.encodeToByteArray()
        val ct = aesCbc(kCCEncrypt, encKey, iv, plainBytes)
        val mac = computeMac(macKey, iv + ct)
        return listOf(PREFIX_V1, Base64.encode(iv), Base64.encode(mac), Base64.encode(ct)).joinToString(":")
    }

    actual fun decryptUtf8(envelope: String, keyBase64: String): String {
        val parts = envelope.split(':', limit = 4)
        require(parts.size == 4 && parts[0] == PREFIX_V1) { "Unsupported backup envelope format" }
        val masterKey = Base64.decode(keyBase64)
        val (encKey, macKey) = splitKeys(masterKey)
        val iv = Base64.decode(parts[1])
        val expectedMac = Base64.decode(parts[2])
        val ct = Base64.decode(parts[3])
        val actualMac = computeMac(macKey, iv + ct)
        require(constantTimeEquals(actualMac, expectedMac)) { "Backup authentication failed" }
        return aesCbc(kCCDecrypt, encKey, iv, ct).decodeToString()
    }

    private fun randomBytes(size: Int): ByteArray {
        val out = ByteArray(size)
        val rng = out.usePinned { SecRandomCopyBytes(kSecRandomDefault, size.toULong(), it.addressOf(0)) }
        require(rng == errSecSuccess) { "SecRandomCopyBytes failed" }
        return out
    }

    private fun splitKeys(masterKey: ByteArray): Pair<ByteArray, ByteArray> {
        val digest = ByteArray(CC_SHA512_DIGEST_LENGTH)
        masterKey.usePinned { inPin ->
            digest.usePinned { outPin ->
                CC_SHA512(inPin.addressOf(0), masterKey.size.toUInt(), outPin.addressOf(0).reinterpret())
            }
        }
        return digest.copyOfRange(0, 32) to digest.copyOfRange(32, 64)
    }

    private fun computeMac(macKey: ByteArray, input: ByteArray): ByteArray {
        val out = ByteArray(CC_SHA256_DIGEST_LENGTH)
        macKey.usePinned { kPin ->
            input.usePinned { inPin ->
                out.usePinned { outPin ->
                    CCHmac(
                        kCCHmacAlgSHA256,
                        kPin.addressOf(0),
                        macKey.size.toULong(),
                        inPin.addressOf(0),
                        input.size.toULong(),
                        outPin.addressOf(0),
                    )
                }
            }
        }
        return out
    }

    private fun aesCbc(op: UInt, key: ByteArray, iv: ByteArray, input: ByteArray): ByteArray = memScoped {
        val outBuf = ByteArray(input.size + 16)
        val outLen = alloc<size_tVar>()
        val status = key.usePinned { kPin ->
            iv.usePinned { ivPin ->
                input.usePinned { inPin ->
                    outBuf.usePinned { outPin ->
                        CCCrypt(
                            op,
                            kCCAlgorithmAES,
                            kCCOptionPKCS7Padding,
                            kPin.addressOf(0),
                            key.size.toULong(),
                            ivPin.addressOf(0),
                            inPin.addressOf(0),
                            input.size.toULong(),
                            outPin.addressOf(0),
                            outBuf.size.toULong(),
                            outLen.ptr,
                        )
                    }
                }
            }
        }
        require(status == kCCSuccess) { "AES-CBC failed ($status)" }
        outBuf.copyOfRange(0, outLen.value.toInt())
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }
}
