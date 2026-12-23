@file:Suppress("MaxLineLength", "CyclomaticComplexMethod")

package app.mintara

import app.mintara.core.time.MintaraClock
import app.mintara.database.MintaraDatabase
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupAccountDto(
    val id: String,
    val name: String,
    val type: String,
    val currencyCode: String,
    val openingBalanceMinor: Long,
    val isArchived: Long,
    val sortOrder: Long,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupCategoryDto(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val kind: String,
    val iconKey: String,
    val colorHex: String? = null,
    val isBuiltin: Long,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupTransactionDto(
    val id: String,
    val accountId: String,
    val categoryId: String? = null,
    val kind: String,
    val amountMinor: Long,
    val currencyCode: String,
    val occurredAtUtc: Long,
    val payee: String? = null,
    val notes: String? = null,
    val tagsJson: String,
    val receiptFileId: String? = null,
    val transferId: String? = null,
    val importDedupeHash: String? = null,
    val isPending: Long,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupBudgetDto(
    val id: String,
    val name: String,
    val categoryId: String? = null,
    val periodType: String,
    val startDateIso: String? = null,
    val endDateIso: String? = null,
    val limitMinor: Long,
    val currencyCode: String,
    val rolloverEnabled: Long,
    val alertThresholdPct: Long,
    val isTemplate: Long,
    val recurrenceDays: Long,
    val anchorUtc: Long,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupScheduledIncomeDto(
    val id: String,
    val accountId: String,
    val title: String,
    val sourceName: String,
    val amountMinor: Long,
    val currencyCode: String,
    val recurrenceMode: String,
    val intervalDays: Long,
    val nextCreditAtUtc: Long,
    val autoDeposit: Long,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupSubscriptionDto(
    val id: String,
    val name: String,
    val providerName: String,
    val amountMinor: Long,
    val currencyCode: String,
    val intervalUnit: String,
    val intervalCount: Long,
    val nextBillingDateIso: String,
    val timeZoneId: String,
    val accountId: String? = null,
    val categoryId: String? = null,
    val status: String,
    val cancellationUrl: String? = null,
    val cancellationNotes: String? = null,
    val reminderDaysBefore: Long,
    val notes: String? = null,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupCommissionDto(
    val id: String,
    val clientId: String? = null,
    val clientName: String,
    val clientContact: String? = null,
    val title: String,
    val description: String? = null,
    val commissionType: String,
    val status: String,
    val currencyCode: String,
    val quotedPriceMinor: Long,
    val acceptedPriceMinor: Long? = null,
    val depositRequestedMinor: Long,
    val dueDateIso: String? = null,
    val internalNotes: String? = null,
    val clientVisibleNotes: String? = null,
    val linkedEstimateId: String? = null,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupCommissionMessageDto(
    val id: String,
    val commissionId: String,
    val senderRole: String,
    val body: String,
    val sentAtUtc: Long,
)

@Serializable
data class BackupCommissionPaymentDto(
    val id: String,
    val commissionId: String,
    val paymentKind: String,
    val amountMinor: Long,
    val currencyCode: String,
    val paidAtUtc: Long,
    val linkedTransactionId: String? = null,
    val notes: String? = null,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupLocalLinkDto(
    val id: String,
    val token: String,
    val title: String,
    val allowedTypes: String,
    val createdAtUtc: Long,
)

@Serializable
data class BackupDebtDto(
    val id: String,
    val counterpartyName: String,
    val direction: String,
    val category: String,
    val principalMinor: Long,
    val currencyCode: String,
    val description: String? = null,
    val dueDateIso: String? = null,
    val status: String,
    val notes: String? = null,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupRepaymentDto(
    val id: String,
    val debtId: String,
    val kind: String,
    val principalAllocatedMinor: Long,
    val adjustmentAllocatedMinor: Long,
    val feeAllocatedMinor: Long,
    val currencyCode: String,
    val occurredAtUtc: Long,
    val confirmedManually: Long,
    val notes: String? = null,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupDebtScheduleDto(
    val id: String,
    val debtId: String,
    val mode: String,
    val rateOrAmountDecimal: String,
    val intervalUnit: String,
    val intervalCount: Long,
    val compounding: String,
    val dayCountConvention: String,
    val capMinor: Long? = null,
    val startDateIso: String,
    val disclosureAcknowledgedAtUtc: Long? = null,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupFilamentDto(
    val id: String,
    val materialType: String,
    val brand: String,
    val productName: String,
    val colorName: String? = null,
    val spoolWeightGramsDecimal: String,
    val spoolPriceMinor: Long,
    val currencyCode: String,
    val region: String? = null,
    val isFavorite: Long,
    val isCustom: Long,
    val sourceName: String? = null,
    val sourceUrl: String? = null,
    val sourceUpdatedAtUtc: Long? = null,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupPrinterDto(
    val id: String,
    val name: String,
    val powerWattsDecimal: String,
    val electricityPricePerKwhDecimal: String,
    val currencyCode: String,
    val wearCostPerHourMinor: Long,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupPrintEstimateDto(
    val id: String,
    val title: String,
    val currencyCode: String,
    val estimatedGramsDecimal: String,
    val wasteGramsDecimal: String,
    val printDurationMinutes: Long,
    val failureModel: String,
    val failureRateBps: Long,
    val pricingMode: String,
    val targetRateBps: Long,
    val totalCostMinor: Long,
    val suggestedPriceMinor: Long,
    val expectedProfitMinor: Long,
    val profitMarginBps: Long,
    val assumptionsText: String,
    val isPreset: Long,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class BackupTradeDto(
    val id: String,
    val title: String,
    val currencyCode: String,
    val additionalCashOfferedMinor: Long,
    val additionalCashReceivedMinor: Long,
    val fairnessToleranceBps: Long,
    val totalOfferedMinor: Long,
    val totalReceivedMinor: Long,
    val differenceMinor: Long,
    val ratioBps: Long,
    val verdict: String,
    val uncertaintyNotes: String,
    val notes: String? = null,
    val createdAtUtc: Long,
    val updatedAtUtc: Long,
)

@Serializable
data class WorkspaceBackupSnapshot(
    val schemaVersion: Int = 1,
    val exportedAtUtc: Long,
    val appLanguage: String = AppLanguage.AUTO.name,
    val crashReportsEnabled: Boolean = false,
    val continentCode: String = MintaraContinent.UNSPECIFIED.code,
    val accounts: List<BackupAccountDto> = emptyList(),
    val categories: List<BackupCategoryDto> = emptyList(),
    val transactions: List<BackupTransactionDto> = emptyList(),
    val budgets: List<BackupBudgetDto> = emptyList(),
    val scheduledIncomes: List<BackupScheduledIncomeDto> = emptyList(),
    val subscriptions: List<BackupSubscriptionDto> = emptyList(),
    val commissions: List<BackupCommissionDto> = emptyList(),
    val commissionMessages: List<BackupCommissionMessageDto> = emptyList(),
    val commissionPayments: List<BackupCommissionPaymentDto> = emptyList(),
    val localLinks: List<BackupLocalLinkDto> = emptyList(),
    val debts: List<BackupDebtDto> = emptyList(),
    val repayments: List<BackupRepaymentDto> = emptyList(),
    val debtSchedules: List<BackupDebtScheduleDto> = emptyList(),
    val filaments: List<BackupFilamentDto> = emptyList(),
    val printers: List<BackupPrinterDto> = emptyList(),
    val printEstimates: List<BackupPrintEstimateDto> = emptyList(),
    val trades: List<BackupTradeDto> = emptyList(),
)

@Serializable
private data class RemoteBackupEnvelopeDto(
    val tenantId: String = "",
    val schemaVersion: Int = 1,
    val ciphertext: String,
    val sizeBytes: Long = 0L,
    val updatedAtUtc: Long = 0L,
)

@Serializable
private data class BackupRemoteError(
    val error: String = "",
)

@Serializable
private data class RemoteBackupUploadResponse(
    val sizeBytes: String = "0",
    val updatedAtUtc: String = "0",
    val storageUsedBytes: String = "0",
)

internal object WorkspaceBackupCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Suppress("LongMethod")
    fun exportJson(db: MintaraDatabase, workspaceId: String): String {
        val m = db.mintaraQueries
        val s = db.subscriptionsQueries
        val c = db.commissionsQueries
        val d = db.debtsQueries
        val p = db.printEstimatorQueries
        val t = db.tradesQueries

        val commissions = c.selectCommissions(workspaceId).executeAsList()
        val messages = commissions.flatMap { comm ->
            c.selectCommissionMessages(workspaceId, comm.id).executeAsList()
        }
        val snapshot = WorkspaceBackupSnapshot(
            exportedAtUtc = MintaraClock.nowEpochMillis(),
            appLanguage = AuthSessionUiMemory.appLanguage.name,
            crashReportsEnabled = AuthSessionUiMemory.crashReportsEnabled,
            continentCode = AuthSessionUiMemory.userContinent.code,
            accounts = m.selectAllAccountsForBackup(workspaceId).executeAsList().map {
                BackupAccountDto(it.id, it.name, it.type, it.currency_code, it.opening_balance_minor, it.is_archived, it.sort_order, it.created_at_utc, it.updated_at_utc)
            },
            categories = m.selectCategories(workspaceId).executeAsList().map {
                BackupCategoryDto(it.id, it.parent_id, it.name, it.kind, it.icon_key, it.color_hex, it.is_builtin, it.created_at_utc, it.updated_at_utc)
            },
            transactions = m.selectTransactionsByWorkspace(workspaceId).executeAsList().map {
                BackupTransactionDto(it.id, it.account_id, it.category_id, it.kind, it.amount_minor, it.currency_code, it.occurred_at_utc, it.payee, it.notes, it.tags_json, it.receipt_file_id, it.transfer_id, it.import_dedupe_hash, it.is_pending, it.created_at_utc, it.updated_at_utc)
            },
            budgets = m.selectBudgets(workspaceId).executeAsList().map {
                BackupBudgetDto(it.id, it.name, it.category_id, it.period_type, it.start_date_iso, it.end_date_iso, it.limit_minor, it.currency_code, it.rollover_enabled, it.alert_threshold_pct, it.is_template, it.recurrence_days, it.anchor_utc, it.created_at_utc, it.updated_at_utc)
            },
            scheduledIncomes = m.selectScheduledIncomes(workspaceId).executeAsList().map {
                BackupScheduledIncomeDto(it.id, it.account_id, it.title, it.source_name, it.amount_minor, it.currency_code, it.recurrence_mode, it.interval_days, it.next_credit_at_utc, it.auto_deposit, it.created_at_utc, it.updated_at_utc)
            },
            subscriptions = s.selectSubscriptions(workspaceId).executeAsList().map {
                BackupSubscriptionDto(it.id, it.name, it.provider_name, it.amount_minor, it.currency_code, it.interval_unit, it.interval_count, it.next_billing_date_iso, it.time_zone_id, it.account_id, it.category_id, it.status, it.cancellation_url, it.cancellation_notes, it.reminder_days_before, it.notes, it.created_at_utc, it.updated_at_utc)
            },
            commissions = commissions.map {
                BackupCommissionDto(it.id, it.client_id, it.client_name, it.client_contact, it.title, it.description, it.commission_type, it.status, it.currency_code, it.quoted_price_minor, it.accepted_price_minor, it.deposit_requested_minor, it.due_date_iso, it.internal_notes, it.client_visible_notes, it.linked_estimate_id, it.created_at_utc, it.updated_at_utc)
            },
            commissionMessages = messages.map {
                BackupCommissionMessageDto(it.id, it.commission_id, it.sender_role, it.body, it.sent_at_utc)
            },
            commissionPayments = c.selectCommissionPayments(workspaceId).executeAsList().map {
                BackupCommissionPaymentDto(it.id, it.commission_id, it.payment_kind, it.amount_minor, it.currency_code, it.paid_at_utc, it.linked_transaction_id, it.notes, it.created_at_utc, it.updated_at_utc)
            },
            localLinks = c.selectLocalCommissionLinks(workspaceId).executeAsList().map {
                BackupLocalLinkDto(it.id, it.token, it.title, it.allowed_types, it.created_at_utc)
            },
            debts = d.selectDebts(workspaceId).executeAsList().map {
                BackupDebtDto(it.id, it.counterparty_name, it.direction, it.category, it.principal_minor, it.currency_code, it.description, it.due_date_iso, it.status, it.notes, it.created_at_utc, it.updated_at_utc)
            },
            repayments = d.selectRepayments(workspaceId).executeAsList().map {
                BackupRepaymentDto(it.id, it.debt_id, it.kind, it.principal_allocated_minor, it.adjustment_allocated_minor, it.fee_allocated_minor, it.currency_code, it.occurred_at_utc, it.confirmed_manually, it.notes, it.created_at_utc, it.updated_at_utc)
            },
            debtSchedules = d.selectAdjustmentSchedules(workspaceId).executeAsList().map {
                BackupDebtScheduleDto(it.id, it.debt_id, it.mode, it.rate_or_amount_decimal, it.interval_unit, it.interval_count, it.compounding, it.day_count_convention, it.cap_minor, it.start_date_iso, it.disclosure_acknowledged_at_utc, it.created_at_utc, it.updated_at_utc)
            },
            filaments = p.selectFilaments(workspaceId).executeAsList().map {
                BackupFilamentDto(it.id, it.material_type, it.brand, it.product_name, it.color_name, it.spool_weight_grams_decimal, it.spool_price_minor, it.currency_code, it.region, it.is_favorite, it.is_custom, it.source_name, it.source_url, it.source_updated_at_utc, it.created_at_utc, it.updated_at_utc)
            },
            printers = p.selectPrinterProfiles(workspaceId).executeAsList().map {
                BackupPrinterDto(it.id, it.name, it.power_watts_decimal, it.electricity_price_per_kwh_decimal, it.currency_code, it.wear_cost_per_hour_minor, it.created_at_utc, it.updated_at_utc)
            },
            printEstimates = p.selectPrintEstimates(workspaceId).executeAsList().map {
                BackupPrintEstimateDto(it.id, it.title, it.currency_code, it.estimated_grams_decimal, it.waste_grams_decimal, it.print_duration_minutes, it.failure_model, it.failure_rate_bps, it.pricing_mode, it.target_rate_bps, it.total_cost_minor, it.suggested_price_minor, it.expected_profit_minor, it.profit_margin_bps, it.assumptions_text, it.is_preset, it.created_at_utc, it.updated_at_utc)
            },
            trades = t.selectTrades(workspaceId).executeAsList().map {
                BackupTradeDto(it.id, it.title, it.currency_code, it.additional_cash_offered_minor, it.additional_cash_received_minor, it.fairness_tolerance_bps, it.total_offered_minor, it.total_received_minor, it.difference_minor, it.ratio_bps, it.verdict, it.uncertainty_notes, it.notes, it.created_at_utc, it.updated_at_utc)
            },
        )
        return json.encodeToString(snapshot)
    }

    @Suppress("LongMethod")
    fun importJson(deps: MintaraDependencies, workspaceId: String, rawJson: String): Int {
        val snap = json.decodeFromString<WorkspaceBackupSnapshot>(rawJson)
        val db = deps.database
        val m = db.mintaraQueries
        val s = db.subscriptionsQueries
        val c = db.commissionsQueries
        val d = db.debtsQueries
        val p = db.printEstimatorQueries
        val t = db.tradesQueries
        var imported = 0
        db.transaction {
            snap.accounts.forEach { a ->
                if (runCatching { m.insertAccount(a.id, workspaceId, a.name, a.type, a.currencyCode, a.openingBalanceMinor, a.isArchived, a.sortOrder, a.createdAtUtc, a.updatedAtUtc) }.isSuccess) imported++
            }
            snap.categories.forEach { cat ->
                runCatching { m.insertCategory(cat.id, workspaceId, cat.parentId, cat.name, cat.kind, cat.iconKey, cat.colorHex.orEmpty(), cat.isBuiltin, cat.createdAtUtc, cat.updatedAtUtc) }
            }
            snap.transactions.forEach { tx ->
                if (runCatching { m.insertTransaction(tx.id, workspaceId, tx.accountId, tx.categoryId, tx.kind, tx.amountMinor, tx.currencyCode, tx.occurredAtUtc, tx.payee, tx.notes, tx.tagsJson, tx.receiptFileId, tx.transferId, tx.importDedupeHash, tx.isPending, tx.createdAtUtc, tx.updatedAtUtc) }.isSuccess) imported++
            }
            snap.budgets.forEach { b ->
                if (runCatching { m.insertBudget(b.id, workspaceId, b.name, b.categoryId, b.periodType, b.startDateIso.orEmpty(), b.endDateIso.orEmpty(), b.limitMinor, b.currencyCode, b.rolloverEnabled, b.alertThresholdPct, b.isTemplate, b.recurrenceDays, b.anchorUtc, b.createdAtUtc, b.updatedAtUtc) }.isSuccess) imported++
            }
            snap.scheduledIncomes.forEach { inc ->
                if (runCatching { m.insertScheduledIncome(inc.id, workspaceId, inc.accountId, inc.title, inc.sourceName, inc.amountMinor, inc.currencyCode, inc.recurrenceMode, inc.intervalDays, inc.nextCreditAtUtc, inc.autoDeposit, inc.createdAtUtc, inc.updatedAtUtc) }.isSuccess) imported++
            }
            snap.subscriptions.forEach { sub ->
                if (runCatching { s.insertSubscription(sub.id, workspaceId, sub.name, sub.providerName, sub.amountMinor, sub.currencyCode, sub.intervalUnit, sub.intervalCount, sub.nextBillingDateIso, sub.timeZoneId, sub.accountId, sub.categoryId, sub.status, sub.cancellationUrl, sub.cancellationNotes, sub.reminderDaysBefore, sub.notes, sub.createdAtUtc, sub.updatedAtUtc) }.isSuccess) imported++
            }
            snap.commissions.forEach { cm ->
                if (runCatching { c.insertCommission(cm.id, workspaceId, cm.clientId, cm.clientName, cm.clientContact, cm.title, cm.description, cm.commissionType, cm.status, cm.currencyCode, cm.quotedPriceMinor, cm.acceptedPriceMinor, cm.depositRequestedMinor, cm.dueDateIso, cm.internalNotes, cm.clientVisibleNotes, cm.linkedEstimateId, cm.createdAtUtc, cm.updatedAtUtc) }.isSuccess) imported++
            }
            snap.commissionMessages.forEach { msg ->
                runCatching { c.insertCommissionMessage(msg.id, workspaceId, msg.commissionId, msg.senderRole, msg.body, msg.sentAtUtc) }
            }
            snap.commissionPayments.forEach { pay ->
                runCatching { c.insertCommissionPayment(pay.id, workspaceId, pay.commissionId, pay.paymentKind, pay.amountMinor, pay.currencyCode, pay.paidAtUtc, pay.linkedTransactionId, pay.notes, pay.createdAtUtc, pay.updatedAtUtc) }
            }
            snap.localLinks.forEach { lk ->
                runCatching { c.insertLocalCommissionLink(lk.id, workspaceId, lk.token, lk.title, lk.allowedTypes, lk.createdAtUtc) }
            }
            snap.debts.forEach { dbRec ->
                if (runCatching { d.insertDebt(dbRec.id, workspaceId, dbRec.counterpartyName, dbRec.direction, dbRec.category, dbRec.principalMinor, dbRec.currencyCode, dbRec.description, dbRec.dueDateIso, dbRec.status, dbRec.notes, dbRec.createdAtUtc, dbRec.updatedAtUtc) }.isSuccess) imported++
            }
            snap.repayments.forEach { rp ->
                runCatching { d.insertRepayment(rp.id, workspaceId, rp.debtId, rp.kind, rp.principalAllocatedMinor, rp.adjustmentAllocatedMinor, rp.feeAllocatedMinor, rp.currencyCode, rp.occurredAtUtc, rp.confirmedManually, rp.notes, rp.createdAtUtc, rp.updatedAtUtc) }
            }
            snap.debtSchedules.forEach { ds ->
                runCatching { d.insertAdjustmentSchedule(ds.id, workspaceId, ds.debtId, ds.mode, ds.rateOrAmountDecimal, ds.intervalUnit, ds.intervalCount, ds.compounding, ds.dayCountConvention, ds.capMinor, ds.startDateIso, ds.disclosureAcknowledgedAtUtc ?: 0L, ds.createdAtUtc, ds.updatedAtUtc) }
            }
            snap.filaments.forEach { f ->
                runCatching { p.insertFilament(f.id, workspaceId, f.materialType, f.brand, f.productName, f.colorName.orEmpty(), f.spoolWeightGramsDecimal, f.spoolPriceMinor, f.currencyCode, f.region.orEmpty(), f.isFavorite, f.isCustom, f.sourceName.orEmpty(), f.sourceUrl, f.sourceUpdatedAtUtc, f.createdAtUtc, f.updatedAtUtc) }
            }
            snap.printers.forEach { pr ->
                runCatching { p.insertPrinterProfile(pr.id, workspaceId, pr.name, pr.powerWattsDecimal, pr.electricityPricePerKwhDecimal, pr.currencyCode, pr.wearCostPerHourMinor, pr.createdAtUtc, pr.updatedAtUtc) }
            }
            snap.printEstimates.forEach { pe ->
                if (runCatching { p.insertPrintEstimate(pe.id, workspaceId, pe.title, pe.currencyCode, pe.estimatedGramsDecimal, pe.wasteGramsDecimal, pe.printDurationMinutes, pe.failureModel, pe.failureRateBps, pe.pricingMode, pe.targetRateBps, pe.totalCostMinor, pe.suggestedPriceMinor, pe.expectedProfitMinor, pe.profitMarginBps, pe.assumptionsText, pe.isPreset, pe.createdAtUtc, pe.updatedAtUtc) }.isSuccess) imported++
            }
            snap.trades.forEach { tr ->
                if (runCatching { t.insertTrade(tr.id, workspaceId, tr.title, tr.currencyCode, tr.additionalCashOfferedMinor, tr.additionalCashReceivedMinor, tr.fairnessToleranceBps, tr.totalOfferedMinor, tr.totalReceivedMinor, tr.differenceMinor, tr.ratioBps, tr.verdict, tr.uncertaintyNotes, tr.notes, tr.createdAtUtc, tr.updatedAtUtc) }.isSuccess) imported++
            }
        }
        runCatching { AuthSessionUiMemory.appLanguage = AppLanguage.valueOf(snap.appLanguage) }
        PrivacyPreferencesStore.setCrashReportsEnabled(deps.keyStore, snap.crashReportsEnabled)
        MintaraContinent.entries.firstOrNull { it.code == snap.continentCode }?.let {
            PrivacyPreferencesStore.setContinent(deps.keyStore, it)
        }
        return imported
    }
}

internal object CloudEncryptedBackupClient {
    private const val BACKUP_KEY_ALIAS = "mintara.cloud.e2ee_backup_key"
    const val SYNC_PASSPHRASE_ALIAS = "mintara.cloud.e2ee_sync_passphrase"
    private val jsonConfig = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun createClient(): HttpClient = HttpClient {
        install(ContentNegotiation) { json(jsonConfig) }
    }

    fun getOrDeriveKey(deps: MintaraDependencies): String? =
        AuthSessionUiMemory.pendingBackupKeyB64
            ?: deps.keyStore?.getSecret(BACKUP_KEY_ALIAS)

    fun storeDerivedKey(deps: MintaraDependencies, keyBase64: String) {
        AuthSessionUiMemory.pendingBackupKeyB64 = keyBase64
        runCatching { deps.keyStore?.putSecret(BACKUP_KEY_ALIAS, keyBase64) }
    }

    fun clearKeys(deps: MintaraDependencies) {
        AuthSessionUiMemory.pendingBackupKeyB64 = null
        AuthSessionUiMemory.syncPassphrase = ""
        runCatching { deps.keyStore?.deleteSecret(SYNC_PASSPHRASE_ALIAS) }
        runCatching { deps.keyStore?.deleteSecret(BACKUP_KEY_ALIAS) }
    }

    suspend fun uploadEncryptedBackup(
        account: ConnectedCloudAccount,
        deps: MintaraDependencies,
        workspaceId: String,
    ): Result<Long> = runCatching {
        val keyB64 = getOrDeriveKey(deps)
            ?: error("Sign in again to unlock encrypted cloud backup")
        val rawJson = WorkspaceBackupCodec.exportJson(deps.database, workspaceId)
        val encrypted = MintaraE2eeCrypto.encryptUtf8(rawJson, keyB64)
        val client = createClient()
        try {
            val resp = client.put("${account.apiBaseUrl}/v1/sync/encrypted-backup") {
                header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
                contentType(ContentType.Application.Json)
                setBody(RemoteBackupEnvelopeDto(schemaVersion = 1, ciphertext = encrypted))
            }
            if (!resp.status.isSuccess()) {
                val err = runCatching { resp.body<BackupRemoteError>().error }
                    .getOrDefault("Backup upload failed (HTTP ${resp.status.value})")
                error(err)
            }
            val body = resp.body<RemoteBackupUploadResponse>()
            body.storageUsedBytes.toLongOrNull() ?: encrypted.length.toLong()
        } finally {
            client.close()
        }
    }

    suspend fun restoreEncryptedBackup(
        account: ConnectedCloudAccount,
        deps: MintaraDependencies,
        workspaceId: String,
    ): Result<Int> = runCatching {
        val keyB64 = getOrDeriveKey(deps)
            ?: error("Sign in to decrypt your cloud backup")
        val client = createClient()
        try {
            val resp = client.get("${account.apiBaseUrl}/v1/sync/encrypted-backup") {
                header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
            }
            if (resp.status == HttpStatusCode.NotFound) return@runCatching 0
            if (!resp.status.isSuccess()) {
                val err = runCatching { resp.body<BackupRemoteError>().error }
                    .getOrDefault("Backup download failed (HTTP ${resp.status.value})")
                error(err)
            }
            val env = resp.body<RemoteBackupEnvelopeDto>()
            val decrypted = if (env.ciphertext.startsWith("e2ee-v2:")) {
                val passphrase = AuthSessionUiMemory.syncPassphrase.takeIf { it.length >= 8 }
                    ?: deps.keyStore?.getSecret(SYNC_PASSPHRASE_ALIAS)
                    ?: error("Sync passphrase needed for legacy v2 backup")
                MintaraE2eeCrypto.decryptWithPassphraseUtf8(env.ciphertext, passphrase, account.email)
            } else {
                MintaraE2eeCrypto.decryptUtf8(env.ciphertext, keyB64)
            }
            WorkspaceBackupCodec.importJson(deps, workspaceId, decrypted)
        } finally {
            client.close()
        }
    }
}
