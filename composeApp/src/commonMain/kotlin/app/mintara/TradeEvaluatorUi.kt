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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraSectionHeader
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.trades.ItemCondition
import app.mintara.domain.trades.SavedTradeEvaluation
import app.mintara.domain.trades.TradeEvaluatorEngine
import app.mintara.domain.trades.TradeItemInput
import app.mintara.domain.trades.TradeSide
import app.mintara.domain.trades.TradeVerdict

internal fun LazyListScope.tradeEvaluatorTabItems(
    workspaceId: String,
    savedTrades: List<SavedTradeEvaluation>,
    onSaveTrade: (SavedTradeEvaluation, List<TradeItemInput>) -> Unit,
) {
    item {
        TradeEvaluatorCard(workspaceId = workspaceId, onSaveTrade = onSaveTrade)
    }
    if (savedTrades.isNotEmpty()) {
        item { MintaraSectionHeader(title = "Saved Trade Evaluations") }
        items(savedTrades, key = { it.id }) { trade ->
            MintaraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(trade.title, style = MaterialTheme.typography.titleMedium)
                    MintaraStatusBadge(label = trade.verdict.label, tone = verdictTone(trade.verdict))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Offered: ${trade.totalOffered.formatPlain()} • Received: ${trade.totalReceived.formatPlain()} " +
                        "(Diff: ${trade.difference.formatPlain()})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TradeEvaluatorCard(
    workspaceId: String,
    onSaveTrade: (SavedTradeEvaluation, List<TradeItemInput>) -> Unit,
) {
    var title by remember { mutableStateOf("Gear Trade") }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var offeredName by remember { mutableStateOf("Offered Item") }
    var offeredValueStr by remember { mutableStateOf("200.00") }
    var receivedName by remember { mutableStateOf("Received Item") }
    var receivedValueStr by remember { mutableStateOf("215.00") }

    val evaluated = runCatching {
        val offeredMoney = Money.parse(offeredValueStr, currency)
        val receivedMoney = Money.parse(receivedValueStr, currency)
        val items = listOf(
            TradeItemInput(offeredName.ifBlank { "Offered" }, TradeSide.OFFERED, ItemCondition.GOOD, offeredMoney),
            TradeItemInput(receivedName.ifBlank { "Received" }, TradeSide.RECEIVED, ItemCondition.GOOD, receivedMoney),
        )
        TradeEvaluatorEngine.evaluate(
            id = IdGenerator.newUuid(),
            workspaceId = workspaceId,
            title = title,
            currency = currency,
            items = items,
        ) to items
    }.getOrNull()

    MintaraCard {
        Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Trade title") })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.GBP).forEach { c ->
                    FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c.code) })
                }
            }
            OutlinedTextField(value = offeredName, onValueChange = { offeredName = it }, label = { Text("Item you offer") })
            OutlinedTextField(
                value = offeredValueStr,
                onValueChange = { offeredValueStr = it },
                label = { Text("Offered value (${currency.code})") },
            )
            OutlinedTextField(value = receivedName, onValueChange = { receivedName = it }, label = { Text("Item you receive") })
            OutlinedTextField(
                value = receivedValueStr,
                onValueChange = { receivedValueStr = it },
                label = { Text("Received value (${currency.code})") },
            )
            evaluated?.let { (eval, items) ->
                Spacer(modifier = Modifier.height(MintaraSpacing.xs))
                MintaraStatusBadge(label = eval.verdict.label, tone = verdictTone(eval.verdict))
                Text(
                    "Difference: ${eval.difference.formatPlain()} (${eval.percentageDifferenceBps / 100}%)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    eval.uncertaintyDisclosure,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { onSaveTrade(eval, items) },
                    modifier = Modifier.defaultMinSize(minHeight = MintaraSpacing.minTouchTarget),
                ) { Text("Save Evaluation") }
            }
        }
    }
}

private fun verdictTone(verdict: TradeVerdict): StatusTone = when (verdict) {
    TradeVerdict.FAVORABLE, TradeVerdict.SLIGHTLY_FAVORABLE -> StatusTone.POSITIVE
    TradeVerdict.BALANCED -> StatusTone.NEUTRAL
    TradeVerdict.SLIGHTLY_UNFAVORABLE -> StatusTone.WARNING
    TradeVerdict.UNFAVORABLE -> StatusTone.NEGATIVE
}
