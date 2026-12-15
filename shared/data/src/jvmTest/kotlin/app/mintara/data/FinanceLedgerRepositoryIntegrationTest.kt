package app.mintara.data

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.data.repository.SqlDelightFinanceLedgerRepository
import app.mintara.data.repository.SqlDelightWorkspaceRepository
import app.mintara.database.JvmInMemoryDatabaseDriverFactory
import app.mintara.database.MintaraDatabase
import app.mintara.domain.finance.CsvTransactionCodec
import app.mintara.domain.finance.LedgerAccountingEngine
import app.mintara.domain.model.AccountType
import app.mintara.domain.model.CategoryKind
import app.mintara.domain.model.TransactionKind
import app.mintara.domain.repository.NewTransactionRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class FinanceLedgerRepositoryIntegrationTest {

    @Test
    fun atomicTransferReconcilesBalancesWithoutInflatingIncomeOrExpenses() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val repo = SqlDelightFinanceLedgerRepository(db)

        val checking = repo.createAccount(
            workspaceId = ws.id,
            name = "Checking",
            type = AccountType.BANK,
            currency = CurrencyCode.USD,
            openingBalance = Money.parse("1000.00", CurrencyCode.USD),
            nowUtc = 1000L,
        )
        val savings = repo.createAccount(
            workspaceId = ws.id,
            name = "Savings",
            type = AccountType.SAVINGS,
            currency = CurrencyCode.USD,
            openingBalance = Money.parse("250.00", CurrencyCode.USD),
            nowUtc = 1000L,
        )

        repo.recordTransfer(
            workspaceId = ws.id,
            fromAccountId = checking.id,
            toAccountId = savings.id,
            fromAmount = Money.parse("200.00", CurrencyCode.USD),
            toAmount = Money.parse("200.00", CurrencyCode.USD),
            exchangeRateDecimal = null,
            occurredAtUtc = 2000L,
            notes = "Monthly save",
            nowUtc = 2000L,
        )

        val txs = repo.observeTransactions(ws.id).first()
        assertEquals(2, txs.size)
        assertEquals("800.00 USD", LedgerAccountingEngine.reconcileAccount(checking, txs).currentBalance.formatPlain())
        assertEquals("450.00 USD", LedgerAccountingEngine.reconcileAccount(savings, txs).currentBalance.formatPlain())

        val summary = LedgerAccountingEngine.summarizePeriodByCurrency(txs, 0L, 5000L)[CurrencyCode.USD]!!
        assertEquals("0.00 USD", summary.totalIncome.formatPlain())
        assertEquals("0.00 USD", summary.totalExpenses.formatPlain())
        assertEquals(2, summary.excludedTransferCount)
    }

    @Test
    fun categoryMergeReassignsTransactionsAndCsvImportDeduplicates() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val repo = SqlDelightFinanceLedgerRepository(db)

        val acc = repo.createAccount(
            workspaceId = ws.id,
            name = "Cash",
            type = AccountType.CASH,
            currency = CurrencyCode.EUR,
            openingBalance = Money.zero(CurrencyCode.EUR),
            nowUtc = 1000L,
        )
        val catA = repo.createCategory(ws.id, "Coffee", CategoryKind.EXPENSE, nowUtc = 1000L)
        val catB = repo.createCategory(ws.id, "Food & Drink", CategoryKind.EXPENSE, nowUtc = 1000L)

        repo.recordTransaction(
            NewTransactionRequest(
                workspaceId = ws.id,
                accountId = acc.id,
                categoryId = catA.id,
                kind = TransactionKind.EXPENSE,
                amount = Money.parse("4.50", CurrencyCode.EUR),
                occurredAtUtc = 3000L,
                payee = "Cafe",
                notes = null,
                nowUtc = 3000L,
            ),
        )
        repo.mergeCategory(ws.id, sourceCategoryId = catA.id, targetCategoryId = catB.id, nowUtc = 4000L)

        val txsAfterMerge = repo.observeTransactions(ws.id).first()
        assertEquals(catB.id, txsAfterMerge.first().categoryId)

        val csv = """
            occurred_at_utc,kind,amount,currency,payee,notes
            5000,EXPENSE,19.99,EUR,Bookshop,Kotlin Book
            5000,EXPENSE,19.99,EUR,Bookshop,Kotlin Book
        """.trimIndent()
        val preview = CsvTransactionCodec.previewImport(csv, acc.id, emptySet())
        val firstImportCount = repo.commitCsvImport(ws.id, acc.id, preview, nowUtc = 6000L)
        val secondImportCount = repo.commitCsvImport(ws.id, acc.id, preview, nowUtc = 7000L)
        assertEquals(1, firstImportCount)
        assertEquals(0, secondImportCount)
    }

    @Test
    fun updateAndDeleteAccountPersistsChangesAndSoftDeletes() = runTest {
        val db = MintaraDatabase(JvmInMemoryDatabaseDriverFactory().createDriver())
        val ws = SqlDelightWorkspaceRepository(db).getOrCreateDefaultWorkspace(1000L)
        val repo = SqlDelightFinanceLedgerRepository(db)

        val account = repo.createAccount(
            workspaceId = ws.id,
            name = "Old Checking",
            type = AccountType.BANK,
            currency = CurrencyCode.USD,
            openingBalance = Money.parse("100.00", CurrencyCode.USD),
            nowUtc = 1000L,
        )

        repo.updateAccount(
            workspaceId = ws.id,
            accountId = account.id,
            name = "Main Checking",
            type = AccountType.SAVINGS,
            openingBalance = Money.parse("250.50", CurrencyCode.USD),
            nowUtc = 2000L,
        )

        val updated = repo.observeAccounts(ws.id).first().single()
        assertEquals("Main Checking", updated.name)
        assertEquals(AccountType.SAVINGS, updated.type)
        assertEquals("250.50 USD", updated.openingBalance.formatPlain())

        repo.deleteAccount(ws.id, account.id, nowUtc = 3000L)
        assertEquals(0, repo.observeAccounts(ws.id).first().size)
    }
}
