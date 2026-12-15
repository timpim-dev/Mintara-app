package app.mintara.domain.finance

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.domain.model.AccountType
import app.mintara.domain.model.Budget
import app.mintara.domain.model.FinancialAccount
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.TransactionKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LedgerAccountingAndCsvTest {

    private fun sampleAccount(id: String, currency: CurrencyCode, opening: String) = FinancialAccount(
        id = id,
        workspaceId = "ws-1",
        name = id,
        type = AccountType.BANK,
        currency = currency,
        openingBalance = Money.parse(opening, currency),
        createdAtUtc = 1000L,
        updatedAtUtc = 1000L,
    )

    private fun sampleTx(
        id: String,
        accountId: String,
        kind: TransactionKind,
        amount: String,
        currency: CurrencyCode,
        categoryId: String? = null,
        isPending: Boolean = false,
    ) = LedgerTransaction(
        id = id,
        workspaceId = "ws-1",
        accountId = accountId,
        categoryId = categoryId,
        kind = kind,
        amount = Money.parse(amount, currency),
        occurredAtUtc = 2000L,
        payee = "Merchant",
        isPending = isPending,
        createdAtUtc = 2000L,
        updatedAtUtc = 2000L,
    )

    @Test
    fun reconcilesBalancesAndExcludesTransfersFromIncomeAndExpenses() {
        val checking = sampleAccount("acc-1", CurrencyCode.USD, "1000.00")
        val savings = sampleAccount("acc-2", CurrencyCode.USD, "500.00")
        val txs = listOf(
            sampleTx("t1", "acc-1", TransactionKind.INCOME, "2000.00", CurrencyCode.USD),
            sampleTx("t2", "acc-1", TransactionKind.EXPENSE, "450.50", CurrencyCode.USD, categoryId = "cat-food"),
            sampleTx("t3", "acc-1", TransactionKind.TRANSFER_OUT, "300.00", CurrencyCode.USD),
            sampleTx("t4", "acc-2", TransactionKind.TRANSFER_IN, "300.00", CurrencyCode.USD),
            sampleTx("t5", "acc-1", TransactionKind.EXPENSE, "50.00", CurrencyCode.USD, isPending = true),
        )

        val r1 = LedgerAccountingEngine.reconcileAccount(checking, txs)
        val r2 = LedgerAccountingEngine.reconcileAccount(savings, txs)
        assertEquals("2199.50 USD", r1.currentBalance.formatPlain())
        assertEquals("800.00 USD", r2.currentBalance.formatPlain())

        val summary = LedgerAccountingEngine.summarizePeriodByCurrency(txs, 0L, 10_000L)[CurrencyCode.USD]!!
        assertEquals("2000.00 USD", summary.totalIncome.formatPlain())
        assertEquals("450.50 USD", summary.totalExpenses.formatPlain())
        assertEquals("1549.50 USD", summary.netCashFlow.formatPlain())
        assertEquals(2, summary.excludedTransferCount)
        assertEquals(1, summary.excludedPendingCount)
    }

    @Test
    fun evaluatesBudgetThresholdsOverspendingAndRollover() {
        val budget = Budget(
            id = "b-1",
            workspaceId = "ws-1",
            name = "Groceries",
            categoryId = "cat-food",
            startDateIso = "2026-12-01",
            endDateIso = "2026-12-31",
            limit = Money.parse("500.00", CurrencyCode.EUR),
            rolloverEnabled = true,
            alertThresholdPct = 80,
        )
        val txs = listOf(
            sampleTx("t1", "acc-1", TransactionKind.EXPENSE, "420.00", CurrencyCode.EUR, categoryId = "cat-food"),
            sampleTx("t2", "acc-1", TransactionKind.EXPENSE, "100.00", CurrencyCode.EUR, categoryId = "cat-other"),
        )
        val progress = LedgerAccountingEngine.evaluateBudget(budget, txs, rolloverCarryMinor = 0L)
        assertEquals("420.00 EUR", progress.spent.formatPlain())
        assertEquals("80.00 EUR", progress.remaining.formatPlain())
        assertEquals(8400L, progress.utilizationBps)
        assertTrue(progress.isAlertThresholdReached)
        assertFalse(progress.isOverspent)
    }

    @Test
    fun neutralizesCsvFormulaInjectionAndDetectsDuplicatesOnImport() {
        val maliciousTx = LedgerTransaction(
            id = "t1",
            workspaceId = "ws-1",
            accountId = "acc-1",
            kind = TransactionKind.EXPENSE,
            amount = Money.parse("12.50", CurrencyCode.USD),
            occurredAtUtc = 5000L,
            payee = "=CMD|' /C calc'!A0",
            notes = "+SUM(A1:A2)",
            createdAtUtc = 5000L,
            updatedAtUtc = 5000L,
        )
        val csv = CsvTransactionCodec.export(listOf(maliciousTx))
        assertTrue(csv.contains("'=CMD|' /C calc'!A0"), "Formula payee must be neutralized with leading quote")
        assertTrue(csv.contains("'+SUM(A1:A2)"), "Formula notes must be neutralized with leading quote")

        val importCsv = """
            occurred_at_utc,kind,amount,currency,payee,notes
            5000,EXPENSE,12.50,USD,Coffee Shop,Latte
            5000,EXPENSE,12.50,USD,Coffee Shop,Latte
        """.trimIndent()
        val preview = CsvTransactionCodec.previewImport(importCsv, accountId = "acc-1", existingDedupeHashes = emptySet())
        assertEquals(2, preview.size)
        assertFalse(preview[0].isDuplicate)
        assertTrue(preview[1].isDuplicate)
    }
}
