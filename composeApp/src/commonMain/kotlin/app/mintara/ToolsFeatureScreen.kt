package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.DecimalAmount
import app.mintara.core.money.Money
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraSectionHeader
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.printestimator.FailureModel
import app.mintara.domain.printestimator.PricingMode
import app.mintara.domain.printestimator.PrintCostCalculator
import app.mintara.domain.printestimator.PrintEstimateInput
import app.mintara.domain.printestimator.SavedPrintEstimate
import kotlinx.coroutines.launch

private enum class ToolsTab(val label: String) {
    PRINT_ESTIMATOR("3D Print Estimator"),
    TRADE_EVALUATOR("Trade Evaluator"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsFeatureScreen(
    workspaceId: String,
    deps: MintaraDependencies,
) {
    val savedEstimates by deps.printEstimatorRepository.observeEstimates(workspaceId).collectAsState(initial = emptyList())
    val savedTrades by deps.tradeRepository.observeTrades(workspaceId).collectAsState(initial = emptyList())
    var selectedTab by remember { mutableStateOf(ToolsTab.PRINT_ESTIMATOR) }
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MintaraSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MintaraSpacing.md),
    ) {
        item {
            MintaraSectionHeader(
                title = "Specialist Tools",
                subtitle = "Offline 3D printing cost estimator and trade fairness evaluator",
            )
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                ToolsTab.entries.forEach { tab ->
                    FilterChip(selected = selectedTab == tab, onClick = { selectedTab = tab }, label = { Text(tab.label) })
                }
            }
        }
        if (selectedTab == ToolsTab.TRADE_EVALUATOR) {
            tradeEvaluatorTabItems(
                workspaceId = workspaceId,
                savedTrades = savedTrades,
                onSaveTrade = { eval, items ->
                    scope.launch {
                        deps.tradeRepository.saveTrade(eval, items, nowUtc = MintaraClock.nowEpochMillis())
                    }
                },
            )
        } else {
            item {
                PrintEstimatorCalculatorCard(
                    onSaveEstimate = { input, result ->
                        scope.launch {
                            deps.printEstimatorRepository.saveEstimate(
                                SavedPrintEstimate(
                                    id = IdGenerator.newUuid(),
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
                                nowUtc = MintaraClock.nowEpochMillis(),
                            )
                        }
                    },
                )
            }
            if (savedEstimates.isNotEmpty()) {
                item { MintaraSectionHeader(title = "Saved Estimates") }
                items(savedEstimates, key = { it.id }) { est ->
                    MintaraCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(est.title, style = MaterialTheme.typography.titleMedium)
                            Text(est.suggestedPrice.formatPlain(), style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Cost: ${est.totalCost.formatPlain()} • Profit: ${est.expectedProfit.formatPlain()} " +
                                "(${est.profitMarginBps / 100}% margin)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrintEstimatorCalculatorCard(
    onSaveEstimate: (PrintEstimateInput, app.mintara.domain.printestimator.PrintEstimateResult) -> Unit,
) {
    var title by remember { mutableStateOf("Custom Print") }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var spoolPriceStr by remember { mutableStateOf("24.00") }
    var gramsStr by remember { mutableStateOf("120") }
    var minutesStr by remember { mutableStateOf("180") }
    var failureModel by remember { mutableStateOf(FailureModel.ADDED_WASTE_PCT) }
    var pricingMode by remember { mutableStateOf(PricingMode.TARGET_MARKUP) }

    val computed = runCatching {
        val input = PrintEstimateInput(
            title = title,
            currency = currency,
            spoolWeightGrams = DecimalAmount.parse("1000"),
            spoolPrice = Money.parse(spoolPriceStr, currency),
            estimatedGrams = DecimalAmount.parse(gramsStr),
            printDurationMinutes = minutesStr.toIntOrNull() ?: 0,
            powerWatts = DecimalAmount.parse("200"),
            electricityPricePerKwh = DecimalAmount.parse("0.20"),
            wearCostPerHour = Money.parse("0.50", currency),
            failureModel = failureModel,
            failureRateBps = 1000L,
            pricingMode = pricingMode,
            targetRateBps = 4000L,
        )
        input to PrintCostCalculator.calculate(input)
    }.getOrNull()

    MintaraCard {
        Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Project title") })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.GBP).forEach { c ->
                    FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.code) })
                }
            }
            OutlinedTextField(
                value = spoolPriceStr,
                onValueChange = { spoolPriceStr = it },
                label = { Text("1kg Spool Price (${currency.code})") },
            )
            OutlinedTextField(value = gramsStr, onValueChange = { gramsStr = it }, label = { Text("Estimated Grams") })
            OutlinedTextField(value = minutesStr, onValueChange = { minutesStr = it }, label = { Text("Duration (minutes)") })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FailureModel.entries.forEach { fm ->
                    FilterChip(selected = failureModel == fm, onClick = { failureModel = fm }, label = { Text(fm.label) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PricingMode.entries.forEach { pm ->
                    FilterChip(selected = pricingMode == pm, onClick = { pricingMode = pm }, label = { Text(pm.label) })
                }
            }
            computed?.let { (input, res) ->
                Spacer(modifier = Modifier.height(MintaraSpacing.xs))
                MintaraStatusBadge(label = "Suggested: ${res.suggestedSellingPrice.formatPlain()}", tone = StatusTone.POSITIVE)
                Text(
                    "Filament: ${res.filamentCost.formatPlain()} • Power: ${res.electricityCost.formatPlain()} • " +
                        "Wear: ${res.printerWearCost.formatPlain()} • Failure: ${res.failureAllowance.formatPlain()}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Total Cost: ${res.totalEstimatedCost.formatPlain()} • Profit: ${res.expectedProfit.formatPlain()}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    res.assumptionsExplanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { onSaveEstimate(input, res) },
                    modifier = Modifier.defaultMinSize(minHeight = MintaraSpacing.minTouchTarget),
                ) { Text("Save Estimate") }
            }
        }
    }
}
