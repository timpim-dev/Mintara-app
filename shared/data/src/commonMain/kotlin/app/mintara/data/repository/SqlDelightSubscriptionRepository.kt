package app.mintara.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.database.MintaraDatabase
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.TransactionKind
import app.mintara.domain.repository.SubscriptionRepository
import app.mintara.domain.subscriptions.BillingIntervalUnit
import app.mintara.domain.subscriptions.CandidateSourceType
import app.mintara.domain.subscriptions.CandidateStatus
import app.mintara.domain.subscriptions.Subscription
import app.mintara.domain.subscriptions.SubscriptionCandidate
import app.mintara.domain.subscriptions.SubscriptionFinderEngine
import app.mintara.domain.subscriptions.SubscriptionStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SqlDelightSubscriptionRepository(
    private val database: MintaraDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : SubscriptionRepository {

    override fun observeSubscriptions(workspaceId: String): Flow<List<Subscription>> =
        database.subscriptionsQueries.selectSubscriptions(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    Subscription(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        name = it.name,
                        providerName = it.provider_name,
                        amount = Money(it.amount_minor, currency),
                        intervalUnit = BillingIntervalUnit.valueOf(it.interval_unit),
                        intervalCount = it.interval_count.toInt(),
                        nextBillingDateIso = it.next_billing_date_iso,
                        timeZoneId = it.time_zone_id,
                        accountId = it.account_id,
                        categoryId = it.category_id,
                        status = SubscriptionStatus.valueOf(it.status),
                        cancellationUrl = it.cancellation_url,
                        cancellationNotes = it.cancellation_notes,
                        reminderDaysBefore = it.reminder_days_before.toInt(),
                        notes = it.notes,
                    )
                }
            }

    override fun observePendingCandidates(workspaceId: String): Flow<List<SubscriptionCandidate>> =
        database.subscriptionsQueries.selectPendingCandidates(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    SubscriptionCandidate(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        normalizedMerchant = it.normalized_merchant,
                        estimatedAmount = Money(it.estimated_amount_minor, currency),
                        detectedIntervalDays = it.detected_interval_days.toInt(),
                        confidenceScoreBps = it.confidence_score_bps.toInt(),
                        explanation = it.explanation,
                        sourceType = CandidateSourceType.valueOf(it.source_type),
                        supportingTransactionIds = runCatching {
                            Json.decodeFromString<List<String>>(it.supporting_tx_ids_json)
                        }.getOrDefault(emptyList()),
                        status = CandidateStatus.valueOf(it.status),
                        confirmedSubscriptionId = it.confirmed_subscription_id,
                    )
                }
            }

    override suspend fun createSubscription(subscription: Subscription, nowUtc: Long): Subscription =
        withContext(ioDispatcher) {
            database.subscriptionsQueries.insertSubscription(
                id = subscription.id,
                workspace_id = subscription.workspaceId,
                name = subscription.name.trim(),
                provider_name = subscription.providerName.trim(),
                amount_minor = subscription.amount.minorUnits,
                currency_code = subscription.amount.currency.code,
                interval_unit = subscription.intervalUnit.name,
                interval_count = subscription.intervalCount.toLong(),
                next_billing_date_iso = subscription.nextBillingDateIso,
                time_zone_id = subscription.timeZoneId,
                account_id = subscription.accountId,
                category_id = subscription.categoryId,
                status = subscription.status.name,
                cancellation_url = subscription.cancellationUrl,
                cancellation_notes = subscription.cancellationNotes,
                reminder_days_before = subscription.reminderDaysBefore.toLong(),
                notes = subscription.notes,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            subscription
        }

    override suspend fun updateSubscription(
        workspaceId: String,
        subscriptionId: String,
        name: String,
        amount: Money,
        intervalUnit: BillingIntervalUnit,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Subscription name must not be empty" }
            require(amount.isPositive) { "Subscription amount must be positive" }
            database.subscriptionsQueries.updateSubscriptionDetails(
                name = trimmed,
                provider_name = trimmed,
                amount_minor = amount.minorUnits,
                interval_unit = intervalUnit.name,
                updated_at_utc = nowUtc,
                id = subscriptionId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun updateStatus(
        workspaceId: String,
        subscriptionId: String,
        status: SubscriptionStatus,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            database.subscriptionsQueries.updateSubscriptionStatus(
                status = status.name,
                updated_at_utc = nowUtc,
                id = subscriptionId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun deleteSubscription(workspaceId: String, subscriptionId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.subscriptionsQueries.softDeleteSubscription(
                deleted_at_utc = nowUtc,
                updated_at_utc = nowUtc,
                id = subscriptionId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun runLocalFinderScan(workspaceId: String, nowUtc: Long): List<SubscriptionCandidate> =
        withContext(ioDispatcher) {
            val txs = database.mintaraQueries.selectTransactionsByWorkspace(workspaceId).executeAsList().map {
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
                    isPending = it.is_pending != 0L,
                    createdAtUtc = it.created_at_utc,
                    updatedAtUtc = it.updated_at_utc,
                )
            }
            val existingProviders = database.subscriptionsQueries.selectSubscriptions(workspaceId)
                .executeAsList()
                .map { it.provider_name }
                .toSet()
            val knownCandidates = database.subscriptionsQueries.selectAllCandidateMerchants(workspaceId)
                .executeAsList()
                .map { it.normalized_merchant }
                .toSet()

            val detected = SubscriptionFinderEngine.detectCandidates(
                workspaceId = workspaceId,
                transactions = txs,
                existingSubscriptionProviders = existingProviders,
                dismissedMerchants = knownCandidates,
            )
            database.transaction {
                detected.forEach { cand ->
                    database.subscriptionsQueries.insertSubscriptionCandidate(
                        id = cand.id,
                        workspace_id = workspaceId,
                        normalized_merchant = cand.normalizedMerchant,
                        estimated_amount_minor = cand.estimatedAmount.minorUnits,
                        currency_code = cand.estimatedAmount.currency.code,
                        detected_interval_days = cand.detectedIntervalDays.toLong(),
                        confidence_score_bps = cand.confidenceScoreBps.toLong(),
                        explanation = cand.explanation,
                        source_type = cand.sourceType.name,
                        supporting_tx_ids_json = Json.encodeToString(cand.supportingTransactionIds),
                        created_at_utc = nowUtc,
                        updated_at_utc = nowUtc,
                    )
                }
            }
            detected
        }

    override suspend fun confirmCandidate(
        workspaceId: String,
        candidateId: String,
        nextBillingDateIso: String,
        nowUtc: Long,
    ): Subscription = withContext(ioDispatcher) {
        val candidate = requireNotNull(
            database.subscriptionsQueries.selectPendingCandidates(workspaceId)
                .executeAsList()
                .firstOrNull { it.id == candidateId },
        ) { "Pending subscription candidate not found" }

        val unit = when (candidate.detected_interval_days.toInt()) {
            in 6..8 -> BillingIntervalUnit.WEEKLY
            in 26..33 -> BillingIntervalUnit.MONTHLY
            in 85..96 -> BillingIntervalUnit.QUARTERLY
            in 355..375 -> BillingIntervalUnit.ANNUAL
            else -> BillingIntervalUnit.CUSTOM_DAYS
        }
        val count = if (unit == BillingIntervalUnit.CUSTOM_DAYS) candidate.detected_interval_days.toInt() else 1
        val sub = Subscription(
            id = IdGenerator.newUuid(),
            workspaceId = workspaceId,
            name = candidate.normalized_merchant.replaceFirstChar { it.uppercase() },
            providerName = candidate.normalized_merchant,
            amount = Money(candidate.estimated_amount_minor, CurrencyCode(candidate.currency_code)),
            intervalUnit = unit,
            intervalCount = count,
            nextBillingDateIso = nextBillingDateIso,
        )
        database.transaction {
            database.subscriptionsQueries.insertSubscription(
                id = sub.id,
                workspace_id = workspaceId,
                name = sub.name,
                provider_name = sub.providerName,
                amount_minor = sub.amount.minorUnits,
                currency_code = sub.amount.currency.code,
                interval_unit = sub.intervalUnit.name,
                interval_count = sub.intervalCount.toLong(),
                next_billing_date_iso = sub.nextBillingDateIso,
                time_zone_id = sub.timeZoneId,
                account_id = null,
                category_id = null,
                status = sub.status.name,
                cancellation_url = null,
                cancellation_notes = null,
                reminder_days_before = 3L,
                notes = "Confirmed from local subscription finder",
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            database.subscriptionsQueries.updateCandidateStatus(
                status = CandidateStatus.CONFIRMED.name,
                confirmed_subscription_id = sub.id,
                updated_at_utc = nowUtc,
                id = candidateId,
                workspace_id = workspaceId,
            )
        }
        sub
    }

    override suspend fun dismissCandidate(workspaceId: String, candidateId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.subscriptionsQueries.updateCandidateStatus(
                status = CandidateStatus.DISMISSED.name,
                confirmed_subscription_id = null,
                updated_at_utc = nowUtc,
                id = candidateId,
                workspace_id = workspaceId,
            )
        }
    }
}
