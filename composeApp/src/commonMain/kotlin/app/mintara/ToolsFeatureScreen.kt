package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.GroupPosition
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.components.MintaraSectionHeader
import app.mintara.designsystem.components.MintaraUniformPillButton
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.debts.DebtRecord
import app.mintara.domain.debts.RepaymentEntry
import app.mintara.domain.debts.RepaymentKind
import app.mintara.domain.printestimator.FailureModel
import app.mintara.domain.printestimator.PricingMode
import app.mintara.domain.printestimator.PrintCostCalculator
import app.mintara.domain.printestimator.PrintEstimateInput
import app.mintara.domain.printestimator.PrintEstimateResult
import app.mintara.domain.printestimator.SavedPrintEstimate
import kotlinx.coroutines.launch

private enum class ToolsTab(val label: String) {
    PRINT_ESTIMATOR("3D Print"),
    TRADE_EVALUATOR("Trade"),
    OWED_INTEREST("Owed & %"),
}

@Suppress("LongMethod")
@Composable
fun ToolsFeatureScreen(
    workspaceId: String,
    deps: MintaraDependencies,
    connectedAccount: ConnectedCloudAccount? = null,
) {
    var selectedTab by remember { mutableStateOf(ToolsTab.PRINT_ESTIMATOR) }
    var elapsedPeriodsPreview by remember { mutableStateOf(1) }
    var showAddDebt by remember { mutableStateOf(false) }
    var repayTarget by remember { mutableStateOf<DebtRecord?>(null) }
    var editDebtTarget by remember { mutableStateOf<DebtRecord?>(null) }
    var editingPrint by remember { mutableStateOf<SavedPrintEstimate?>(null) }
    val scope = rememberCoroutineScope()

    val savedEstimates = if (selectedTab == ToolsTab.PRINT_ESTIMATOR) {
        deps.printEstimatorRepository.observeEstimates(workspaceId).collectAsState(initial = emptyList()).value
    } else {
        emptyList()
    }
    val savedTrades = if (selectedTab == ToolsTab.TRADE_EVALUATOR) {
        deps.tradeRepository.observeTrades(workspaceId).collectAsState(initial = emptyList()).value
    } else {
        emptyList()
    }
    val debts = if (selectedTab == ToolsTab.OWED_INTEREST) {
        deps.debtRepository.observeDebts(workspaceId).collectAsState(initial = emptyList()).value
    } else {
        emptyList()
    }
    val repayments = if (selectedTab == ToolsTab.OWED_INTEREST) {
        deps.debtRepository.observeRepayments(workspaceId).collectAsState(initial = emptyList()).value
    } else {
        emptyList()
    }
    val schedules = if (selectedTab == ToolsTab.OWED_INTEREST) {
        deps.debtRepository.observeSchedules(workspaceId).collectAsState(initial = emptyMap()).value
    } else {
        emptyMap()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            val str = LocalStrings.current
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = str.toolsTitle,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, fontWeight = FontWeight.ExtraBold),
                )
                MintaraTopCrownButton(
                    isPro = connectedAccount?.isProOrSelfHosted == true,
                    onClick = { AuthSessionUiMemory.openProUpgrade() },
                )
            }
        }
        item {
            val str = LocalStrings.current
            MintaraExpressiveSegmentedBar(
                options = ToolsTab.entries.map {
                    when (it) {
                        ToolsTab.PRINT_ESTIMATOR -> str.tabPrint3d
                        ToolsTab.TRADE_EVALUATOR -> str.tabTrade
                        ToolsTab.OWED_INTEREST -> str.tabOwed
                    }
                },
                selectedIndex = ToolsTab.entries.indexOf(selectedTab),
                onSelect = { idx -> selectedTab = ToolsTab.entries[idx] },
            )
        }
        when (selectedTab) {
            ToolsTab.OWED_INTEREST -> owedTabItems(
                debts = debts,
                repayments = repayments,
                schedules = schedules,
                elapsedPeriodsPreview = elapsedPeriodsPreview,
                onPeriodsChange = { elapsedPeriodsPreview = it },
                onAddDebt = { showAddDebt = true },
                onRecordRepayment = { repayTarget = it },
                onEditDebt = { editDebtTarget = it },
                onDeleteDebt = { debtId ->
                    scope.launch { deps.debtRepository.deleteDebt(workspaceId, debtId, MintaraClock.nowEpochMillis()) }
                },
            )
            ToolsTab.TRADE_EVALUATOR -> tradeEvaluatorTabItems(
                workspaceId = workspaceId,
                deps = deps,
                savedTrades = savedTrades,
                connectedAccount = connectedAccount,
            )
            ToolsTab.PRINT_ESTIMATOR -> printEstimatorTabItems(
                workspaceId = workspaceId,
                savedEstimates = savedEstimates,
                editingPrint = editingPrint,
                onSelectEdit = { editingPrint = it },
                onSaveOrUpdateEstimate = { est, isUpdate ->
                    scope.launch {
                        val now = MintaraClock.nowEpochMillis()
                        if (isUpdate) {
                            deps.printEstimatorRepository.updateEstimate(est, nowUtc = now)
                            editingPrint = null
                        } else {
                            deps.printEstimatorRepository.saveEstimate(est, nowUtc = now)
                        }
                    }
                },
                onDeleteEstimate = { estId ->
                    if (editingPrint?.id == estId) editingPrint = null
                    scope.launch { deps.printEstimatorRepository.deleteEstimate(workspaceId, estId, MintaraClock.nowEpochMillis()) }
                },
            )
        }
    }

    ToolsDebtDialogsHost(
        workspaceId = workspaceId,
        deps = deps,
        showAddDebt = showAddDebt,
        repayTarget = repayTarget,
        editDebtTarget = editDebtTarget,
        onDismissAdd = { showAddDebt = false },
        onDismissRepay = { repayTarget = null },
        onDismissEdit = { editDebtTarget = null },
    )
}

