package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.mintara.core.id.IdGenerator
import app.mintara.core.money.CurrencyCode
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
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.domain.trades.ItemCondition
import app.mintara.domain.trades.SavedTradeEvaluation
import app.mintara.domain.trades.TradeEvaluatorEngine
import app.mintara.domain.trades.TradeItemInput
import app.mintara.domain.trades.TradeSide
import app.mintara.domain.trades.TradeVerdict
import kotlinx.coroutines.launch

internal fun LazyListScope.tradeEvaluatorTabItems(
    workspaceId: String,
    deps: MintaraDependencies,
    savedTrades: List<SavedTradeEvaluation>,
    connectedAccount: ConnectedCloudAccount? = null,
    onOpenAccountAuth: () -> Unit = {},
) {
    item {
        TradeEvaluatorHostSection(
            workspaceId = workspaceId,
            deps = deps,
            savedTrades = savedTrades,
            connectedAccount = connectedAccount,
            onOpenAccountAuth = onOpenAccountAuth,
        )
    }
}

@Composable
private fun TradeEvaluatorHostSection(
    workspaceId: String,
    deps: MintaraDependencies,
    savedTrades: List<SavedTradeEvaluation>,
    connectedAccount: ConnectedCloudAccount?,
    onOpenAccountAuth: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var editingTrade by remember { mutableStateOf<SavedTradeEvaluation?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TradeEvaluatorCard(
            workspaceId = workspaceId,
            deps = deps,
            editingTrade = editingTrade,
            connectedAccount = connectedAccount,
            onOpenAccountAuth = onOpenAccountAuth,
            onCancelEdit = { editingTrade = null },
            onSaveOrUpdateTrade = { eval, items, isUpdate ->
                scope.launch {
                    val now = MintaraClock.nowEpochMillis()
                    if (isUpdate) {
                        deps.tradeRepository.updateTrade(eval, items, nowUtc = now)
                        editingTrade = null
                    } else {
                        deps.tradeRepository.saveTrade(eval, items, nowUtc = now)
                    }
                }
            },
        )

        if (savedTrades.isNotEmpty()) {
            MintaraSectionHeader(title = "Saved Trade Evaluations")
            savedTrades.forEach { trade ->
                MintaraGroupedCardRow(
                    icon = Icons.AutoMirrored.Outlined.CompareArrows,
                    title = trade.title,
                    subtitle = "${trade.verdict.label} • ${trade.totalOffered.formatPlain()} vs " +
                        trade.totalReceived.formatPlain(),
                    position = GroupPosition.SINGLE,
                    onClick = { editingTrade = trade },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${trade.percentageDifferenceBps / 100}%",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            )
                            IconButton(onClick = { editingTrade = trade }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit saved trade")
                            }
                            IconButton(
                                onClick = {
                                    if (editingTrade?.id == trade.id) editingTrade = null
                                    scope.launch { deps.tradeRepository.deleteTrade(workspaceId, trade.id, MintaraClock.nowEpochMillis()) }
                                },
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete saved trade")
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun TradeEvaluatorCard(
    workspaceId: String,
    deps: MintaraDependencies,
    editingTrade: SavedTradeEvaluation?,
    connectedAccount: ConnectedCloudAccount?,
    onOpenAccountAuth: () -> Unit,
    onCancelEdit: () -> Unit,
    onSaveOrUpdateTrade: (SavedTradeEvaluation, List<TradeItemInput>, Boolean) -> Unit,
) {
    val currencies = listOf(CurrencyCode.USD, CurrencyCode.EUR, CurrencyCode.GBP)
    var title by remember(editingTrade?.id) { mutableStateOf(editingTrade?.title ?: "Gear Trade") }
    var currency by remember(editingTrade?.id) { mutableStateOf(editingTrade?.currency ?: CurrencyCode.USD) }
    var offeredName by remember(editingTrade?.id) { mutableStateOf("Nintendo Switch OLED") }
    var offeredValueStr by remember(editingTrade?.id) {
        mutableStateOf(editingTrade?.totalOffered?.formatPlain()?.substringBefore(' ') ?: "200.00")
    }
    var receivedName by remember(editingTrade?.id) { mutableStateOf("Steam Deck 256GB") }
    var receivedValueStr by remember(editingTrade?.id) {
        mutableStateOf(editingTrade?.totalReceived?.formatPlain()?.substringBefore(' ') ?: "240.00")
    }

    val evaluated = remember(editingTrade?.id, workspaceId, title, currency, offeredName, offeredValueStr, receivedName, receivedValueStr) {
        runCatching {
            val offeredMoney = Money.parse(offeredValueStr, currency)
            val receivedMoney = Money.parse(receivedValueStr, currency)
            val items = listOf(
                TradeItemInput(offeredName.ifBlank { "Offered" }, TradeSide.OFFERED, ItemCondition.GOOD, offeredMoney),
                TradeItemInput(receivedName.ifBlank { "Received" }, TradeSide.RECEIVED, ItemCondition.GOOD, receivedMoney),
            )
            TradeEvaluatorEngine.evaluate(
                id = editingTrade?.id ?: IdGenerator.newUuid(),
                workspaceId = workspaceId,
                title = title,
                currency = currency,
                items = items,
            ) to items
        }.getOrNull()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        evaluated?.let { (eval, _) -> TradeVerdictHeroRow(eval) }
        AiProductEstimatorCard(
            deps = deps,
            input = AiEstimatorCardInput(
                currency = currency,
                offeredName = offeredName,
                offeredValueStr = offeredValueStr,
                receivedName = receivedName,
                receivedValueStr = receivedValueStr,
                connectedAccount = connectedAccount,
            ),
            onOpenAccountAuth = onOpenAccountAuth,
            onApplyOfferedPrice = { offeredValueStr = it },
            onApplyReceivedPrice = { receivedValueStr = it },
        )
        TradeInputsFormCard(
            currencies = currencies,
            currency = currency,
            title = title,
            offeredName = offeredName,
            offeredValueStr = offeredValueStr,
            receivedName = receivedName,
            receivedValueStr = receivedValueStr,
            disclosure = evaluated?.first?.uncertaintyDisclosure,
            onCurrencyChange = { currency = it },
            onTitleChange = { title = it },
            onOfferedChange = { n, v -> offeredName = n; offeredValueStr = v },
            onReceivedChange = { n, v -> receivedName = n; receivedValueStr = v },
        )
        evaluated?.let { (eval, items) ->
            val cta = if (editingTrade != null) "Update Saved Trade (${editingTrade.title})" else "Save Trade Evaluation"
            MintaraExpressiveCtaButton(
                label = cta,
                icon = Icons.Outlined.Save,
                onClick = { onSaveOrUpdateTrade(eval, items, editingTrade != null) },
            )
            if (editingTrade != null) {
                OutlinedButton(onClick = onCancelEdit, modifier = Modifier.fillMaxWidth()) { Text("Cancel Editing") }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TradeInputsFormCard(
    currencies: List<CurrencyCode>,
    currency: CurrencyCode,
    title: String,
    offeredName: String,
    offeredValueStr: String,
    receivedName: String,
    receivedValueStr: String,
    disclosure: String?,
    onCurrencyChange: (CurrencyCode) -> Unit,
    onTitleChange: (String) -> Unit,
    onOfferedChange: (String, String) -> Unit,
    onReceivedChange: (String, String) -> Unit,
) {
    MintaraCard {
        Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
            MintaraExpressiveSegmentedBar(
                options = currencies.map { it.code },
                selectedIndex = currencies.indexOf(currency).coerceAtLeast(0),
                onSelect = { idx -> onCurrencyChange(currencies[idx]) },
            )
            OutlinedTextField(
                value = title,
                onValueChange = onTitleChange,
                label = { Text("Trade title") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = offeredName,
                    onValueChange = { onOfferedChange(it, offeredValueStr) },
                    label = { Text("You offer (product)") },
                    modifier = Modifier.weight(1.2f),
                )
                OutlinedTextField(
                    value = offeredValueStr,
                    onValueChange = { onOfferedChange(offeredName, it) },
                    label = { Text("Value (${currency.code})") },
                    modifier = Modifier.weight(0.8f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = receivedName,
                    onValueChange = { onReceivedChange(it, receivedValueStr) },
                    label = { Text("You receive (product)") },
                    modifier = Modifier.weight(1.2f),
                )
                OutlinedTextField(
                    value = receivedValueStr,
                    onValueChange = { onReceivedChange(receivedName, it) },
                    label = { Text("Value (${currency.code})") },
                    modifier = Modifier.weight(0.8f),
                )
            }
            disclosure?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private data class AiEstimatorCardInput(
    val currency: CurrencyCode,
    val offeredName: String,
    val offeredValueStr: String,
    val receivedName: String,
    val receivedValueStr: String,
    val connectedAccount: ConnectedCloudAccount?,
)

@Composable
private fun AiProductEstimatorCard(
    deps: MintaraDependencies,
    input: AiEstimatorCardInput,
    onOpenAccountAuth: () -> Unit,
    onApplyOfferedPrice: (String) -> Unit,
    onApplyReceivedPrice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val conditions = listOf("MINT", "GOOD", "FAIR")
    var conditionIdx by remember { mutableStateOf(1) }
    var busy by remember { mutableStateOf(false) }
    var lastEstimate by remember { mutableStateOf<AiPriceEstimateDto?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val personalKey = remember(AuthSessionUiMemory.isAiKeyDialogOpen, AuthSessionUiMemory.hasPersonalAiKey) {
        deps.cloudSessionStore.getPersonalAiKey()
    }
    val unlocked = input.connectedAccount?.limits?.aiTradeEstimationEnabled == true || personalKey.isNotBlank()

    fun runEstimate(name: String, valStr: String, onApply: (String) -> Unit) {
        busy = true; err = null
        val baseMinor = runCatching { Money.parse(valStr, input.currency).minorUnits }.getOrDefault(15000L)
        scope.launch {
            AiTradePriceClient.estimateProductPrice(
                itemTitle = name,
                condition = conditions[conditionIdx],
                currency = input.currency,
                baselineMinor = baseMinor,
                connectedAccount = input.connectedAccount,
                personalApiKey = personalKey,
            ).onSuccess {
                lastEstimate = it
                onApply(it.formatMid(input.currency))
            }.onFailure { err = it.message }
            busy = false
        }
    }

    MintaraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "AI Product Price Estimator",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                )
                Text(
                    when {
                        personalKey.isNotBlank() -> "Using your encrypted device API key"
                        input.connectedAccount?.limits?.aiTradeEstimationEnabled == true ->
                            "Unlocked via ${input.connectedAccount.limits.tierName}"
                        else -> "Pro / Self-Hosted feature • Or add your own Gemini/OpenAI key"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = { AuthSessionUiMemory.isAiKeyDialogOpen = true }) {
                Icon(Icons.Outlined.Key, contentDescription = null)
                Text("  API Key")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (!unlocked) {
            OutlinedButton(onClick = onOpenAccountAuth, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Lock, contentDescription = null)
                Text("  Sign In to Pro / Self-Hosted or Add API Key")
            }
        } else {
            MintaraExpressiveSegmentedBar(
                options = listOf("Mint / Like New", "Good", "Fair / Used"),
                selectedIndex = conditionIdx,
                onSelect = { conditionIdx = it },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    onClick = { runEstimate(input.offeredName, input.offeredValueStr, onApplyOfferedPrice) },
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                    Text("  Offer Value")
                }
                Button(
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    onClick = { runEstimate(input.receivedName, input.receivedValueStr, onApplyReceivedPrice) },
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                    Text("  Receive Value")
                }
            }
            if (busy) {
                Spacer(modifier = Modifier.height(6.dp))
                MintaraStatusBadge(label = "Estimating live resale market price…", tone = StatusTone.NEUTRAL)
            }
            lastEstimate?.let { est ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "${est.itemTitle}: ${est.formatRange(input.currency)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(est.confidenceNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            err?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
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
