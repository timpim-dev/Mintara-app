package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.debts.DebtCategory
import app.mintara.domain.debts.DebtDirection
import app.mintara.domain.debts.DebtRecord
import app.mintara.domain.debts.DebtRepaymentEngine
import app.mintara.domain.debts.DebtStatus
import app.mintara.domain.debts.RepaymentEntry

internal fun LazyListScope.owedTabItems(
    debts: List<DebtRecord>,
    repayments: List<RepaymentEntry>,
    onAddDebt: () -> Unit,
    onRecordRepayment: (DebtRecord) -> Unit,
) {
    val owedToMe = DebtRepaymentEngine.summarizeOpenByCurrency(debts, repayments, DebtDirection.THEY_OWE_ME)
    val iOwe = DebtRepaymentEngine.summarizeOpenByCurrency(debts, repayments, DebtDirection.I_OWE_THEM)

    item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MintaraBentoTile(
                valueText = owedToMe.values.firstOrNull()?.formatPlain() ?: "0.00",
                label = "Owed to You",
                subtitle = "To receive",
                containerColor = Color(0xFF064C8C),
                contentColor = Color(0xFFEAF4FF),
                minHeight = 132.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraBentoTile(
                valueText = iOwe.values.firstOrNull()?.formatPlain() ?: "0.00",
                label = "You Owe",
                subtitle = "To repay",
                containerColor = Color(0xFF8B3100),
                contentColor = Color(0xFFFFEDE4),
                minHeight = 132.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (debts.isEmpty()) {
        item {
            MintaraEmptyState(
                title = "No money owed records",
                description = "Track lent, borrowed, shared purchases, or reimbursements with transparent principal breakdowns.",
            )
        }
    } else {
        items(debts, key = { it.id }) { debt ->
            val breakdown = DebtRepaymentEngine.computeBreakdown(debt, repayments)
            val tone = when {
                breakdown.derivedStatus == DebtStatus.SETTLED -> StatusTone.POSITIVE
                debt.direction == DebtDirection.I_OWE_THEM -> StatusTone.NEGATIVE
                else -> StatusTone.WARNING
            }
            MintaraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            debt.counterpartyName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            "${debt.direction.label} • ${debt.category.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MintaraStatusBadge(label = breakdown.derivedStatus.label, tone = tone)
                }
                Spacer(modifier = Modifier.height(MintaraSpacing.sm))
                Text(
                    "Principal: ${breakdown.originalPrincipal.formatPlain()} • Repaid: ${breakdown.principalRepaid.formatPlain()}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Balance: ${breakdown.currentBalance.formatPlain()}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                )
                if (breakdown.derivedStatus != DebtStatus.SETTLED) {
                    Spacer(modifier = Modifier.height(MintaraSpacing.sm))
                    OutlinedButton(onClick = { onRecordRepayment(debt) }) { Text("Record Repayment") }
                }
            }
        }
    }

    item {
        MintaraExpressiveCtaButton(
            label = "Add Owed / Reimbursement",
            icon = Icons.Outlined.Add,
            onClick = onAddDebt,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddDebtDialog(
    onDismiss: () -> Unit,
    onSave: (String, DebtDirection, DebtCategory, Money) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(DebtDirection.THEY_OWE_ME) }
    var category by remember { mutableStateOf(DebtCategory.LENT) }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var amountStr by remember { mutableStateOf("50.00") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Money Owed Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Person / Organization") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DebtDirection.entries.forEach { d ->
                        FilterChip(selected = direction == d, onClick = { direction = d }, label = { Text(d.label) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val quickCategories = listOf(
                        DebtCategory.LENT,
                        DebtCategory.BORROWED,
                        DebtCategory.SHARED_PURCHASE,
                        DebtCategory.REIMBURSEMENT,
                    )
                    quickCategories.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Principal (${currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching { Money.parse(amountStr, currency) }.getOrNull()
                    if (name.isBlank() || parsed == null || !parsed.isPositive) {
                        error = "Enter name and positive principal"
                    } else {
                        onSave(name, direction, category, parsed)
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun RecordRepaymentDialog(
    debt: DebtRecord,
    onDismiss: () -> Unit,
    onSave: (Money) -> Unit,
) {
    var amountStr by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Repayment (${debt.counterpartyName})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Principal repaid (${debt.principal.currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching { Money.parse(amountStr, debt.principal.currency) }.getOrNull()
                    if (parsed == null || !parsed.isPositive) {
                        error = "Enter a valid positive amount"
                    } else {
                        onSave(parsed)
                    }
                },
            ) { Text("Confirm Settlement") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
