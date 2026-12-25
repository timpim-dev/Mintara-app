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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraDialogActionRow
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.MintaraUniformPillButton
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.debts.AdjustmentMode
import app.mintara.domain.debts.CompoundingMode
import app.mintara.domain.debts.DebtAdjustmentSchedule
import app.mintara.domain.debts.DebtCategory
import app.mintara.domain.debts.DebtDirection
import app.mintara.domain.debts.DebtRecord
import app.mintara.domain.debts.DebtRepaymentEngine
import app.mintara.domain.debts.DebtStatus
import app.mintara.domain.debts.RepaymentEntry

internal fun LazyListScope.owedTabItems(
    debts: List<DebtRecord>,
    repayments: List<RepaymentEntry>,
    schedules: Map<String, DebtAdjustmentSchedule>,
    elapsedPeriodsPreview: Int,
    onPeriodsChange: (Int) -> Unit,
    onAddDebt: () -> Unit,
    onRecordRepayment: (DebtRecord) -> Unit,
    onEditDebt: (DebtRecord) -> Unit,
    onDeleteDebt: (String) -> Unit,
) {
    val owedToMe = DebtRepaymentEngine.summarizeOpenByCurrency(debts, repayments, DebtDirection.THEY_OWE_ME)
    val iOwe = DebtRepaymentEngine.summarizeOpenByCurrency(debts, repayments, DebtDirection.I_OWE_THEM)

    item {
        val str = LocalStrings.current
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MintaraBentoTile(
                valueText = owedToMe.values.firstOrNull()?.formatPlain() ?: "0.00",
                label = str.owedToYou,
                subtitle = str.principalPlusInterest,
                containerColor = Color(0xFF064C8C),
                contentColor = Color(0xFFEAF4FF),
                minHeight = 136.dp,
                modifier = Modifier.weight(1f),
            )
            MintaraBentoTile(
                valueText = iOwe.values.firstOrNull()?.formatPlain() ?: "0.00",
                label = str.youOwe,
                subtitle = str.toRepay,
                containerColor = Color(0xFF8B3100),
                contentColor = Color(0xFFFFEDE4),
                minHeight = 136.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (schedules.isNotEmpty()) {
        item {
            MintaraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Interest periods preview: $elapsedPeriodsPreview",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onPeriodsChange((elapsedPeriodsPreview - 1).coerceAtLeast(0)) }) {
                            Text("-")
                        }
                        OutlinedButton(onClick = { onPeriodsChange(elapsedPeriodsPreview + 1) }) {
                            Text("+")
                        }
                    }
                }
            }
        }
    }

    if (debts.isEmpty()) {
        item {
            val str = LocalStrings.current
            MintaraEmptyState(
                title = str.noOwedRecordsYet,
                description = str.noOwedRecordsDesc,
            )
        }
    } else {
        items(debts, key = { it.id }) { debt ->
            OwedRecordCard(
                debt = debt,
                repayments = repayments,
                schedule = schedules[debt.id],
                elapsedPeriodsPreview = elapsedPeriodsPreview,
                onRecordRepayment = { onRecordRepayment(debt) },
                onEditDebt = { onEditDebt(debt) },
                onDeleteDebt = { onDeleteDebt(debt.id) },
            )
        }
    }

    item {
        MintaraExpressiveCtaButton(
            label = LocalStrings.current.addOwedScheduleCta,
            icon = Icons.Outlined.Add,
            onClick = onAddDebt,
        )
    }
}

