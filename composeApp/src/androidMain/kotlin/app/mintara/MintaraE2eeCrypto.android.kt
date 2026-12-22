package app.mintara

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

actual object MintaraE2eeCrypto {
    private const val PREFIX_V1 = "e2ee-v1"
    private const val PREFIX_V2 = "e2ee-v2"
    private const val PBKDF2_ITERS = 100_000
    private const val KEY_BITS = 256
    private val secureRandom = SecureRandom()

    actual fun deriveBackupKeyBase64(email: String, password: String): String {
        val salt = "mintara-e2ee-v1:${email.trim().lowercase()}".toByteArray(Charsets.UTF_8)
        return Base64.encodeToString(deriveRawKey(password, salt), Base64.NO_WRAP)
    }

    private fun deriveRawKey(passphrase: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERS, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    actual fun encryptWithPassphraseUtf8(plaintext: String, passphrase: String): String {
        require(passphrase.length >= 8) { "Sync passphrase must be at least 8 characters" }
        val salt = ByteArray(16).also(secureRandom::nextBytes)
        val masterKey = deriveRawKey(passphrase, salt)
        val (encKey, macKey) = splitKeys(masterKey)
        val iv = ByteArray(16).also(secureRandom::nextBytes)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(encKey, "AES"), IvParameterSpec(iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val mac = computeMac(macKey, salt, iv, ct)
        return listOf(
            PREFIX_V2,
            Base64.encodeToString(salt, Base64.NO_WRAP),
            Base64.encodeToString(iv, Base64.NO_WRAP),
            Base64.encodeToString(mac, Base64.NO_WRAP),
            Base64.encodeToString(ct, Base64.NO_WRAP),
        ).joinToString(":")
    }

    actual fun decryptWithPassphraseUtf8(envelope: String, passphrase: String, legacyEmail: String?): String {
        if (envelope.startsWith("$PREFIX_V2:")) {
            val parts = envelope.split(':', limit = 5)
            require(parts.size == 5 && parts[0] == PREFIX_V2) { "Unsupported v2 backup envelope format" }
            val salt = Base64.decode(parts[1], Base64.NO_WRAP)
            val iv = Base64.decode(parts[2], Base64.NO_WRAP)
            val expectedMac = Base64.decode(parts[3], Base64.NO_WRAP)
            val ct = Base64.decode(parts[4], Base64.NO_WRAP)
            val masterKey = deriveRawKey(passphrase, salt)
            val (encKey, macKey) = splitKeys(masterKey)
            val actualMac = computeMac(macKey, salt, iv, ct)
            require(MessageDigest.isEqual(actualMac, expectedMac)) {
                "Backup authentication failed (wrong sync passphrase or corrupted data)"
            }
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(encKey, "AES"), IvParameterSpec(iv))
            return cipher.doFinal(ct).toString(Charsets.UTF_8)
        }
        val legacyKey = deriveBackupKeyBase64(legacyEmail.orEmpty(), passphrase)
        return decryptUtf8(envelope, legacyKey)
    }

    actual fun encryptUtf8(plaintext: String, keyBase64: String): String {
        val masterKey = Base64.decode(keyBase64, Base64.NO_WRAP)
        val (encKey, macKey) = splitKeys(masterKey)
        val iv = ByteArray(16).also(secureRandom::nextBytes)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(encKey, "AES"), IvParameterSpec(iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val mac = computeMac(macKey, ByteArray(0), iv, ct)
        return listOf(
            PREFIX_V1,
            Base64.encodeToString(iv, Base64.NO_WRAP),
            Base64.encodeToString(mac, Base64.NO_WRAP),
            Base64.encodeToString(ct, Base64.NO_WRAP),
        ).joinToString(":")
    }

    actual fun decryptUtf8(envelope: String, keyBase64: String): String {
        val parts = envelope.split(':', limit = 4)
        require(parts.size == 4 && parts[0] == PREFIX_V1) { "Unsupported backup envelope format" }
        val masterKey = Base64.decode(keyBase64, Base64.NO_WRAP)
        val (encKey, macKey) = splitKeys(masterKey)
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val expectedMac = Base64.decode(parts[2], Base64.NO_WRAP)
        val ct = Base64.decode(parts[3], Base64.NO_WRAP)
        val actualMac = computeMac(macKey, ByteArray(0), iv, ct)
        require(MessageDigest.isEqual(actualMac, expectedMac)) {
            "Backup authentication failed (wrong password or corrupted data)"
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(encKey, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(ct).toString(Charsets.UTF_8)
    }

    private fun splitKeys(masterKey: ByteArray): Pair<ByteArray, ByteArray> {
        val digest = MessageDigest.getInstance("SHA-512").digest(masterKey)
        return digest.copyOfRange(0, 32) to digest.copyOfRange(32, 64)
    }

    private fun computeMac(macKey: ByteArray, salt: ByteArray, iv: ByteArray, ct: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(macKey, "HmacSHA256"))
        if (salt.isNotEmpty()) mac.update(salt)
        mac.update(iv)
        mac.update(ct)
        return mac.doFinal()
    }
}
