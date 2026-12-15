package app.mintara.domain.subscriptions

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import kotlinx.serialization.Serializable

enum class BillingIntervalUnit(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly"),
    SEMIANNUAL("Semiannual"),
    ANNUAL("Annual"),
    CUSTOM_DAYS("Custom days"),
}

enum class SubscriptionStatus(val label: String) {
    ACTIVE("Active"),
    PAUSED("Paused"),
    CANCELLED("Cancelled"),
    TRIAL("Trial"),
    EXPIRED("Expired"),
}

enum class CandidateSourceType {
    CSV_IMPORT,
    BANK_API,
    EMAIL_API,
}

enum class CandidateStatus {
    PENDING,
    CONFIRMED,
    DISMISSED,
}

@Serializable
data class Subscription(
    val id: String,
    val workspaceId: String,
    val name: String,
    val providerName: String,
    val amount: Money,
    val intervalUnit: BillingIntervalUnit,
    val intervalCount: Int = 1,
    val nextBillingDateIso: String,
    val timeZoneId: String = "UTC",
    val accountId: String? = null,
    val categoryId: String? = null,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val cancellationUrl: String? = null,
    val cancellationNotes: String? = null,
    val reminderDaysBefore: Int = 3,
    val notes: String? = null,
) {
    init {
        require(name.isNotBlank()) { "Subscription name must not be blank" }
        require(amount.isPositive) { "Subscription amount must be positive" }
        require(intervalCount > 0) { "intervalCount must be > 0" }
    }
}

@Serializable
data class SubscriptionCandidate(
    val id: String,
    val workspaceId: String,
    val normalizedMerchant: String,
    val estimatedAmount: Money,
    val detectedIntervalDays: Int,
    val confidenceScoreBps: Int,
    val explanation: String,
    val sourceType: CandidateSourceType,
    val supportingTransactionIds: List<String>,
    val status: CandidateStatus = CandidateStatus.PENDING,
    val confirmedSubscriptionId: String? = null,
)

data class SubscriptionCostSummary(
    val currency: CurrencyCode,
    val monthlyEquivalent: Money,
    val annualEquivalent: Money,
    val activeCount: Int,
)
