package app.mintara.domain.finance

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.core.money.RoundingMode
import app.mintara.domain.model.Budget
import app.mintara.domain.model.FinancialAccount
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.TransactionKind

data class ReconciledAccountBalance(
    val account: FinancialAccount,
    val currentBalance: Money,
    val transactionCount: Int,
)

data class CurrencyPeriodSummary(
    val currency: CurrencyCode,
    val totalIncome: Money,
    val totalExpenses: Money,
    val netCashFlow: Money,
    val savingsRateBps: Long?, // null when totalIncome == 0
    val excludedTransferCount: Int,
    val excludedPendingCount: Int,
)

data class CategorySpendSummary(
    val categoryId: String?,
    val currency: CurrencyCode,
    val totalSpent: Money,
    val transactionCount: Int,
)

data class BudgetProgress(
    val budget: Budget,
    val spent: Money,
    val remaining: Money,
    val utilizationBps: Long, // 10_000 = 100.00%
    val isAlertThresholdReached: Boolean,
    val isOverspent: Boolean,
    val daysRemaining: Int = 30,
    val dailyAllowance: Money = remaining,
    val cycleIndex: Long = 0L,
)

object LedgerAccountingEngine {

    /**
     * Derives current balance strictly from openingBalance + all non-deleted ledger entries
     * belonging to the account. Never trusts a mutable stored balance.
     */
    fun reconcileAccount(
        account: FinancialAccount,
        transactions: List<LedgerTransaction>,
    ): ReconciledAccountBalance {
        val accountTxs = transactions.filter { it.accountId == account.id }
        var balance = account.openingBalance
        for (tx in accountTxs) {
            require(tx.amount.currency == account.currency) {
                "Currency mismatch on account ${account.id}: account=${account.currency.code}, tx=${tx.amount.currency.code}"
            }
            balance += tx.signedDelta()
        }
        return ReconciledAccountBalance(
            account = account,
            currentBalance = balance,
            transactionCount = accountTxs.size,
        )
    }

    /**
     * Groups reconciled balances strictly by currency — never sums unlike currencies.
     */
    fun totalBalancesByCurrency(
        reconciledAccounts: List<ReconciledAccountBalance>,
    ): Map<CurrencyCode, Money> {
        val grouped = linkedMapOf<CurrencyCode, Money>()
        for (item in reconciledAccounts) {
            if (item.account.isArchived) continue
            val currency = item.account.currency
            val existing = grouped[currency] ?: Money.zero(currency)
            grouped[currency] = existing + item.currentBalance
        }
        return grouped
    }

    /**
     * Computes income vs expense per currency for a date range.
     * Transfers (TRANSFER_OUT / TRANSFER_IN) are ALWAYS excluded so they never inflate totals.
     * Pending transactions are excluded by default and counted transparently.
     */
    fun summarizePeriodByCurrency(
        transactions: List<LedgerTransaction>,
        startUtcInclusive: Long,
        endUtcInclusive: Long,
        includePending: Boolean = false,
    ): Map<CurrencyCode, CurrencyPeriodSummary> {
        val inRange = transactions.filter { it.occurredAtUtc in startUtcInclusive..endUtcInclusive }
        val result = linkedMapOf<CurrencyCode, CurrencyPeriodSummary>()
        for ((currency, txs) in inRange.groupBy { it.amount.currency }) {
            result[currency] = summarizeSingleCurrency(currency, txs, includePending)
        }
        return result
    }

    private fun summarizeSingleCurrency(
        currency: CurrencyCode,
        txs: List<LedgerTransaction>,
        includePending: Boolean,
    ): CurrencyPeriodSummary {
        val (transfers, nonTransfers) = txs.partition {
            it.kind == TransactionKind.TRANSFER_OUT || it.kind == TransactionKind.TRANSFER_IN
        }
        val (pendingExcluded, eligible) = nonTransfers.partition { it.isPending && !includePending }
        var income = Money.zero(currency)
        var expenses = Money.zero(currency)

        for (tx in eligible) {
            when (tx.kind) {
                TransactionKind.INCOME -> income += tx.amount
                TransactionKind.EXPENSE -> expenses += tx.amount
                TransactionKind.REFUND -> expenses -= tx.amount
                TransactionKind.ADJUSTMENT -> {
                    if (tx.amount.isPositive) income += tx.amount else expenses += tx.amount.abs()
                }
                TransactionKind.TRANSFER_OUT, TransactionKind.TRANSFER_IN -> Unit
            }
        }
        if (expenses.isNegative) expenses = Money.zero(currency)
        val net = income - expenses
        val savingsBps = if (income.isPositive) {
            Money.divideWithRounding(net.minorUnits * 10_000L, income.minorUnits, RoundingMode.HALF_EVEN)
        } else {
            null
        }
        return CurrencyPeriodSummary(
            currency = currency,
            totalIncome = income,
            totalExpenses = expenses,
            netCashFlow = net,
            savingsRateBps = savingsBps,
            excludedTransferCount = transfers.size,
            excludedPendingCount = pendingExcluded.size,
        )
    }

