package app.mintara.domain.repository

import app.mintara.core.money.Money
import app.mintara.domain.subscriptions.BillingIntervalUnit
import app.mintara.domain.subscriptions.Subscription
import app.mintara.domain.subscriptions.SubscriptionCandidate
import app.mintara.domain.subscriptions.SubscriptionStatus
import kotlinx.coroutines.flow.Flow

interface SubscriptionRepository {
    fun observeSubscriptions(workspaceId: String): Flow<List<Subscription>>
    fun observePendingCandidates(workspaceId: String): Flow<List<SubscriptionCandidate>>

    suspend fun createSubscription(subscription: Subscription, nowUtc: Long): Subscription
    suspend fun updateSubscription(
        workspaceId: String,
        subscriptionId: String,
        name: String,
        amount: Money,
        intervalUnit: BillingIntervalUnit,
        nowUtc: Long,
    )
    suspend fun updateStatus(workspaceId: String, subscriptionId: String, status: SubscriptionStatus, nowUtc: Long)
    suspend fun deleteSubscription(workspaceId: String, subscriptionId: String, nowUtc: Long)

    suspend fun runLocalFinderScan(workspaceId: String, nowUtc: Long): List<SubscriptionCandidate>
    suspend fun confirmCandidate(workspaceId: String, candidateId: String, nextBillingDateIso: String, nowUtc: Long): Subscription
    suspend fun dismissCandidate(workspaceId: String, candidateId: String, nowUtc: Long)
}
