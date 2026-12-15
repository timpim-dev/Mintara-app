package app.mintara.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull

class DatabaseMigrationAndIntegrityTest {

    @Test
    fun upgradesSchemaFromV1ToV2WithoutLosingExistingWorkspaceOrAccounts() {
        val props = Properties().apply { put("foreign_keys", "true") }
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, props)

        // 1. Create v1 schema explicitly and populate fixture records
        MintaraDatabase.Schema.migrate(driver, oldVersion = 0, newVersion = 1)
        driver.execute(
            identifier = null,
            sql = """
                INSERT INTO local_workspace(
                    id, display_name, default_currency, theme_mode, accent_palette, created_at_utc, updated_at_utc
                ) VALUES ('ws-1', 'Personal', 'EUR', 'DARK', 'MINT_SAGE', 1700000000000, 1700000000000);
            """.trimIndent(),
            parameters = 0,
        )
        driver.execute(
            identifier = null,
            sql = """
                INSERT INTO account(
                    id, workspace_id, name, type, currency_code, opening_balance_minor,
                    is_archived, sort_order, created_at_utc, updated_at_utc, is_deleted, deleted_at_utc, entity_version
                ) VALUES ('acc-1', 'ws-1', 'Checking', 'BANK', 'EUR', 250000, 0, 0, 1700000000000, 1700000000000, 0, NULL, 1);
            """.trimIndent(),
            parameters = 0,
        )

        // 2. Migrate v1 -> v2
        MintaraDatabase.Schema.migrate(driver, oldVersion = 1, newVersion = 2)

        // 3. Verify all pre-existing data survived intact + new columns have safe defaults
        val db = MintaraDatabase(driver)
        val workspace = db.mintaraQueries.selectWorkspace().executeAsOneOrNull()
        assertNotNull(workspace)
        assertEquals("ws-1", workspace.id)
        assertEquals("EUR", workspace.default_currency)
        assertEquals("DARK", workspace.theme_mode)
        assertEquals(1L, workspace.dynamic_color_enabled)
        assertEquals(0L, workspace.reduced_motion)

        val accounts = db.mintaraQueries.selectActiveAccounts("ws-1").executeAsList()
        assertEquals(1, accounts.size)
        assertEquals(250000L, accounts.first().opening_balance_minor)
    }

    @Test
    fun enforcesExactlyOneBackendConnectionAtSqlLevel() {
        val driver = JvmInMemoryDatabaseDriverFactory().createDriver()
        val db = MintaraDatabase(driver)
        db.mintaraQueries.insertWorkspace(
            id = "ws-1",
            display_name = "Local",
            default_currency = "USD",
            theme_mode = "SYSTEM",
            accent_palette = "MINT_SAGE",
            dynamic_color_enabled = 1L,
            reduced_motion = 0L,
            created_at_utc = 1000L,
            updated_at_utc = 1000L,
        )
        db.mintaraQueries.upsertBackendConnection(
            workspace_id = "ws-1",
            mode = "LOCAL_ONLY",
            base_url = null,
            server_fingerprint = null,
            capabilities_json = null,
            last_sync_at_utc = null,
            status = "IDLE",
            updated_at_utc = 1000L,
        )

        // Attempting to insert a second row with id = 2 must fail the CHECK (id = 1) constraint
        assertFails {
            driver.execute(
                identifier = null,
                sql = """
                    INSERT INTO backend_connection(
                        id, workspace_id, mode, base_url, status, updated_at_utc
                    ) VALUES (2, 'ws-1', 'SELF_HOSTED', 'https://self.example.com', 'IDLE', 1001);
                """.trimIndent(),
                parameters = 0,
            )
        }
    }
}
