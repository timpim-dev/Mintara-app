package app.mintara.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.database.MintaraDatabase
import app.mintara.domain.commissions.Commission
import app.mintara.domain.commissions.CommissionAccountingEngine
import app.mintara.domain.commissions.CommissionMessage
import app.mintara.domain.commissions.CommissionPayment
import app.mintara.domain.commissions.CommissionPaymentKind
import app.mintara.domain.commissions.CommissionStatus
import app.mintara.domain.commissions.CommissionType
import app.mintara.domain.commissions.LocalCommissionLink
import app.mintara.domain.model.TransactionKind
import app.mintara.domain.repository.CommissionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SqlDelightCommissionRepository(
    private val database: MintaraDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : CommissionRepository {

    override fun observeCommissions(workspaceId: String): Flow<List<Commission>> =
        database.commissionsQueries.selectCommissions(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    val currency = CurrencyCode(it.currency_code)
                    Commission(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        clientId = it.client_id,
                        clientName = it.client_name,
                        clientContact = it.client_contact,
                        title = it.title,
                        description = it.description,
                        type = CommissionType.valueOf(it.commission_type),
                        status = CommissionStatus.valueOf(it.status),
                        quotedPrice = Money(it.quoted_price_minor, currency),
                        acceptedPrice = it.accepted_price_minor?.let { minor -> Money(minor, currency) },
                        depositRequested = Money(it.deposit_requested_minor, currency),
                        dueDateIso = it.due_date_iso,
                        deliveredAtUtc = it.delivered_at_utc,
                        revisionCount = it.revision_count.toInt(),
                        internalNotes = it.internal_notes,
                        clientVisibleNotes = it.client_visible_notes,
                        linkedEstimateId = it.linked_estimate_id,
                    )
                }
            }

    override fun observePayments(workspaceId: String): Flow<List<CommissionPayment>> =
        database.commissionsQueries.selectCommissionPayments(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    CommissionPayment(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        commissionId = it.commission_id,
                        kind = CommissionPaymentKind.valueOf(it.payment_kind),
                        amount = Money(it.amount_minor, CurrencyCode(it.currency_code)),
                        paidAtUtc = it.paid_at_utc,
                        linkedTransactionId = it.linked_transaction_id,
                        notes = it.notes,
                    )
                }
            }

    override fun observeMessages(workspaceId: String, commissionId: String): Flow<List<CommissionMessage>> =
        database.commissionsQueries.selectCommissionMessages(workspaceId, commissionId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    CommissionMessage(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        commissionId = it.commission_id,
                        senderRole = it.sender_role,
                        body = it.body,
                        sentAtUtc = it.sent_at_utc,
                    )
                }
            }

    override fun observeLinks(workspaceId: String): Flow<List<LocalCommissionLink>> =
        database.commissionsQueries.selectLocalCommissionLinks(workspaceId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map {
                    LocalCommissionLink(
                        id = it.id,
                        workspaceId = it.workspace_id,
                        token = it.token,
                        title = it.title,
                        allowedTypes = it.allowed_types,
                        isActive = it.is_active != 0L,
                        createdAtUtc = it.created_at_utc,
                    )
                }
            }

    override suspend fun createCommission(commission: Commission, nowUtc: Long): Commission =
        withContext(ioDispatcher) {
            database.commissionsQueries.insertCommission(
                id = commission.id,
                workspace_id = commission.workspaceId,
                client_id = commission.clientId,
                client_name = commission.clientName.trim(),
                client_contact = commission.clientContact?.trim()?.ifEmpty { null },
                title = commission.title.trim(),
                description = commission.description,
                commission_type = commission.type.name,
                status = commission.status.name,
                currency_code = commission.quotedPrice.currency.code,
                quoted_price_minor = commission.quotedPrice.minorUnits,
                accepted_price_minor = commission.acceptedPrice?.minorUnits,
                deposit_requested_minor = commission.depositRequested.minorUnits,
                due_date_iso = commission.dueDateIso,
                internal_notes = commission.internalNotes,
                client_visible_notes = commission.clientVisibleNotes,
                linked_estimate_id = commission.linkedEstimateId,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
            commission
        }

    override suspend fun updateCommission(
        workspaceId: String,
        commissionId: String,
        clientName: String,
        clientContact: String?,
        title: String,
        type: CommissionType,
        quotedPrice: Money,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            require(clientName.isNotBlank() && title.isNotBlank()) { "Client and title required" }
            database.commissionsQueries.updateCommissionDetails(
                client_name = clientName.trim(),
                client_contact = clientContact?.trim()?.ifEmpty { null },
                title = title.trim(),
                commission_type = type.name,
                quoted_price_minor = quotedPrice.minorUnits,
                updated_at_utc = nowUtc,
                id = commissionId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun deleteCommission(workspaceId: String, commissionId: String, nowUtc: Long) {
        withContext(ioDispatcher) {
            database.commissionsQueries.softDeleteCommission(
                deleted_at_utc = nowUtc,
                updated_at_utc = nowUtc,
                id = commissionId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun transitionStatus(
        workspaceId: String,
        commissionId: String,
        nextStatus: CommissionStatus,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            val row = requireNotNull(
                database.commissionsQueries.selectCommissionById(commissionId, workspaceId).executeAsOneOrNull(),
            ) { "Commission not found" }
            val current = CommissionStatus.valueOf(row.status)
            require(CommissionAccountingEngine.isValidTransition(current, nextStatus)) {
                "Invalid commission status transition: $current -> $nextStatus"
            }
            val deliveredAt = if (nextStatus == CommissionStatus.DELIVERED) nowUtc else row.delivered_at_utc
            database.commissionsQueries.updateCommissionStatus(
                status = nextStatus.name,
                delivered_at_utc = deliveredAt,
                updated_at_utc = nowUtc,
                id = commissionId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun setStatusDirect(
        workspaceId: String,
        commissionId: String,
        status: CommissionStatus,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            val row = requireNotNull(
                database.commissionsQueries.selectCommissionById(commissionId, workspaceId).executeAsOneOrNull(),
            ) { "Commission not found" }
            val deliveredAt = if (status == CommissionStatus.DELIVERED) nowUtc else row.delivered_at_utc
            database.commissionsQueries.updateCommissionStatus(
                status = status.name,
                delivered_at_utc = deliveredAt,
                updated_at_utc = nowUtc,
                id = commissionId,
                workspace_id = workspaceId,
            )
        }
    }

    override suspend fun sendMessage(
        workspaceId: String,
        commissionId: String,
        senderRole: String,
        body: String,
        nowUtc: Long,
        overrideMessageId: String?,
    ): CommissionMessage = withContext(ioDispatcher) {
        val trimmed = body.trim()
        require(trimmed.isNotEmpty()) { "Message body must not be empty" }
        require(senderRole == "MAKER" || senderRole == "CLIENT") { "Invalid senderRole" }
        val msg = CommissionMessage(
            id = overrideMessageId ?: IdGenerator.newUuid(),
            workspaceId = workspaceId,
            commissionId = commissionId,
            senderRole = senderRole,
            body = trimmed,
            sentAtUtc = nowUtc,
        )
        database.commissionsQueries.insertCommissionMessage(
            id = msg.id,
            workspace_id = workspaceId,
            commission_id = commissionId,
            sender_role = senderRole,
            body = trimmed,
            sent_at_utc = nowUtc,
        )
        msg
    }

    override suspend fun createLink(
        workspaceId: String,
        title: String,
        allowedTypes: String,
        nowUtc: Long,
        overrideLinkId: String?,
        overrideRawToken: String?,
    ): LocalCommissionLink = withContext(ioDispatcher) {
        val link = LocalCommissionLink(
            id = overrideLinkId ?: IdGenerator.newUuid(),
            workspaceId = workspaceId,
            token = overrideRawToken ?: IdGenerator.randomHexToken(32),
            title = title.trim().ifEmpty { "Commission Request" },
            allowedTypes = allowedTypes.trim().ifEmpty { "Art, 3D Print, Custom" },
            isActive = true,
            createdAtUtc = nowUtc,
        )
        database.commissionsQueries.insertLocalCommissionLink(
            id = link.id,
            workspace_id = workspaceId,
            token = link.token,
            title = link.title,
            allowed_types = link.allowedTypes,
            created_at_utc = nowUtc,
        )
        link
    }

    override suspend fun revokeLink(workspaceId: String, linkId: String) {
        withContext(ioDispatcher) {
            database.commissionsQueries.revokeLocalCommissionLink(id = linkId, workspace_id = workspaceId)
        }
    }

    override suspend fun deleteLink(workspaceId: String, linkId: String) {
        withContext(ioDispatcher) {
            database.commissionsQueries.deleteLocalCommissionLink(id = linkId, workspace_id = workspaceId)
        }
    }

    override suspend fun recordPayment(
        workspaceId: String,
        commissionId: String,
        kind: CommissionPaymentKind,
        amount: Money,
        reconcileAccountId: String?,
        notes: String?,
        nowUtc: Long,
    ): CommissionPayment = withContext(ioDispatcher) {
        require(amount.isPositive) { "Payment amount must be positive" }
        val comm = requireNotNull(
            database.commissionsQueries.selectCommissionById(commissionId, workspaceId).executeAsOneOrNull(),
        ) { "Commission not found" }
        require(comm.currency_code == amount.currency.code) {
            "Payment currency ${amount.currency.code} does not match commission ${comm.currency_code}"
        }
        val paymentId = IdGenerator.newUuid()
        var linkedTxId: String? = null

        database.transaction {
            if (reconcileAccountId != null) {
                val acc = requireNotNull(
                    database.mintaraQueries.selectAccountById(reconcileAccountId, workspaceId).executeAsOneOrNull(),
                ) { "Reconciliation account not found" }
                require(acc.currency_code == amount.currency.code) {
                    "Reconciliation account currency mismatch"
                }
                val txId = IdGenerator.newUuid()
                val txKind = if (kind == CommissionPaymentKind.REFUND) {
                    TransactionKind.EXPENSE
                } else {
                    TransactionKind.INCOME
                }
                database.mintaraQueries.insertTransaction(
                    id = txId,
                    workspace_id = workspaceId,
                    account_id = reconcileAccountId,
                    category_id = null,
                    kind = txKind.name,
                    amount_minor = amount.minorUnits,
                    currency_code = amount.currency.code,
                    occurred_at_utc = nowUtc,
                    payee = "${comm.client_name} (${comm.title})",
                    notes = notes ?: "Commission ${kind.label}",
                    tags_json = "[]",
                    receipt_file_id = null,
                    transfer_id = null,
                    import_dedupe_hash = null,
                    is_pending = 0L,
                    created_at_utc = nowUtc,
                    updated_at_utc = nowUtc,
                )
                linkedTxId = txId
            }

            database.commissionsQueries.insertCommissionPayment(
                id = paymentId,
                workspace_id = workspaceId,
                commission_id = commissionId,
                payment_kind = kind.name,
                amount_minor = amount.minorUnits,
                currency_code = amount.currency.code,
                paid_at_utc = nowUtc,
                linked_transaction_id = linkedTxId,
                notes = notes,
                created_at_utc = nowUtc,
                updated_at_utc = nowUtc,
            )
        }

        CommissionPayment(
            id = paymentId,
            workspaceId = workspaceId,
            commissionId = commissionId,
            kind = kind,
            amount = amount,
            paidAtUtc = nowUtc,
            linkedTransactionId = linkedTxId,
            notes = notes,
        )
    }

    override suspend fun linkEstimate(
        workspaceId: String,
        commissionId: String,
        estimateId: String,
        newQuotedPrice: Money,
        nowUtc: Long,
    ) {
        withContext(ioDispatcher) {
            database.commissionsQueries.linkEstimateToCommission(
                linked_estimate_id = estimateId,
                quoted_price_minor = newQuotedPrice.minorUnits,
                updated_at_utc = nowUtc,
                id = commissionId,
                workspace_id = workspaceId,
            )
        }
    }
}