@Composable
private fun OwedRecordCard(
    debt: DebtRecord,
    repayments: List<RepaymentEntry>,
    schedule: DebtAdjustmentSchedule?,
    elapsedPeriodsPreview: Int,
    onRecordRepayment: () -> Unit,
    onEditDebt: () -> Unit,
    onDeleteDebt: () -> Unit,
) {
    val breakdown = DebtRepaymentEngine.computeBreakdown(
        debt = debt,
        entries = repayments,
        schedule = schedule,
        elapsedPeriods = if (schedule != null) elapsedPeriodsPreview else 0,
    )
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
            IconButton(onClick = onEditDebt) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit owed record")
            }
            IconButton(onClick = onDeleteDebt) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete owed record")
            }
        }
        Spacer(modifier = Modifier.height(MintaraSpacing.sm))
        Text(
            "Total Due: ${breakdown.currentBalance.formatPlain()}",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        )
        Text(
            buildString {
                append("Principal ${breakdown.originalPrincipal.formatPlain()}")
                if (schedule != null) append(" • +${breakdown.accruedAdjustment.formatPlain()} interest")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (breakdown.derivedStatus != DebtStatus.SETTLED) {
            Spacer(modifier = Modifier.height(10.dp))
            MintaraUniformPillButton(
                label = "Record Repayment",
                filled = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = onRecordRepayment,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddDebtDialog(
    onDismiss: () -> Unit,
    onSave: (String, DebtDirection, DebtCategory, Money, DebtAdjustmentSchedule?) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(DebtDirection.THEY_OWE_ME) }
    var category by remember { mutableStateOf(DebtCategory.LENT) }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var amountStr by remember { mutableStateOf("100.00") }
    var enableInterest by remember { mutableStateOf(false) }
    var adjMode by remember { mutableStateOf(AdjustmentMode.PERCENTAGE) }
    var compounding by remember { mutableStateOf(CompoundingMode.SIMPLE) }
    var rateStr by remember { mutableStateOf("5.0") }
    var disclosureChecked by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Owed / Interest Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Person / Organization") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DebtDirection.entries.forEach { d ->
                        FilterChip(selected = direction == d, onClick = { direction = d }, label = { Text(d.label) })
                    }
                }
                CurrencyDropdownSelector(
                    selected = currency,
                    onSelect = { newCurr ->
                        currency = newCurr
                        amountStr = adjustAmountForCurrency(amountStr, newCurr)
                    },
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Principal (${currency.code})") },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Add periodic interest / fee", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = enableInterest, onCheckedChange = { enableInterest = it })
                }
                if (enableInterest) {
                    InterestScheduleFields(
                        adjMode = adjMode,
                        compounding = compounding,
                        rateStr = rateStr,
                        disclosureChecked = disclosureChecked,
                        onModeChange = { adjMode = it },
                        onCompoundingChange = { compounding = it },
                        onRateChange = { rateStr = it },
                        onDisclosureChange = { disclosureChecked = it },
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = "Save",
                onDismiss = onDismiss,
                onConfirm = {
                    val principal = runCatching { Money.parse(amountStr, currency) }.getOrNull()
                    if (name.isBlank() || principal == null || !principal.isPositive) {
                        error = "Enter name and positive principal"
                        return@MintaraDialogActionRow
                    }
                    if (!enableInterest) {
                        onSave(name, direction, category, principal, null)
                        return@MintaraDialogActionRow
                    }
                    val rate = runCatching { DecimalAmount.parse(rateStr) }.getOrNull()
                    if (rate == null || rate.isNegative || !disclosureChecked) {
                        error = "Enter a valid rate and accept the disclosure checkbox"
                    } else {
                        onSave(
                            name,
                            direction,
                            category,
                            principal,
                            DebtAdjustmentSchedule(
                                mode = adjMode,
                                rateOrAmount = rate,
                                compounding = compounding,
                                disclosureAcknowledged = true,
                            ),
                        )
                    }
                },
            )
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditDebtDialog(
    debt: DebtRecord,
    onDismiss: () -> Unit,
    onSave: (String, DebtDirection, Money) -> Unit,
) {
    var name by remember(debt.id) { mutableStateOf(debt.counterpartyName) }
    var direction by remember(debt.id) { mutableStateOf(debt.direction) }
    var amountStr by remember(debt.id) { mutableStateOf(debt.principal.formatPlain().substringBefore(' ')) }
    var error by remember { mutableStateOf<String?>(null) }

    val str = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str.editOwedRecordTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(str.personOrgLabel) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DebtDirection.entries.forEach { d ->
                        FilterChip(selected = direction == d, onClick = { direction = d }, label = { Text(d.label) })
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("${str.principalLabel} (${debt.principal.currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = str.saveLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val principal = runCatching { Money.parse(amountStr, debt.principal.currency) }.getOrNull()
                    if (name.isBlank() || principal == null || !principal.isPositive) {
                        error = str.owedValidationError
                    } else {
                        onSave(name, direction, principal)
                    }
                },
            )
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InterestScheduleFields(
    adjMode: AdjustmentMode,
    compounding: CompoundingMode,
    rateStr: String,
    disclosureChecked: Boolean,
    onModeChange: (AdjustmentMode) -> Unit,
    onCompoundingChange: (CompoundingMode) -> Unit,
    onRateChange: (String) -> Unit,
    onDisclosureChange: (Boolean) -> Unit,
) {
    val str = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = adjMode == AdjustmentMode.PERCENTAGE,
                onClick = { onModeChange(AdjustmentMode.PERCENTAGE) },
                label = { Text(str.ratePctChip) },
            )
            FilterChip(
                selected = adjMode == AdjustmentMode.FIXED_AMOUNT,
                onClick = { onModeChange(AdjustmentMode.FIXED_AMOUNT) },
                label = { Text(str.fixedChip) },
            )
            FilterChip(
                selected = compounding == CompoundingMode.SIMPLE,
                onClick = { onCompoundingChange(CompoundingMode.SIMPLE) },
                label = { Text(str.simpleChip) },
            )
            FilterChip(
                selected = compounding == CompoundingMode.COMPOUND,
                onClick = { onCompoundingChange(CompoundingMode.COMPOUND) },
                label = { Text(str.compoundChip) },
            )
        }
        OutlinedTextField(
            value = rateStr,
            onValueChange = onRateChange,
            label = {
                Text(if (adjMode == AdjustmentMode.PERCENTAGE) "Interest % per period" else "Fixed fee per period")
            },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = disclosureChecked, onCheckedChange = onDisclosureChange)
            Text(
                str.owedDisclosureText,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
internal fun RecordRepaymentDialog(
    debt: DebtRecord,
    onDismiss: () -> Unit,
    onSave: (Money) -> Unit,
) {
    var amountStr by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val str = LocalStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${str.recordRepayment} (${debt.counterpartyName})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("${str.principalRepaidLabel} (${debt.principal.currency.code})") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            MintaraDialogActionRow(
                confirmLabel = str.confirmLabel,
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = runCatching { Money.parse(amountStr, debt.principal.currency) }.getOrNull()
                    if (parsed == null || !parsed.isPositive) {
                        error = str.validPositiveAmountError
                    } else {
                        onSave(parsed)
                    }
                },
            )
        },
    )
}