private fun LazyListScope.printEstimatorTabItems(
    workspaceId: String,
    savedEstimates: List<SavedPrintEstimate>,
    editingPrint: SavedPrintEstimate?,
    onSelectEdit: (SavedPrintEstimate?) -> Unit,
    onSaveOrUpdateEstimate: (SavedPrintEstimate, Boolean) -> Unit,
    onDeleteEstimate: (String) -> Unit,
) {
    item {
        PrintEstimatorCalculatorCard(
            editingPrint = editingPrint,
            onCancelEdit = { onSelectEdit(null) },
            onSaveEstimate = { input, result ->
                onSaveOrUpdateEstimate(
                    SavedPrintEstimate(
                        id = editingPrint?.id ?: IdGenerator.newUuid(),
                        workspaceId = workspaceId,
                        title = input.title.ifBlank { "Untitled Print" },
                        currency = input.currency,
                        estimatedGrams = input.estimatedGrams,
                        wasteGrams = input.wasteGrams,
                        printDurationMinutes = input.printDurationMinutes,
                        failureModel = input.failureModel,
                        failureRateBps = input.failureRateBps,
                        pricingMode = input.pricingMode,
                        targetRateBps = input.targetRateBps,
                        totalCost = result.totalEstimatedCost,
                        suggestedPrice = result.suggestedSellingPrice,
                        expectedProfit = result.expectedProfit,
                        profitMarginBps = result.profitMarginBps,
                        assumptionsText = result.assumptionsExplanation,
                    ),
                    editingPrint != null,
                )
            },
        )
    }
    if (savedEstimates.isNotEmpty()) {
        item { MintaraSectionHeader(title = "Saved Estimates") }
        items(savedEstimates, key = { it.id }) { est ->
            MintaraGroupedCardRow(
                icon = Icons.Outlined.BookmarkAdded,
                title = est.title,
                subtitle = "Cost: ${est.totalCost.formatPlain()} • Margin: ${est.profitMarginBps / 100}% • ${est.printDurationMinutes}m",
                position = GroupPosition.SINGLE,
                onClick = { onSelectEdit(est) },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            est.suggestedPrice.formatPlain(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        )
                        IconButton(onClick = { onSelectEdit(est) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit saved print")
                        }
                        IconButton(onClick = { onDeleteEstimate(est.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete saved print")
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun ToolsDebtDialogsHost(
    workspaceId: String,
    deps: MintaraDependencies,
    showAddDebt: Boolean,
    repayTarget: DebtRecord?,
    editDebtTarget: DebtRecord?,
    onDismissAdd: () -> Unit,
    onDismissRepay: () -> Unit,
    onDismissEdit: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    if (showAddDebt) {
        AddDebtDialog(
            onDismiss = onDismissAdd,
            onSave = { name, dir, cat, principal, schedule ->
                scope.launch {
                    val now = MintaraClock.nowEpochMillis()
                    val debt = deps.debtRepository.createDebt(
                        DebtRecord(IdGenerator.newUuid(), workspaceId, name, dir, cat, principal),
                        nowUtc = now,
                    )
                    if (schedule != null) {
                        deps.debtRepository.saveAdjustmentSchedule(
                            workspaceId = workspaceId,
                            debtId = debt.id,
                            schedule = schedule,
                            intervalUnit = "MONTHLY",
                            startDateIso = "2026-12-15",
                            nowUtc = now,
                        )
                    }
                    onDismissAdd()
                }
            },
        )
    }
    repayTarget?.let { target ->
        RecordRepaymentDialog(
            debt = target,
            onDismiss = onDismissRepay,
            onSave = { amount ->
                scope.launch {
                    val now = MintaraClock.nowEpochMillis()
                    deps.debtRepository.recordRepayment(
                        RepaymentEntry(
                            id = IdGenerator.newUuid(),
                            workspaceId = workspaceId,
                            debtId = target.id,
                            kind = RepaymentKind.REPAYMENT,
                            principalAllocated = amount,
                            adjustmentAllocated = Money.zero(amount.currency),
                            feeAllocated = Money.zero(amount.currency),
                            occurredAtUtc = now,
                        ),
                        nowUtc = now,
                    )
                    onDismissRepay()
                }
            },
        )
    }
    editDebtTarget?.let { target ->
        EditDebtDialog(
            debt = target,
            onDismiss = onDismissEdit,
            onSave = { name, dir, principal ->
                scope.launch {
                    deps.debtRepository.updateDebt(workspaceId, target.id, name, dir, principal, MintaraClock.nowEpochMillis())
                    onDismissEdit()
                }
            },
        )
    }
}

@Suppress("LongMethod")
@Composable
private fun PrintEstimatorCalculatorCard(
    editingPrint: SavedPrintEstimate?,
    onCancelEdit: () -> Unit,
    onSaveEstimate: (PrintEstimateInput, PrintEstimateResult) -> Unit,
) {
    val currencies = CurrencyCode.SUPPORTED
    var title by remember(editingPrint?.id) { mutableStateOf(editingPrint?.title ?: "Custom Print") }
    var currency by remember(editingPrint?.id) { mutableStateOf(editingPrint?.currency ?: CurrencyCode.USD) }
    var spoolPriceStr by remember(editingPrint?.id) { mutableStateOf("24.00") }
    var gramsStr by remember(editingPrint?.id) { mutableStateOf(editingPrint?.estimatedGrams?.toPlainString() ?: "120") }
    var minutesStr by remember(editingPrint?.id) { mutableStateOf(editingPrint?.printDurationMinutes?.toString() ?: "180") }
    var failureModel by remember(editingPrint?.id) { mutableStateOf(editingPrint?.failureModel ?: FailureModel.ADDED_WASTE_PCT) }
    var pricingMode by remember(editingPrint?.id) { mutableStateOf(editingPrint?.pricingMode ?: PricingMode.TARGET_MARKUP) }

    val computed = remember(title, currency, spoolPriceStr, gramsStr, minutesStr, failureModel, pricingMode) {
        runCatching {
            val input = PrintEstimateInput(
                title = title,
                currency = currency,
                spoolWeightGrams = DecimalAmount.parse("1000"),
                spoolPrice = Money.parse(spoolPriceStr, currency),
                estimatedGrams = DecimalAmount.parse(gramsStr),
                printDurationMinutes = minutesStr.toIntOrNull() ?: 0,
                powerWatts = DecimalAmount.parse("200"),
                electricityPricePerKwh = DecimalAmount.parse("0.20"),
                wearCostPerHour = Money(50L, currency),
                failureModel = failureModel,
                failureRateBps = 1000L,
                pricingMode = pricingMode,
                targetRateBps = 4000L,
            )
            input to PrintCostCalculator.calculate(input)
        }.getOrNull()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        computed?.let { (_, res) -> PrintEstimateHeroRow(res) }
        MintaraCard {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                CurrencyDropdownSelector(
                    selected = currency,
                    onSelect = { newCurr ->
                        currency = newCurr
                        spoolPriceStr = adjustAmountForCurrency(spoolPriceStr, newCurr)
                    },
                    currencies = currencies,
                )
                val str = LocalStrings.current
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(str.projectTitleLabel) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = spoolPriceStr,
                        onValueChange = { spoolPriceStr = it },
                        label = { Text("${str.spool1KgLabel} (${currency.code})") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = gramsStr,
                        onValueChange = { gramsStr = it },
                        label = { Text(str.gramsLabel) },
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = minutesStr,
                    onValueChange = { minutesStr = it },
                    label = { Text(str.durationMinutesLabel) },
                    modifier = Modifier.fillMaxWidth(),
                )
                MintaraExpressiveSegmentedBar(
                    options = listOf("Waste %", "Failure Prob"),
                    selectedIndex = FailureModel.entries.indexOf(failureModel),
                    onSelect = { idx -> failureModel = FailureModel.entries[idx] },
                )
                MintaraExpressiveSegmentedBar(
                    options = listOf("Markup %", "Margin %"),
                    selectedIndex = PricingMode.entries.indexOf(pricingMode),
                    onSelect = { idx -> pricingMode = PricingMode.entries[idx] },
                )
                computed?.let { (_, res) ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MintaraBentoTile(
                            valueText = res.filamentCost.formatPlain(),
                            label = str.filamentLabel,
                            subtitle = "Power ${res.electricityCost.formatPlain()}",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            minHeight = 96.dp,
                            modifier = Modifier.weight(1f),
                        )
                        MintaraBentoTile(
                            valueText = res.printerWearCost.formatPlain(),
                            label = str.wearAndRiskLabel,
                            subtitle = "Risk ${res.failureAllowance.formatPlain()}",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            minHeight = 96.dp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        computed?.let { (input, res) ->
            val str = LocalStrings.current
            MintaraExpressiveCtaButton(
                label = if (editingPrint != null) str.saveLabel else str.createLabel,
                icon = Icons.Outlined.Save,
                onClick = { onSaveEstimate(input, res) },
            )
            if (editingPrint != null) {
                MintaraUniformPillButton(
                    label = str.cancelEditing,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCancelEdit,
                )
            }
        }
    }
}

@Composable
private fun PrintEstimateHeroRow(res: PrintEstimateResult) {
    val str = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MintaraBentoTile(
            valueText = res.suggestedSellingPrice.formatPlain(),
            label = str.suggestedPrice,
            subtitle = "Cost: ${res.totalEstimatedCost.formatPlain()}",
            containerColor = Color(0xFF235205),
            contentColor = Color(0xFFD9F7A3),
            minHeight = 144.dp,
            modifier = Modifier.weight(1f),
        )
        MintaraScallopBadge(
            primaryText = "${res.profitMarginBps / 100}%",
            secondaryText = "Margin",
            size = 140.dp,
            lobes = 12,
        )
    }
}
