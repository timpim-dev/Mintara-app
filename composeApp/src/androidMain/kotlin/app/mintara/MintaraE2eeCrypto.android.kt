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
    private const val PREFIX = "e2ee-v1"
    private const val PBKDF2_ITERS = 100_000
    private const val KEY_BITS = 256
    private val secureRandom = SecureRandom()

    actual fun deriveBackupKeyBase64(email: String, password: String): String {
        val salt = "mintara-e2ee-v1:${email.trim().lowercase()}".toByteArray(Charsets.UTF_8)
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERS, KEY_BITS)
        val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.encodeToString(raw, Base64.NO_WRAP)
    }

    actual fun encryptUtf8(plaintext: String, keyBase64: String): String {
        val masterKey = Base64.decode(keyBase64, Base64.NO_WRAP)
        val (encKey, macKey) = splitKeys(masterKey)
        val iv = ByteArray(16).also(secureRandom::nextBytes)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(encKey, "AES"), IvParameterSpec(iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val mac = computeMac(macKey, iv, ct)
        return listOf(
            PREFIX,
            Base64.encodeToString(iv, Base64.NO_WRAP),
            Base64.encodeToString(mac, Base64.NO_WRAP),
            Base64.encodeToString(ct, Base64.NO_WRAP),
        ).joinToString(":")
    }

    actual fun decryptUtf8(envelope: String, keyBase64: String): String {
        val parts = envelope.split(':', limit = 4)
        require(parts.size == 4 && parts[0] == PREFIX) { "Unsupported backup envelope format" }
        val masterKey = Base64.decode(keyBase64, Base64.NO_WRAP)
        val (encKey, macKey) = splitKeys(masterKey)
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val expectedMac = Base64.decode(parts[2], Base64.NO_WRAP)
        val ct = Base64.decode(parts[3], Base64.NO_WRAP)
        val actualMac = computeMac(macKey, iv, ct)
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

    private fun computeMac(macKey: ByteArray, iv: ByteArray, ct: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(macKey, "HmacSHA256"))
        mac.update(iv)
        mac.update(ct)
        return mac.doFinal()
    }
}
