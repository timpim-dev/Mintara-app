package app.mintara

/**
 * Cross-platform zero-knowledge client-side encryption for 100% workspace cloud backups.
 * Uses PBKDF2-HMAC-SHA256 (100,000 iterations) + AES-256-CBC + HMAC-SHA256 (Encrypt-then-MAC).
 * Wire format: e2ee-v1:<iv_b64>:<hmac_b64>:<ciphertext_b64>
 */
expect object MintaraE2eeCrypto {
    fun deriveBackupKeyBase64(email: String, password: String): String
    fun encryptUtf8(plaintext: String, keyBase64: String): String
    fun decryptUtf8(envelope: String, keyBase64: String): String
}
