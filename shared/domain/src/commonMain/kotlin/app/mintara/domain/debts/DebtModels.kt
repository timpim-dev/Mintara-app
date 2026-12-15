package app.mintara.domain.debts

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import app.mintara.core.money.RoundingMode
import kotlinx.serialization.Serializable

enum class DebtDirection(val label: String) {
    THEY_OWE_ME("They owe me"),
    I_OWE_THEM("I owe them"),
}

enum class DebtCategory(val label: String) {
    LENT("Money lent"),
    BORROWED("Money borrowed"),
    SHARED_PURCHASE("Shared purchase"),
    REIMBURSEMENT("Reimbursement"),
    PAID_ON_BEHALF("Paid on behalf"),
    PROMISED("Promised repayment"),
}

enum class DebtStatus(val label: String) {
    OPEN("Open"),
    PARTIALLY_SETTLED("Partially settled"),
    SETTLED("Settled"),
    OVERDUE("Overdue"),
    CANCELLED("Cancelled"),
}

enum class AdjustmentMode { FIXED_AMOUNT, PERCENTAGE }
enum class CompoundingMode { SIMPLE, COMPOUND }
enum class DayCountConvention { PERIOD_EXACT, ACT_365, ACT_360 }

enum class RepaymentKind {
    REPAYMENT,
    REFUND_REVERSAL,
    ADJUSTMENT_ACCRUAL,
}

@Serializable
data class DebtRecord(
    val id: String,
    val workspaceId: String,
    val counterpartyName: String,
    val direction: DebtDirection,
    val category: DebtCategory,
    val principal: Money,
    val description: String? = null,
    val dueDateIso: String? = null,
    val status: DebtStatus = DebtStatus.OPEN,
    val notes: String? = null,
) {
    init {
        require(counterpartyName.isNotBlank()) { "Counterparty name must not be blank" }
        require(principal.isPositive) { "Principal must be positive" }
    }
}

@Serializable
data class DebtAdjustmentSchedule(
    val mode: AdjustmentMode,
    val rateOrAmount: DecimalAmount,
    val compounding: CompoundingMode,
    val dayCountConvention: DayCountConvention = DayCountConvention.PERIOD_EXACT,
    val cap: Money? = null,
    val disclosureAcknowledged: Boolean,
) {
    init {
        require(disclosureAcknowledged) {
            "User must acknowledge jurisdiction & consumer-protection disclosure before enabling periodic adjustments"
        }
        require(!rateOrAmount.isNegative) { "Adjustment rate/amount must not be negative" }
    }
}

@Serializable
data class RepaymentEntry(
    val id: String,
    val workspaceId: String,
    val debtId: String,
    val kind: RepaymentKind,
    val principalAllocated: Money,
    val adjustmentAllocated: Money,
    val feeAllocated: Money,
    val occurredAtUtc: Long,
    val confirmedManually: Boolean = true,
    val notes: String? = null,
)

data class DebtBreakdown(
    val debt: DebtRecord,
    val originalPrincipal: Money,
    val principalRepaid: Money,
    val remainingPrincipal: Money,
    val accruedAdjustment: Money,
    val adjustmentRepaid: Money,
    val feesTotal: Money,
    val currentBalance: Money,
    val derivedStatus: DebtStatus,
    val conventionSummary: String,
    val legalDisclosure: String = LEGAL_DISCLOSURE,
) {
    companion object {
        const val LEGAL_DISCLOSURE =
            "Informational arithmetic only. Mintara does not provide legal advice or determine whether " +
                "any fee, gain, or interest rate is lawful or enforceable in your jurisdiction."
    }
}

object DebtRepaymentEngine {

    /**
     * Computes periodic fee/gain accrual over [elapsedPeriods] without mutating original principal.
     * Supports fixed-amount or percentage, simple or compound, explicit cap, and HALF_EVEN rounding.
     */
    fun calculatePeriodicAccrual(
        principal: Money,
        schedule: DebtAdjustmentSchedule,
        elapsedPeriods: Int,
        roundingMode: RoundingMode = RoundingMode.HALF_EVEN,
    ): Money {
        require(elapsedPeriods >= 0) { "elapsedPeriods must be >= 0" }
        if (elapsedPeriods == 0 || schedule.rateOrAmount.isZero) return Money.zero(principal.currency)

        val rawAccruedMinor = when (schedule.mode) {
            AdjustmentMode.FIXED_AMOUNT -> {
                val perPeriod = schedule.rateOrAmount.toMoney(principal.currency, roundingMode)
                perPeriod.minorUnits * elapsedPeriods.toLong()
            }
            AdjustmentMode.PERCENTAGE -> {
                // rateOrAmount is expressed as percentage (e.g., "5.0" means 5% per period)
                val rateFraction = schedule.rateOrAmount.divide(DecimalAmount.ofLong(100L), resultScale = 6, roundingMode)
                when (schedule.compounding) {
                    CompoundingMode.SIMPLE -> {
                        val singlePeriod = DecimalAmount(principal.minorUnits, 0)
                            .multiply(rateFraction, resultScale = 4, roundingMode)
                            .multiply(DecimalAmount.ofLong(elapsedPeriods.toLong()), resultScale = 0, roundingMode)
                        singlePeriod.unscaled
                    }
                    CompoundingMode.COMPOUND -> {
                        var running = DecimalAmount(principal.minorUnits, 0)
                        val multiplier = DecimalAmount.ONE + rateFraction
                        repeat(elapsedPeriods) {
                            running = running.multiply(multiplier, resultScale = 4, roundingMode)
                        }
                        running.rescale(0, roundingMode).unscaled - principal.minorUnits
                    }
                }
            }
        }

        val capped = schedule.cap?.let { capMoney ->
            require(capMoney.currency == principal.currency) { "Cap currency mismatch" }
            rawAccruedMinor.coerceAtMost(capMoney.minorUnits)
        } ?: rawAccruedMinor

        return Money(capped.coerceAtLeast(0L), principal.currency)
    }

