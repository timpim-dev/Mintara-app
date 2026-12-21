package app.mintara

import app.mintara.data.repository.SqlDelightBackendConnectionRepository
import app.mintara.data.repository.SqlDelightCommissionRepository
import app.mintara.data.repository.SqlDelightDebtRepository
import app.mintara.data.repository.SqlDelightFinanceLedgerRepository
import app.mintara.data.repository.SqlDelightPrintEstimatorRepository
import app.mintara.data.repository.SqlDelightSubscriptionRepository
import app.mintara.data.repository.SqlDelightTradeRepository
import app.mintara.data.repository.SqlDelightWorkspaceRepository
import app.mintara.database.DatabaseDriverFactory
import app.mintara.database.MintaraDatabase
import app.mintara.database.SecureKeyStore
import app.mintara.domain.repository.BackendConnectionRepository
import app.mintara.domain.repository.CommissionRepository
import app.mintara.domain.repository.DebtRepository
import app.mintara.domain.repository.FinanceLedgerRepository
import app.mintara.domain.repository.PrintEstimatorRepository
import app.mintara.domain.repository.SubscriptionRepository
import app.mintara.domain.repository.TradeRepository
import app.mintara.domain.repository.WorkspaceRepository

class MintaraDependencies(
    driverFactory: DatabaseDriverFactory,
    val keyStore: SecureKeyStore? = null,
) {
    val database: MintaraDatabase = MintaraDatabase(driverFactory.createDriver())
    val cloudSessionStore: LocalCloudSessionStore = LocalCloudSessionStore(database, keyStore)
    val workspaceRepository: WorkspaceRepository = SqlDelightWorkspaceRepository(database)
    val backendRepository: BackendConnectionRepository = SqlDelightBackendConnectionRepository(database)
    val financeRepository: FinanceLedgerRepository = SqlDelightFinanceLedgerRepository(database)
    val subscriptionRepository: SubscriptionRepository = SqlDelightSubscriptionRepository(database)
    val commissionRepository: CommissionRepository = SqlDelightCommissionRepository(database)
    val debtRepository: DebtRepository = SqlDelightDebtRepository(database)
    val printEstimatorRepository: PrintEstimatorRepository = SqlDelightPrintEstimatorRepository(database)
    val tradeRepository: TradeRepository = SqlDelightTradeRepository(database)
}
