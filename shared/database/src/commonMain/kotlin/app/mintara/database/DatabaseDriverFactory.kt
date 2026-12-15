package app.mintara.database

import app.cash.sqldelight.db.SqlDriver

interface DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

/**
 * Platform-backed secure key storage for local secrets, session tokens,
 * and local database encryption keys.
 *
 * - Android: Android Keystore (AES-256-GCM wrapping) + app-private non-backed-up file.
 * - iOS: Apple Keychain (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`).
 * - JVM: In-memory store for headless automated tests.
 */
interface SecureKeyStore {
    fun getSecret(alias: String): String?
    fun putSecret(alias: String, value: String)
    fun deleteSecret(alias: String)
}
