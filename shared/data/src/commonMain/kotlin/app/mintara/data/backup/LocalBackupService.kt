package app.mintara.data.backup

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.database.MintaraDatabase
import app.mintara.domain.model.AccountType
import app.mintara.domain.model.Category
import app.mintara.domain.model.CategoryKind
import app.mintara.domain.model.FinancialAccount
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.LocalWorkspace
import app.mintara.domain.model.TransactionKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MintaraBackupSnapshot(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val exportedAtUtc: Long,
    val encrypted: Boolean = false,
    val warningNotice: String = "Unencrypted local JSON export. Store securely and delete temporary copies.",
    val workspace: LocalWorkspace,
    val accounts: List<FinancialAccount>,
    val categories: List<Category>,
    val transactions: List<LedgerTransaction>,
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}

class LocalBackupService(
    private val database: MintaraDatabase,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    fun exportWorkspaceJson(workspaceId: String, nowUtc: Long): String {
        val wsRow = requireNotNull(database.mintaraQueries.selectWorkspace().executeAsOneOrNull()) {
            "No local workspace found to export"
        }
        require(wsRow.id == workspaceId) { "Workspace ID mismatch during export" }

        val workspace = LocalWorkspace(
            id = wsRow.id,
            displayName = wsRow.display_name,
            defaultCurrency = CurrencyCode(wsRow.default_currency),
            themeMode = wsRow.theme_mode,
            accentPalette = wsRow.accent_palette,
            dynamicColorEnabled = wsRow.dynamic_color_enabled != 0L,
            reducedMotion = wsRow.reduced_motion != 0L,
            createdAtUtc = wsRow.created_at_utc,
            updatedAtUtc = wsRow.updated_at_utc,
        )

        val accounts = database.mintaraQueries.selectAllAccountsForBackup(workspaceId).executeAsList().map {
            val currency = CurrencyCode(it.currency_code)
            FinancialAccount(
                id = it.id,
                workspaceId = it.workspace_id,
                name = it.name,
                type = AccountType.valueOf(it.type),
                currency = currency,
                openingBalance = Money(it.opening_balance_minor, currency),
                isArchived = it.is_archived != 0L,
                sortOrder = it.sort_order.toInt(),
                createdAtUtc = it.created_at_utc,
                updatedAtUtc = it.updated_at_utc,
            )
        }

        val categories = database.mintaraQueries.selectCategories(workspaceId).executeAsList().map {
            Category(
                id = it.id,
                workspaceId = it.workspace_id,
                parentId = it.parent_id,
                name = it.name,
                kind = CategoryKind.valueOf(it.kind),
                iconKey = it.icon_key,
                colorHex = it.color_hex,
                isBuiltin = it.is_builtin != 0L,
            )
        }

        val transactions = database.mintaraQueries.selectTransactionsByWorkspace(workspaceId).executeAsList().map {
            val currency = CurrencyCode(it.currency_code)
            LedgerTransaction(
                id = it.id,
                workspaceId = it.workspace_id,
                accountId = it.account_id,
                categoryId = it.category_id,
                kind = TransactionKind.valueOf(it.kind),
                amount = Money(it.amount_minor, currency),
                occurredAtUtc = it.occurred_at_utc,
                payee = it.payee,
                notes = it.notes,
                tags = emptyList(),
                transferId = it.transfer_id,
                importDedupeHash = it.import_dedupe_hash,
                isPending = it.is_pending != 0L,
                createdAtUtc = it.created_at_utc,
                updatedAtUtc = it.updated_at_utc,
            )
        }

        val snapshot = MintaraBackupSnapshot(
            exportedAtUtc = nowUtc,
            workspace = workspace,
            accounts = accounts,
            categories = categories,
            transactions = transactions,
        )
        return json.encodeToString(snapshot)
    }

    fun parseAndValidateBackup(rawJson: String): MintaraBackupSnapshot {
        val snapshot = json.decodeFromString<MintaraBackupSnapshot>(rawJson)
        require(snapshot.formatVersion == MintaraBackupSnapshot.CURRENT_FORMAT_VERSION) {
            "Unsupported backup format version: ${snapshot.formatVersion}"
        }
        return snapshot
    }
}
