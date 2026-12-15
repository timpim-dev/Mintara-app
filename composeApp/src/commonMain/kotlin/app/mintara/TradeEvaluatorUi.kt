package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.designsystem.components.GroupPosition
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.components.MintaraSectionHeader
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
    connectedAccount: ConnectedCloudAccount? = null,
    onOpenAccountAuth: () -> Unit = {},
    onSaveTrade: (SavedTradeEvaluation, List<TradeItemInput>) -> Unit,
) {
    item {
        TradeEvaluatorCard(workspaceId = workspaceId, onSaveTrade = onSaveTrade)
    }
    if (connectedAccount != null) {
        item {
            val aiEnabled = connectedAccount.limits.aiTradeEstimationEnabled
            MintaraGroupedCardRow(
                icon = if (aiEnabled) Icons.Outlined.AutoAwesome else Icons.Outlined.Lock,
                title = if (aiEnabled) "AI Product Price Estimation (Active)" else "AI Product Price Estimation",
                subtitle = if (aiEnabled) {
                    "Unlocked on ${connectedAccount.limits.tierName} • Ready for trade price estimates"
                } else {
                    "Locked on Free plan • Upgrade to Pro (Monthly/Yearly) or Self-Hosted"
                },
                position = GroupPosition.SINGLE,
                onClick = onOpenAccountAuth,
            )
        }
    }
    if (savedTrades.isNotEmpty()) {
        item { MintaraSectionHeader(title = "Saved Trade Evaluations") }
        items(savedTrades, key = { it.id }) { trade ->
            MintaraGroupedCardRow(
                icon = Icons.Outlined.CompareArrows,
                title = trade.title,
                subtitle = "${trade.verdict.label} • Diff: ${trade.difference.formatPlain()}",
                position = GroupPosition.SINGLE,
                trailing = {
                    Text(
                        "${trade.percentageDifferenceBps / 100}%",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    )
                },
            )
        }
    }
}

@Composable
private fun TradeEvaluatorCard(
    workspaceId: String,
    onSaveTrade: (SavedTradeEvaluation, List<TradeItemInput>) -> Unit,
) {
    val currencies = listOf(CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.GBP)
    var title by remember { mutableStateOf("Gear Trade") }
    var currency by remember { mutableStateOf(CurrencyCode.USD) }
    var offeredName by remember { mutableStateOf("Offered Item") }
    var offeredValueStr by remember { mutableStateOf("200.00") }
    var receivedName by remember { mutableStateOf("Received Item") }
    var receivedValueStr by remember { mutableStateOf("215.00") }

    val evaluated = remember(workspaceId, title, currency, offeredName, offeredValueStr, receivedName, receivedValueStr) {
        runCatching {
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
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        evaluated?.let { (eval, _) -> TradeVerdictHeroRow(eval) }
        MintaraCard {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                MintaraExpressiveSegmentedBar(
                    options = currencies.map { it.code },
                    selectedIndex = currencies.indexOf(currency),
                    onSelect = { idx -> currency = currencies[idx] },
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Trade title") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = offeredName,
                        onValueChange = { offeredName = it },
                        label = { Text("You offer") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = offeredValueStr,
                        onValueChange = { offeredValueStr = it },
                        label = { Text("Value (${currency.code})") },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = receivedName,
                        onValueChange = { receivedName = it },
                        label = { Text("You receive") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = receivedValueStr,
                        onValueChange = { receivedValueStr = it },
                        label = { Text("Value (${currency.code})") },
                        modifier = Modifier.weight(1f),
                    )
                }
                evaluated?.let { (eval, _) ->
                    Text(
                        eval.uncertaintyDisclosure,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        evaluated?.let { (eval, items) ->
            MintaraExpressiveCtaButton(
                label = "Save Trade Evaluation",
                icon = Icons.Outlined.Save,
                onClick = { onSaveTrade(eval, items) },
            )
        }
    }
}

@Composable
private fun TradeVerdictHeroRow(eval: SavedTradeEvaluation) {
    val (bg, fg) = verdictBentoColors(eval.verdict)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MintaraBentoTile(
            valueText = eval.difference.formatPlain(),
            label = eval.verdict.label,
            subtitle = "Offered ${eval.totalOffered.formatPlain()} vs ${eval.totalReceived.formatPlain()}",
            containerColor = bg,
            contentColor = fg,
            minHeight = 144.dp,
            modifier = Modifier.weight(1f),
        )
        MintaraScallopBadge(
            primaryText = "${eval.percentageDifferenceBps / 100}%",
            secondaryText = "Delta",
            size = 140.dp,
            lobes = 12,
        )
    }
}

private fun verdictBentoColors(verdict: TradeVerdict): Pair<Color, Color> = when (verdict) {
    TradeVerdict.FAVORABLE, TradeVerdict.SLIGHTLY_FAVORABLE -> Color(0xFF235205) to Color(0xFFD9F7A3)
    TradeVerdict.BALANCED -> Color(0xFF064C8C) to Color(0xFFEAF4FF)
    TradeVerdict.SLIGHTLY_UNFAVORABLE, TradeVerdict.UNFAVORABLE -> Color(0xFF8B3100) to Color(0xFFFFEDE4)
}