    /**
     * Produces a transparent breakdown keeping original principal strictly separated from
     * repayments, reversals, accrued adjustments, and fees.
     */
    fun computeBreakdown(
        debt: DebtRecord,
        entries: List<RepaymentEntry>,
        schedule: DebtAdjustmentSchedule? = null,
        elapsedPeriods: Int = 0,
    ): DebtBreakdown {
        val currency = debt.principal.currency
        val totals = aggregateEntries(currency, entries.filter { it.debtId == debt.id })
        val scheduledAccrual = schedule?.let { calculatePeriodicAccrual(debt.principal, it, elapsedPeriods) }
            ?: Money.zero(currency)
        val totalAccrued = totals.manualAccrual + scheduledAccrual
        val remainingPrincipal = clampFloorZero(debt.principal - totals.principalRepaid)
        val remainingAdjustment = clampFloorZero(totalAccrued - totals.adjustmentRepaid)
        val currentBalance = remainingPrincipal + remainingAdjustment + totals.fees

        val derivedStatus = deriveStatus(debt.status, currentBalance, totals.principalRepaid, totals.adjustmentRepaid)
        val convention = schedule?.let {
            "${it.mode.name} (${it.compounding.name}, ${it.dayCountConvention.name}, HALF_EVEN)"
        } ?: "Principal only (no periodic adjustment)"

        return DebtBreakdown(
            debt = debt,
            originalPrincipal = debt.principal,
            principalRepaid = totals.principalRepaid,
            remainingPrincipal = remainingPrincipal,
            accruedAdjustment = totalAccrued,
            adjustmentRepaid = totals.adjustmentRepaid,
            feesTotal = totals.fees,
            currentBalance = currentBalance,
            derivedStatus = derivedStatus,
            conventionSummary = convention,
        )
    }

    private data class EntryTotals(
        val principalRepaid: Money,
        val adjustmentRepaid: Money,
        val manualAccrual: Money,
        val fees: Money,
    )

    private fun aggregateEntries(currency: CurrencyCode, entries: List<RepaymentEntry>): EntryTotals {
        var principalRepaid = Money.zero(currency)
        var adjustmentRepaid = Money.zero(currency)
        var manualAccrual = Money.zero(currency)
        var fees = Money.zero(currency)
        for (entry in entries) {
            when (entry.kind) {
                RepaymentKind.REPAYMENT -> {
                    principalRepaid += entry.principalAllocated
                    adjustmentRepaid += entry.adjustmentAllocated
                    fees += entry.feeAllocated
                }
                RepaymentKind.REFUND_REVERSAL -> {
                    principalRepaid -= entry.principalAllocated
                    adjustmentRepaid -= entry.adjustmentAllocated
                }
                RepaymentKind.ADJUSTMENT_ACCRUAL -> {
                    manualAccrual += entry.adjustmentAllocated
                    fees += entry.feeAllocated
                }
            }
        }
        return EntryTotals(
            principalRepaid = clampFloorZero(principalRepaid),
            adjustmentRepaid = clampFloorZero(adjustmentRepaid),
            manualAccrual = manualAccrual,
            fees = fees,
        )
    }

    private fun clampFloorZero(value: Money): Money =
        if (value.isNegative) Money.zero(value.currency) else value

    private fun deriveStatus(
        stored: DebtStatus,
        balance: Money,
        principalRepaid: Money,
        adjustmentRepaid: Money,
    ): DebtStatus = when {
        stored == DebtStatus.CANCELLED -> DebtStatus.CANCELLED
        balance.isZero -> DebtStatus.SETTLED
        principalRepaid.isPositive || adjustmentRepaid.isPositive -> DebtStatus.PARTIALLY_SETTLED
        else -> stored
    }

    fun summarizeOpenByCurrency(
        debts: List<DebtRecord>,
        entries: List<RepaymentEntry>,
        direction: DebtDirection,
    ): Map<CurrencyCode, Money> {
        val result = linkedMapOf<CurrencyCode, Money>()
        for (debt in debts.filter { it.direction == direction && it.status != DebtStatus.CANCELLED }) {
            val breakdown = computeBreakdown(debt, entries)
            val currency = debt.principal.currency
            result[currency] = (result[currency] ?: Money.zero(currency)) + breakdown.currentBalance
        }
        return result
    }
}
