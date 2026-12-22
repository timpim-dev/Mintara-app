package app.mintara

/**
 * Cross-platform zero-knowledge client-side encryption for 100% workspace cloud backups.
 * Uses a client-only Sync Passphrase (never transmitted to the server) with PBKDF2-HMAC-SHA256
 * (100,000 iterations, random 16-byte per-backup salt) + AES-256-CBC + HMAC-SHA256 (Encrypt-then-MAC).
 *
 * Wire formats:
 * - v2 (preferred): e2ee-v2:<salt_b64>:<iv_b64>:<hmac_b64>:<ciphertext_b64>
 * - v1 (legacy decrypt compatibility): e2ee-v1:<iv_b64>:<hmac_b64>:<ciphertext_b64>
 */
expect object MintaraE2eeCrypto {
    fun deriveBackupKeyBase64(email: String, password: String): String
    fun encryptUtf8(plaintext: String, keyBase64: String): String
    fun decryptUtf8(envelope: String, keyBase64: String): String
    fun encryptWithPassphraseUtf8(plaintext: String, passphrase: String): String
    fun decryptWithPassphraseUtf8(envelope: String, passphrase: String, legacyEmail: String? = null): String
}
