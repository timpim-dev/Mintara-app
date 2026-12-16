package app.mintara.domain.model

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import kotlinx.serialization.Serializable

@Serializable
data class LocalWorkspace(
    val id: String,
    val displayName: String,
    val defaultCurrency: CurrencyCode,
    val themeMode: String,
    val accentPalette: String,
    val dynamicColorEnabled: Boolean,
    val reducedMotion: Boolean,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

enum class BackendMode {
    LOCAL_ONLY,
    MINTARA_CLOUD,
    SELF_HOSTED,
}

@Serializable
data class BackendConnection(
    val workspaceId: String,
    val mode: BackendMode,
    val baseUrl: String?,
    val serverFingerprint: String?,
    val lastSyncAtUtc: Long?,
    val status: String,
    val updatedAtUtc: Long,
) {
    init {
        when (mode) {
            BackendMode.LOCAL_ONLY -> require(baseUrl == null) {
                "LOCAL_ONLY mode must not have a remote baseUrl"
            }
            BackendMode.MINTARA_CLOUD, BackendMode.SELF_HOSTED -> require(
                !baseUrl.isNullOrBlank() && baseUrl.startsWith("https://"),
            ) {
                "Remote backend URL must use HTTPS: '$baseUrl'"
            }
        }
    }
}

enum class AccountType { CASH, BANK, SAVINGS, CUSTOM }

@Serializable
data class FinancialAccount(
    val id: String,
    val workspaceId: String,
    val name: String,
    val type: AccountType,
    val currency: CurrencyCode,
    val openingBalance: Money,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

enum class CategoryKind { INCOME, EXPENSE, BOTH }

@Serializable
data class Category(
    val id: String,
    val workspaceId: String,
    val parentId: String? = null,
    val name: String,
    val kind: CategoryKind,
    val iconKey: String = "tag",
    val colorHex: String? = null,
    val isBuiltin: Boolean = false,
)

enum class TransactionKind {
    INCOME,
    EXPENSE,
    TRANSFER_OUT,
    TRANSFER_IN,
    REFUND,
    ADJUSTMENT,
}

@Serializable
data class LedgerTransaction(
    val id: String,
    val workspaceId: String,
    val accountId: String,
    val categoryId: String? = null,
    val kind: TransactionKind,
    val amount: Money,
    val occurredAtUtc: Long,
    val payee: String? = null,
    val notes: String? = null,
    val tags: List<String> = emptyList(),
    val transferId: String? = null,
    val importDedupeHash: String? = null,
    val isPending: Boolean = false,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
) {
    init {
        require(amount.isPositive) { "Transaction amount must be strictly positive; direction is set by kind" }
    }

    /** Signed impact of this entry on its account balance. */
    fun signedDelta(): Money = when (kind) {
        TransactionKind.INCOME, TransactionKind.TRANSFER_IN, TransactionKind.REFUND -> amount
        TransactionKind.EXPENSE, TransactionKind.TRANSFER_OUT -> -amount
        TransactionKind.ADJUSTMENT -> amount
    }
}

@Serializable
data class Budget(
    val id: String,
    val workspaceId: String,
    val name: String,
    val categoryId: String? = null,
    val periodType: String = "MONTHLY",
    val startDateIso: String,
    val endDateIso: String,
    val limit: Money,
    val rolloverEnabled: Boolean = false,
    val alertThresholdPct: Int = 80,
    val isTemplate: Boolean = false,
    val recurrenceDays: Int = 30,
    val anchorUtc: Long = 0L,
) {
    val effectiveCycleDays: Int
        get() = if (periodType == "MONTHLY") 30 else recurrenceDays.coerceAtLeast(1)

    val cadenceLabel: String
        get() = when {
            periodType == "MONTHLY" -> "Monthly"
            recurrenceDays == 7 -> "Weekly"
            else -> "Every $effectiveCycleDays days"
        }
}

enum class IncomeRecurrenceMode(val label: String, val defaultDays: Int) {
    WEEKLY("Weekly", 7),
    MONTHLY("Monthly", 30),
    CUSTOM_DAYS("Every X Days", 14),
}

@Serializable
data class ScheduledIncome(
    val id: String,
    val workspaceId: String,
    val accountId: String,
    val title: String,
    val sourceName: String,
    val amount: Money,
    val recurrenceMode: IncomeRecurrenceMode,
    val intervalDays: Int = 30,
    val nextCreditAtUtc: Long,
    val autoDeposit: Boolean = true,
    val isActive: Boolean = true,
) {
    val effectiveIntervalDays: Int
        get() = when (recurrenceMode) {
            IncomeRecurrenceMode.WEEKLY -> 7
            IncomeRecurrenceMode.MONTHLY -> 30
            IncomeRecurrenceMode.CUSTOM_DAYS -> intervalDays.coerceAtLeast(1)
        }

    val cadenceLabel: String
        get() = when (recurrenceMode) {
            IncomeRecurrenceMode.WEEKLY -> "Weekly"
            IncomeRecurrenceMode.MONTHLY -> "Monthly"
            IncomeRecurrenceMode.CUSTOM_DAYS -> "Every $effectiveIntervalDays days"
        }
}