    fun spendingByCategory(
        transactions: List<LedgerTransaction>,
        currency: CurrencyCode,
        includePending: Boolean = false,
    ): List<CategorySpendSummary> {
        val filtered = transactions.filter {
            it.amount.currency == currency &&
                (includePending || !it.isPending) &&
                (it.kind == TransactionKind.EXPENSE || it.kind == TransactionKind.REFUND)
        }
        return filtered.groupBy { it.categoryId }.map { (catId, txs) ->
            var spent = Money.zero(currency)
            for (tx in txs) {
                spent = if (tx.kind == TransactionKind.EXPENSE) spent + tx.amount else spent - tx.amount
            }
            CategorySpendSummary(
                categoryId = catId,
                currency = currency,
                totalSpent = if (spent.isNegative) Money.zero(currency) else spent,
                transactionCount = txs.size,
            )
        }.sortedByDescending { it.totalSpent.minorUnits }
    }

    fun evaluateBudget(
        budget: Budget,
        transactionsInPeriod: List<LedgerTransaction>,
        rolloverCarryMinor: Long = 0L,
        nowUtc: Long? = null,
    ): BudgetProgress {
        val msPerDay = 86_400_000L
        val cycleDays = budget.effectiveCycleDays
        val cycleMs = cycleDays.toLong() * msPerDay
        val (windowTxs, daysLeft, cycleIdx) = if (nowUtc != null && budget.anchorUtc > 0L) {
            val anchor = budget.anchorUtc
            val idx = if (nowUtc >= anchor) (nowUtc - anchor) / cycleMs else 0L
            val winStart = anchor + idx * cycleMs
            val winEnd = winStart + cycleMs - 1L
            val remDays = (((winEnd - nowUtc).coerceAtLeast(0L) / msPerDay) + 1L).toInt().coerceIn(1, cycleDays)
            Triple(transactionsInPeriod.filter { it.occurredAtUtc in winStart..winEnd }, remDays, idx)
        } else {
            val fallbackDays = if (nowUtc != null) {
                val dayInCycle = ((nowUtc / msPerDay) % cycleDays.toLong()).toInt()
                (cycleDays - dayInCycle).coerceAtLeast(1)
            } else {
                cycleDays
            }
            Triple(transactionsInPeriod, fallbackDays, 0L)
        }

        val currency = budget.limit.currency
        val effectiveLimit = Money(
            minorUnits = (budget.limit.minorUnits + if (budget.rolloverEnabled) rolloverCarryMinor else 0L)
                .coerceAtLeast(1L),
            currency = currency,
        )
        var spent = Money.zero(currency)
        val matchingTxs = windowTxs.filter { tx ->
            tx.amount.currency == currency &&
                !tx.isPending &&
                (budget.categoryId == null || tx.categoryId == budget.categoryId)
        }
        for (tx in matchingTxs) {
            when (tx.kind) {
                TransactionKind.EXPENSE -> spent += tx.amount
                TransactionKind.REFUND -> spent -= tx.amount
                else -> Unit
            }
        }
        if (spent.isNegative) spent = Money.zero(currency)

        val remaining = effectiveLimit - spent
        val utilizationBps = Money.divideWithRounding(
            spent.minorUnits * 10_000L,
            effectiveLimit.minorUnits,
            RoundingMode.HALF_EVEN,
        )
        val thresholdBps = budget.alertThresholdPct * 100L
        val dailySafe = Money(
            minorUnits = remaining.minorUnits.coerceAtLeast(0L) / daysLeft.coerceAtLeast(1),
            currency = currency,
        )
        return BudgetProgress(
            budget = budget,
            spent = spent,
            remaining = remaining,
            utilizationBps = utilizationBps,
            isAlertThresholdReached = utilizationBps >= thresholdBps,
            isOverspent = spent.minorUnits > effectiveLimit.minorUnits,
            daysRemaining = daysLeft,
            dailyAllowance = dailySafe,
            cycleIndex = cycleIdx,
        )
    }
}
