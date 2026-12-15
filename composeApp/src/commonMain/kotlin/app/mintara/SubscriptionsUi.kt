package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.subscriptions.BillingIntervalUnit
import app.mintara.domain.subscriptions.RecurrenceEngine
import app.mintara.domain.subscriptions.Subscription
import app.mintara.domain.subscriptions.SubscriptionCandidate

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.subscriptionsTabItems(
    subscriptions: List<Subscription>,
    candidates: List<SubscriptionCandidate>,
    onAddSubscription: () -> Unit,
    onScanLocalTransactions: () -> Unit,
    onConfirmCandidate: (String) -> Unit,
    onDismissCandidate: (String) -> Unit,
) {
    item {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
        ) {
            Button(
                onClick = onAddSubscription,
                modifier = Modifier.defaultMinSize(minHeight = MintaraSpacing.minTouchTarget),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Text("  Add Subscription")
            }
            OutlinedButton(
                onClick = onScanLocalTransactions,
                modifier = Modifier.defaultMinSize(minHeight = MintaraSpacing.minTouchTarget),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null)
                Text("  Scan Local Ledger")
            }
        }
    }

    val summaries = RecurrenceEngine.summarizeActiveByCurrency(subscriptions)
    if (summaries.isNotEmpty()) {
        item {
            MintaraCard(emphasized = true) {
                Text("Active recurring cost", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(MintaraSpacing.xs))
                summaries.values.forEach { summary ->
                    Text(
                        "${summary.monthlyEquivalent.formatPlain()} / mo  •  ${summary.annualEquivalent.formatPlain()} / yr",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
        }
    }

    if (candidates.isNotEmpty()) {
        items(candidates, key = { it.id }) { candidate ->
            MintaraCard {
                MintaraStatusBadge(
                    label = "Suggested (${candidate.confidenceScoreBps / 100}% confidence)",
                    tone = StatusTone.WARNING,
                )
                Spacer(modifier = Modifier.height(MintaraSpacing.sm))
                Text(candidate.explanation, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(MintaraSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                    Button(onClick = { onConfirmCandidate(candidate.id) }) { Text("Confirm") }
                    OutlinedButton(onClick = { onDismissCandidate(candidate.id) }) { Text("Dismiss") }
                }
            }
        }
    }

    if (subscriptions.isEmpty()) {
        item {
            MintaraEmptyState(
                title = "No subscriptions tracked",
                description = "Add recurring bills manually or scan your local ledger for repeating charges. " +
                    "Mintara never accesses external email or bank accounts without explicit setup.",
            )
        }
    } else {
        items(subscriptions, key = { it.id }) { sub ->
            MintaraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sub.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${sub.intervalUnit.label} • Next: ${sub.nextBillingDateIso}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(sub.amount.formatPlain(), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddSubscriptionDialog(
    onDismiss: () -> Unit,
    onSave: (String, Money, BillingIntervalUnit) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var amountStr by remember { mutableStateOf("9.99") }
    var unit by remember { mutableStateOf(BillingIntervalUnit.MONTHLY) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Subscription") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name / Provider") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        BillingIntervalUnit.WEEKLY,
                        BillingIntervalUnit.MONTHLY,
                        BillingIntervalUnit.ANNUAL,
                    ).forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.GBP).forEach { c ->
                        FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.code) })
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount (${currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching { Money.parse(amountStr, currency) }.getOrNull()
                    if (name.isBlank() || parsed == null || !parsed.isPositive) {
                        error = "Enter a valid name and positive amount"
                    } else {
                        onSave(name, parsed, unit)
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
