package app.mintara.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.util.Properties

class JvmInMemoryDatabaseDriverFactory : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver {
        val properties = Properties().apply { put("foreign_keys", "true") }
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, properties)
        MintaraDatabase.Schema.create(driver)
        return driver
    }
}

class InMemorySecureKeyStore : SecureKeyStore {
    private val map = mutableMapOf<String, String>()
    override fun getSecret(alias: String): String? = map[alias]
    override fun putSecret(alias: String, value: String) {
        map[alias] = value
    }
    override fun deleteSecret(alias: String) {
        map.remove(alias)
    }
}
