package app.mintara

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.AmbientShapeStyle
import app.mintara.designsystem.components.GroupPosition
import app.mintara.designsystem.components.MintaraAmbientBackground
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraExpressiveBarChart
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraLoadingState
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import app.mintara.designsystem.theme.AccentPalette
import app.mintara.designsystem.theme.LocalReducedMotion
import app.mintara.designsystem.theme.MintaraSpacing
import app.mintara.designsystem.theme.MintaraTheme
import app.mintara.designsystem.theme.MintaraThemeSettings
import app.mintara.designsystem.theme.ThemeMode
import app.mintara.domain.finance.LedgerAccountingEngine
import app.mintara.domain.model.Budget
import app.mintara.domain.model.Category
import app.mintara.domain.model.FinancialAccount
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.LocalWorkspace
import app.mintara.domain.model.ScheduledIncome
import app.mintara.domain.model.TransactionKind
import app.mintara.domain.subscriptions.Subscription
import app.mintara.domain.subscriptions.SubscriptionCandidate
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mintara.composeapp.generated.resources.Res
import mintara.composeapp.generated.resources.mintara_logo
import org.jetbrains.compose.resources.painterResource

@Immutable
data class WorkspaceFinanceState(
    val workspace: LocalWorkspace,
    val accounts: List<FinancialAccount>,
    val categories: List<Category>,
    val transactions: List<LedgerTransaction>,
    val budgets: List<Budget>,
    val scheduledIncomes: List<ScheduledIncome> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    val subscriptionCandidates: List<SubscriptionCandidate> = emptyList(),
)

enum class MintaraDestination(
    val label: String,
    val icon: ImageVector,
    val contentDescription: String,
) {
    HOME("Home", Icons.Outlined.Home, "Home dashboard"),
    MONEY("Money", Icons.Outlined.AccountBalanceWallet, "Accounts, transactions, budgets, and subscriptions"),
    WORK("Work", Icons.Outlined.WorkOutline, "Commissions and money owed"),
    TOOLS("Tools", Icons.Outlined.Build, "3D print estimator and trade evaluator"),
    SETTINGS("Settings", Icons.Outlined.Settings, "Appearance, local storage, and sync settings"),
}

@Suppress("LongMethod")
@Composable
fun MintaraApp(
    deps: MintaraDependencies,
    onRequestNotificationPermission: () -> Unit = {},
) {
    remember(deps) { PrivacyPreferencesStore.loadIntoMemory(deps.keyStore) }
    var workspace by remember { mutableStateOf<LocalWorkspace?>(null) }
    var privacyMode by remember { mutableStateOf(false) }
    var ambientStyle by remember { mutableStateOf(AmbientShapeStyle.SCALLOPS) }
    var connectedAccount by remember(deps) {
        mutableStateOf(AuthSessionUiMemory.cachedAccount ?: deps.cloudSessionStore.loadImmediate())
    }
    val scope = rememberCoroutineScope()

    LaunchedEffect(deps) {
        val ws = deps.workspaceRepository.getOrCreateDefaultWorkspace(nowUtc = MintaraClock.nowEpochMillis())
        workspace = ws
        connectedAccount = syncRestoredCloudSession(deps, ws.id, connectedAccount)
    }

    val observedWs by deps.workspaceRepository.observeWorkspace().collectAsState(initial = workspace)
    val activeWs = observedWs ?: workspace

    val themeSettings = activeWs?.let {
        MintaraThemeSettings(
            themeMode = runCatching { ThemeMode.valueOf(it.themeMode) }.getOrDefault(ThemeMode.SYSTEM),
            accentPalette = runCatching { AccentPalette.valueOf(it.accentPalette) }.getOrDefault(AccentPalette.MINT_SAGE),
            dynamicColorEnabled = it.dynamicColorEnabled,
            reducedMotion = it.reducedMotion,
        )
    } ?: MintaraThemeSettings()

    val strings = resolveStrings(AuthSessionUiMemory.appLanguage)
    MintaraTheme(settings = themeSettings) {
        CompositionLocalProvider(LocalStrings provides strings) {
            if (activeWs == null) {
                Scaffold(containerColor = MaterialTheme.colorScheme.surface) { padding ->
                    Column(modifier = Modifier.padding(padding).padding(MintaraSpacing.lg)) {
                        MintaraLoadingState("Initializing local workspace…")
                    }
                }
                return@CompositionLocalProvider
            }

        val financeState = rememberWorkspaceFinanceState(activeWs, deps)
        MintaraBackgroundEventMonitor(
            workspaceId = activeWs.id,
            deps = deps,
            financeState = financeState,
            connectedAccount = connectedAccount,
            onStorageUpdated = { newUsedBytes ->
                val cur = connectedAccount ?: return@MintaraBackgroundEventMonitor
                if (cur.storageUsedBytes != newUsedBytes) {
                    val updated = cur.copy(storageUsedBytes = newUsedBytes)
                    connectedAccount = updated
                    scope.launch { deps.cloudSessionStore.save(activeWs.id, updated) }
                }
            },
        )
        val onThemeChange: (MintaraThemeSettings) -> Unit = { updated ->
            scope.launch {
                deps.workspaceRepository.updatePreferences(
                    workspaceId = activeWs.id,
                    defaultCurrencyCode = activeWs.defaultCurrency.code,
                    themeMode = updated.themeMode.name,
                    accentPalette = updated.accentPalette.name,
                    dynamicColorEnabled = updated.dynamicColorEnabled,
                    reducedMotion = updated.reducedMotion,
                    nowUtc = MintaraClock.nowEpochMillis(),
                )
            }
        }
        val onAccountChange: (ConnectedCloudAccount?) -> Unit = { updatedAccount ->
            connectedAccount = updatedAccount
            scope.launch {
                if (updatedAccount == null) {
                    deps.cloudSessionStore.clear(activeWs.id)
                } else {
                    deps.cloudSessionStore.save(activeWs.id, updatedAccount)
                }
            }
        }
        val appearance = AppearanceHostState(
            themeSettings = themeSettings,
            privacyMode = privacyMode,
            ambientStyle = ambientStyle,
            connectedAccount = connectedAccount,
            onAmbientStyleChange = { ambientStyle = it },
            onTogglePrivacy = { privacyMode = !privacyMode },
            onThemeSettingsChange = onThemeChange,
            onOpenAccountAuth = { AuthSessionUiMemory.isAuthDialogOpen = true },
            onAccountChange = onAccountChange,
        )

        if (!AuthSessionUiMemory.onboardingCompleted) {
            MintaraOnboardingScreen(
                keyStore = deps.keyStore,
                themeSettings = themeSettings,
                ambientStyle = ambientStyle,
                onThemeSettingsChange = onThemeChange,
                onAmbientStyleChange = { ambientStyle = it },
                onRequestNotificationPermission = onRequestNotificationPermission,
                onOpenAccountAuth = { AuthSessionUiMemory.isAuthDialogOpen = true },
                onComplete = { PrivacyPreferencesStore.setOnboardingCompleted(deps.keyStore, true) },
            )
        } else {
            AdaptiveAppScaffold(
                currentDestination = AuthSessionUiMemory.currentDestination,
                onNavigate = { AuthSessionUiMemory.currentDestination = it },
            ) { modifier ->
                Box(modifier = modifier.fillMaxSize()) {
                    MintaraDestinationHost(
                        destination = AuthSessionUiMemory.currentDestination,
                        financeState = financeState,
                        deps = deps,
                        appearance = appearance,
                        onNavigate = { AuthSessionUiMemory.currentDestination = it },
                    )
                }
            }
        }

        MintaraModalOverlays(
            workspaceId = activeWs.id,
            deps = deps,
            connectedAccount = connectedAccount,
            onAccountChange = onAccountChange,
        )
        if (AuthSessionUiMemory.onboardingCompleted) {
            GitHubStarPromptHost(keyStore = deps.keyStore)
        }
        }
    }
}

@Composable
private fun MintaraModalOverlays(
    workspaceId: String,
    deps: MintaraDependencies,
    connectedAccount: ConnectedCloudAccount?,
    onAccountChange: (ConnectedCloudAccount?) -> Unit,
) {
    if (AuthSessionUiMemory.isProSheetOpen) {
        MintaraProAndUsageScreen(
            workspaceId = workspaceId,
            deps = deps,
            connectedAccount = connectedAccount,
            initialTab = AuthSessionUiMemory.proSheetInitialTab,
            onClose = { AuthSessionUiMemory.isProSheetOpen = false },
            onOpenAuth = { AuthSessionUiMemory.isAuthDialogOpen = true },
        )
    }
    if (AuthSessionUiMemory.isAuthDialogOpen) {
        CloudAccountAuthDialog(
            connectedAccount = connectedAccount,
            onDismiss = { AuthSessionUiMemory.isAuthDialogOpen = false },
            onAccountChange = onAccountChange,
        )
    }
}

@Suppress("CyclomaticComplexMethod", "LongMethod")
@Composable
private fun MintaraBackgroundEventMonitor(
    workspaceId: String,
    deps: MintaraDependencies,
    financeState: WorkspaceFinanceState,
    connectedAccount: ConnectedCloudAccount?,
    onStorageUpdated: (Long) -> Unit = {},
) {
    val commissions by deps.commissionRepository.observeCommissions(workspaceId).collectAsState(initial = emptyList())
    val commissionLinks by deps.commissionRepository.observeLinks(workspaceId).collectAsState(initial = emptyList())
    val debts by deps.debtRepository.observeDebts(workspaceId).collectAsState(initial = emptyList())
    val repayments by deps.debtRepository.observeRepayments(workspaceId).collectAsState(initial = emptyList())
    val debtSchedules by deps.debtRepository.observeSchedules(workspaceId).collectAsState(initial = emptyMap())
    val filaments by deps.printEstimatorRepository.observeFilaments(workspaceId).collectAsState(initial = emptyList())
    val printerProfiles by deps.printEstimatorRepository.observePrinterProfiles(workspaceId).collectAsState(initial = emptyList())
    val printEstimates by deps.printEstimatorRepository.observeEstimates(workspaceId).collectAsState(initial = emptyList())
    val trades by deps.tradeRepository.observeTrades(workspaceId).collectAsState(initial = emptyList())
    var restoreCompletedForKey by remember(connectedAccount?.accessToken, workspaceId) { mutableStateOf(false) }

    // Flush any pending opt-in crash summary captured during the previous run
    LaunchedEffect(deps.keyStore, AuthSessionUiMemory.crashReportsEnabled) {
        if (!AuthSessionUiMemory.crashReportsEnabled) return@LaunchedEffect
        val pending = PrivacyPreferencesStore.consumePendingCrashSummary(deps.keyStore)
            ?: return@LaunchedEffect
        AnonymousCrashReporter.sendAnonymousReport(
            enabled = true,
            continent = AuthSessionUiMemory.userContinent,
            summary = pending,
            apiBaseUrl = connectedAccount?.apiBaseUrl ?: DEFAULT_MINTARA_CLOUD_API_URL,
        )
    }

    // Auto-restore 100% E2EE workspace backup on fresh install / new device login
    LaunchedEffect(connectedAccount?.accessToken, workspaceId) {
        val acc = connectedAccount ?: return@LaunchedEffect
        val m = deps.database.mintaraQueries
        val c = deps.database.commissionsQueries
        val d = deps.database.debtsQueries
        val p = deps.database.printEstimatorQueries
        val t = deps.database.tradesQueries
        val hasLocalData = m.selectTransactionsByWorkspace(workspaceId).executeAsList().isNotEmpty() ||
            m.selectBudgets(workspaceId).executeAsList().isNotEmpty() ||
            m.selectScheduledIncomes(workspaceId).executeAsList().isNotEmpty() ||
            deps.database.subscriptionsQueries.selectSubscriptions(workspaceId).executeAsList().isNotEmpty() ||
            c.selectCommissions(workspaceId).executeAsList().isNotEmpty() ||
            c.selectLocalCommissionLinks(workspaceId).executeAsList().isNotEmpty() ||
            d.selectDebts(workspaceId).executeAsList().isNotEmpty() ||
            p.selectPrintEstimates(workspaceId).executeAsList().isNotEmpty() ||
            t.selectTrades(workspaceId).executeAsList().isNotEmpty()
        if (!hasLocalData) {
            CloudEncryptedBackupClient.restoreEncryptedBackup(acc, deps, workspaceId)
                .onSuccess { restoredCount ->
                    if (restoredCount > 0) {
                        val restoredMsgIds = c.selectCommissions(workspaceId).executeAsList().flatMap { comm ->
                            c.selectCommissionMessages(workspaceId, comm.id).executeAsList()
                        }.map { "msg-${it.id}" }
                        NotifiedEventHistoryStore.seedAll(deps.keyStore, restoredMsgIds)
                    }
                }
        }
        restoreCompletedForKey = true
    }

    // Auto-backup 100% of workspace encrypted client-side whenever data changes
    LaunchedEffect(
        connectedAccount?.accessToken,
        workspaceId,
        restoreCompletedForKey,
        financeState,
        commissions,
        commissionLinks,
        debts,
        repayments,
        debtSchedules,
        filaments,
        printerProfiles,
        printEstimates,
        trades,
    ) {
        val acc = connectedAccount ?: return@LaunchedEffect
        if (!restoreCompletedForKey) return@LaunchedEffect
        kotlinx.coroutines.delay(1_800L)
        CloudEncryptedBackupClient.uploadEncryptedBackup(acc, deps, workspaceId)
            .onSuccess { newBytes -> onStorageUpdated(newBytes) }
    }

    // Process due scheduled incomes & budget threshold alerts
    LaunchedEffect(financeState.scheduledIncomes, financeState.budgets, financeState.transactions.size) {
        val now = MintaraClock.nowEpochMillis()
        financeState.scheduledIncomes
            .filter { it.isActive && it.nextCreditAtUtc <= now }
            .forEach { inc ->
                if (inc.autoDeposit) {
                    val tx = deps.financeRepository.collectScheduledIncomeNow(workspaceId, inc.id, now)
                    if (tx != null && NotifiedEventHistoryStore.markNotified(deps.keyStore, "inc-${inc.id}-${inc.nextCreditAtUtc}")) {
                        MintaraNotifier.notify(
                            id = ("inc-${inc.id}").hashCode(),
                            channel = MintaraNotificationChannel.FINANCE,
                            title = "Scheduled Income Deposited",
                            body = "+${inc.amount.formatPlain()} (${inc.title}) credited automatically.",
                        )
                    }
                } else if (NotifiedEventHistoryStore.markNotified(deps.keyStore, "inc-due-${inc.id}-${inc.nextCreditAtUtc}")) {
                    MintaraNotifier.notify(
                        id = ("inc-due-${inc.id}").hashCode(),
                        channel = MintaraNotificationChannel.FINANCE,
                        title = "Scheduled Income Ready",
                        body = "${inc.title} (+${inc.amount.formatPlain()}) is due to collect.",
                    )
                }
            }

        financeState.budgets.forEach { budget ->
            val progress = LedgerAccountingEngine.evaluateBudget(budget, financeState.transactions, nowUtc = now)
            val overKey = "budget-over-${budget.id}-${progress.cycleIndex}"
            val warnKey = "budget-warn-${budget.id}-${progress.cycleIndex}"
            if (progress.isOverspent && NotifiedEventHistoryStore.markNotified(deps.keyStore, overKey)) {
                MintaraNotifier.notify(
                    id = ("budget-over-${budget.id}").hashCode(),
                    channel = MintaraNotificationChannel.FINANCE,
                    title = "Budget Exceeded: ${budget.name}",
                    body = "Spent ${progress.spent.formatPlain()} of ${budget.limit.formatPlain()} (${budget.cadenceLabel}).",
                )
            } else if (
                progress.isAlertThresholdReached &&
                NotifiedEventHistoryStore.markNotified(deps.keyStore, warnKey)
            ) {
                MintaraNotifier.notify(
                    id = ("budget-warn-${budget.id}").hashCode(),
                    channel = MintaraNotificationChannel.FINANCE,
                    title = "Budget Alert: ${budget.name}",
                    body = "${progress.remaining.formatPlain()} left • ${progress.daysRemaining}d remaining.",
                )
            }
        }
    }

    // Poll cloud for new commission requests & new client messages every 18s while connected
    LaunchedEffect(connectedAccount?.accessToken, workspaceId) {
        val acc = connectedAccount ?: return@LaunchedEffect
        while (isActive) {
            val existingIds = commissions.map { it.id }.toSet()
            val imported = CommissionCloudSyncClient.pullRemoteSubmissions(
                account = acc,
                workspaceId = workspaceId,
                repository = deps.commissionRepository,
                existingIds = existingIds,
                nowUtc = MintaraClock.nowEpochMillis(),
            )
            if (imported > 0) {
                MintaraNotifier.notify(
                    id = ("new-comm-${MintaraClock.nowEpochMillis()}").hashCode(),
                    channel = MintaraNotificationChannel.COMMISSIONS,
                    title = "New Commission Request",
                    body = "$imported new commission request(s) received.",
                )
            }
            commissions.filter { it.id.startsWith("web-") }.forEach { comm ->
                val newlyPulled = CommissionCloudSyncClient.pullRemoteMessages(
                    account = acc,
                    workspaceId = workspaceId,
                    commissionId = comm.id,
                    repository = deps.commissionRepository,
                )
                newlyPulled.filter { it.senderRole == "CLIENT" && !it.body.startsWith("[Order Embed]") }
                    .forEach { msg ->
                        if (NotifiedEventHistoryStore.markNotified(deps.keyStore, "msg-${msg.messageId}")) {
                            MintaraNotifier.notify(
                                id = msg.messageId.hashCode(),
                                channel = MintaraNotificationChannel.COMMISSIONS,
                                title = "Message from ${comm.clientName}",
                                body = msg.body,
                            )
                        }
                    }
            }
            delay(18_000L)
        }
    }
}

private suspend fun syncRestoredCloudSession(
    deps: MintaraDependencies,
    workspaceId: String,
    current: ConnectedCloudAccount?,
): ConnectedCloudAccount? {
    val restored = current ?: deps.cloudSessionStore.loadImmediate() ?: return null
    return when (val refreshed = CloudAuthClient.refreshAccount(restored)) {
        is SessionRefreshOutcome.Updated -> {
            deps.cloudSessionStore.save(workspaceId, refreshed.account)
            refreshed.account
        }
        SessionRefreshOutcome.Unauthorized -> {
            deps.cloudSessionStore.clear(workspaceId)
            null
        }
        SessionRefreshOutcome.OfflineOrUnchanged -> restored
    }
}

@Composable
private fun rememberWorkspaceFinanceState(
    activeWs: LocalWorkspace,
    deps: MintaraDependencies,
): WorkspaceFinanceState {
    val accounts by deps.financeRepository.observeAccounts(activeWs.id).collectAsState(initial = emptyList())
    val categories by deps.financeRepository.observeCategories(activeWs.id).collectAsState(initial = emptyList())
    val transactions by deps.financeRepository.observeTransactions(activeWs.id).collectAsState(initial = emptyList())
    val budgets by deps.financeRepository.observeBudgets(activeWs.id).collectAsState(initial = emptyList())
    val scheduledIncomes by deps.financeRepository.observeScheduledIncomes(activeWs.id).collectAsState(initial = emptyList())
    val subscriptions by deps.subscriptionRepository.observeSubscriptions(activeWs.id).collectAsState(initial = emptyList())
    val candidates by deps.subscriptionRepository.observePendingCandidates(activeWs.id).collectAsState(initial = emptyList())
    return remember(activeWs, accounts, categories, transactions, budgets, scheduledIncomes, subscriptions, candidates) {
        WorkspaceFinanceState(
            workspace = activeWs,
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            budgets = budgets,
            scheduledIncomes = scheduledIncomes,
            subscriptions = subscriptions,
            subscriptionCandidates = candidates,
        )
    }
}

@Composable
private fun AdaptiveAppScaffold(
    currentDestination: MintaraDestination,
    onNavigate: (MintaraDestination) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= 600.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Spacer(modifier = Modifier.height(MintaraSpacing.lg))
                    MintaraDestination.entries.forEach { destination ->
                        val str = LocalStrings.current
                        val localizedLabel = when (destination) {
                            MintaraDestination.HOME -> str.navHome
                            MintaraDestination.MONEY -> str.navMoney
                            MintaraDestination.WORK -> str.navWork
                            MintaraDestination.TOOLS -> str.navTools
                            MintaraDestination.SETTINGS -> str.navSettings
                        }
                        NavigationRailItem(
                            selected = currentDestination == destination,
                            onClick = { onNavigate(destination) },
                            icon = { Icon(destination.icon, contentDescription = localizedLabel) },
                            label = { Text(localizedLabel) },
                        )
                    }
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.surface,
                ) { innerPadding -> content(Modifier.padding(innerPadding)) }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.surface,
                bottomBar = {
                    MintaraFloatingNavBar(
                        currentDestination = currentDestination,
                        onNavigate = onNavigate,
                    )
                },
            ) { innerPadding -> content(Modifier.padding(innerPadding)) }
        }
    }
}

@Composable
private fun MintaraFloatingNavBar(
    currentDestination: MintaraDestination,
    onNavigate: (MintaraDestination) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val str = LocalStrings.current
                MintaraDestination.entries.forEach { destination ->
                    val localizedLabel = when (destination) {
                        MintaraDestination.HOME -> str.navHome
                        MintaraDestination.MONEY -> str.navMoney
                        MintaraDestination.WORK -> str.navWork
                        MintaraDestination.TOOLS -> str.navTools
                        MintaraDestination.SETTINGS -> str.navSettings
                    }
                    val selected = currentDestination == destination
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        animationSpec = if (reducedMotion) tween(0) else spring(stiffness = Spring.StiffnessMediumLow),
                        label = "nav_pill_${destination.name}",
                    )
                    val iconTint = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onNavigate(destination) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(percent = 50))
                                .background(pillColor)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.contentDescription,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = localizedLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Immutable
private data class AppearanceHostState(
    val themeSettings: MintaraThemeSettings,
    val privacyMode: Boolean,
    val ambientStyle: AmbientShapeStyle,
    val connectedAccount: ConnectedCloudAccount?,
    val onAmbientStyleChange: (AmbientShapeStyle) -> Unit,
    val onTogglePrivacy: () -> Unit,
    val onThemeSettingsChange: (MintaraThemeSettings) -> Unit,
    val onOpenAccountAuth: () -> Unit,
    val onAccountChange: (ConnectedCloudAccount?) -> Unit,
)

@Composable
private fun MintaraDestinationHost(
    destination: MintaraDestination,
    financeState: WorkspaceFinanceState,
    deps: MintaraDependencies,
    appearance: AppearanceHostState,
    onNavigate: (MintaraDestination) -> Unit,
) {
    when (destination) {
        MintaraDestination.HOME -> MintaraAmbientBackground(style = appearance.ambientStyle) {
            DashboardScreen(
                state = financeState,
                privacyMode = appearance.privacyMode,
                connectedAccount = appearance.connectedAccount,
                onTogglePrivacy = appearance.onTogglePrivacy,
                onOpenAccountAuth = appearance.onOpenAccountAuth,
                onNavigate = onNavigate,
            )
        }
        MintaraDestination.MONEY -> MoneyFeatureScreen(
            state = financeState,
            repository = deps.financeRepository,
            subscriptionRepository = deps.subscriptionRepository,
        )
        MintaraDestination.WORK -> WorkFeatureScreen(
            workspaceId = financeState.workspace.id,
            deps = deps,
            connectedAccount = appearance.connectedAccount,
            onOpenAccountAuth = appearance.onOpenAccountAuth,
        )
        MintaraDestination.TOOLS -> ToolsFeatureScreen(
            workspaceId = financeState.workspace.id,
            deps = deps,
            connectedAccount = appearance.connectedAccount,
        )
        MintaraDestination.SETTINGS -> SettingsShellScreen(
            appearance = appearance,
            keyStore = deps.keyStore,
            deps = deps,
            workspaceId = financeState.workspace.id,
        )
    }
}

@Composable
private fun DashboardScreen(
    state: WorkspaceFinanceState,
    privacyMode: Boolean,
    connectedAccount: ConnectedCloudAccount?,
    onTogglePrivacy: () -> Unit,
    onOpenAccountAuth: () -> Unit,
    onNavigate: (MintaraDestination) -> Unit,
) {
    val reconciled = remember(state.accounts, state.transactions) {
        state.accounts.map { LedgerAccountingEngine.reconcileAccount(it, state.transactions) }
    }
    val balancesByCurrency = remember(reconciled) {
        LedgerAccountingEngine.totalBalancesByCurrency(reconciled)
    }
    val periodSummaries = remember(state.transactions) {
        LedgerAccountingEngine.summarizePeriodByCurrency(
            transactions = state.transactions,
            startUtcInclusive = 0L,
            endUtcInclusive = Long.MAX_VALUE,
        )
    }
    fun mask(value: String): String = if (privacyMode) "••••" else value

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "top_bar", contentType = "top_bar") {
            DashboardTopBrandBar(
                privacyMode = privacyMode,
                isSignedIn = connectedAccount != null,
                isPro = connectedAccount?.isProOrSelfHosted == true,
                onOpenPro = { AuthSessionUiMemory.openProUpgrade() },
                onTogglePrivacy = onTogglePrivacy,
                onOpenAccountAuth = onOpenAccountAuth,
                onOpenSettings = { onNavigate(MintaraDestination.SETTINGS) },
            )
        }
        item(key = "hero_balance", contentType = "hero_balance") {
            DashboardHeroBalanceCard(
                accountCount = state.accounts.size,
                balancesByCurrency = balancesByCurrency,
                mask = ::mask,
                onClick = { onNavigate(MintaraDestination.MONEY) },
            )
        }
        item(key = "spent_and_entries", contentType = "spent_and_entries") {
            val str = LocalStrings.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val primarySummary = periodSummaries.values.firstOrNull()
                MintaraBentoTile(
                    valueText = primarySummary?.let { mask(it.totalExpenses.formatPlain()) } ?: mask("0.00"),
                    label = str.totalSpent,
                    subtitle = str.transfersExcluded,
                    containerColor = Color(0xFFEAE7DC),
                    contentColor = Color(0xFF1A1C16),
                    minHeight = 148.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MintaraDestination.MONEY) },
                )
                MintaraScallopBadge(
                    primaryText = state.transactions.size.toString(),
                    secondaryText = str.entries,
                    size = 144.dp,
                    lobes = 12,
                )
            }
        }
        item(key = "quick_bento", contentType = "quick_bento") {
            DashboardQuickBentoRow(
                budgetsCount = state.budgets.size,
                subscriptionsCount = state.subscriptions.size,
                isSignedIn = connectedAccount != null,
                onNavigate = onNavigate,
            )
        }
        item(key = "activity_pulse", contentType = "activity_pulse") {
            DashboardActivityPulseCard(
                transactions = state.transactions,
                onOpenMoney = { onNavigate(MintaraDestination.MONEY) },
            )
        }
        item(key = "open_ledger_cta", contentType = "open_ledger_cta") {
            val str = LocalStrings.current
            MintaraExpressiveCtaButton(
                label = if (state.accounts.isEmpty()) str.addFirstAccountCta else str.openLedgerCta,
                icon = Icons.Outlined.Add,
                onClick = { onNavigate(MintaraDestination.MONEY) },
            )
        }
    }
}

@Composable
private fun DashboardQuickBentoRow(
    budgetsCount: Int,
    subscriptionsCount: Int,
    isSignedIn: Boolean,
    onNavigate: (MintaraDestination) -> Unit,
) {
    val str = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MintaraBentoTile(
            valueText = budgetsCount.toString(),
            label = str.budgets,
            subtitle = "$subscriptionsCount ${str.recurringSuffix}",
            containerColor = Color(0xFF064C8C),
            contentColor = Color(0xFFEAF4FF),
            minHeight = 140.dp,
            modifier = Modifier.weight(1f),
            onClick = { onNavigate(MintaraDestination.MONEY) },
        )
        MintaraBentoTile(
            valueText = str.navWork,
            label = str.commissions,
            subtitle = if (isSignedIn) str.linksChatStatus else str.localCommissions,
            containerColor = Color(0xFF8B3100),
            contentColor = Color(0xFFFFEDE4),
            minHeight = 140.dp,
            modifier = Modifier.weight(1f),
            onClick = { onNavigate(MintaraDestination.WORK) },
        )
    }
}

private data class DailyActivityBucket(
    val label: String,
    val totalCount: Int,
    val incomeCount: Int,
    val expenseCount: Int,
)

@Composable
private fun DashboardActivityPulseCard(
    transactions: List<LedgerTransaction>,
    onOpenMoney: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val buckets = remember(transactions) {
        val msPerDay = 86_400_000L
        val todayDay = MintaraClock.nowEpochMillis() / msPerDay
        val shortLabels = listOf("-6d", "-5d", "-4d", "-3d", "-2d", "Yest", "Today")
        (6 downTo 0).mapIndexed { index, daysAgo ->
            val targetDay = todayDay - daysAgo
            val dayTxs = transactions.filter { (it.occurredAtUtc / msPerDay) == targetDay }
            DailyActivityBucket(
                label = shortLabels[index],
                totalCount = dayTxs.size,
                incomeCount = dayTxs.count { it.kind == TransactionKind.INCOME },
                expenseCount = dayTxs.count { it.kind == TransactionKind.EXPENSE },
            )
        }
    }
    val weekTotal = remember(buckets) { buckets.sumOf { it.totalCount } }
    val maxDayCount = remember(buckets) { buckets.maxOfOrNull { it.totalCount } ?: 0 }
    val fractions = remember(buckets, maxDayCount) {
        if (maxDayCount == 0) {
            List(buckets.size) { 0f }
        } else {
            buckets.map { it.totalCount.toFloat() / maxDayCount.toFloat() }
        }
    }

    MintaraCard(
        modifier = Modifier
            .clip(RoundedCornerShape(28.dp))
            .clickable { expanded = !expanded },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = LocalStrings.current.activityPulse,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "${LocalStrings.current.last7DaysLabel} • $weekTotal",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse activity pulse" else "Expand activity pulse",
            )
        }
        MintaraExpressiveBarChart(
            labels = buckets.map { it.label },
            fractions = fractions,
        )
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (weekTotal == 0) {
                    Text(
                        text = "No transactions recorded in the last 7 days. Add an account and log an entry to track real daily activity.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MintaraExpressiveCtaButton(
                        label = "Log First Entry",
                        icon = Icons.Outlined.Add,
                        onClick = onOpenMoney,
                    )
                } else {
                    buckets.reversed().forEach { day ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(day.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "${day.totalCount} total (${day.incomeCount} in • ${day.expenseCount} out)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeroBalanceCard(
    accountCount: Int,
    balancesByCurrency: Map<CurrencyCode, Money>,
    mask: (String) -> String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 164.dp)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            val str = LocalStrings.current
            MintaraStatusBadge(
                label = if (accountCount == 0) "Local • Offline" else "$accountCount ${str.activeAccounts}",
                tone = StatusTone.POSITIVE,
            )
            Spacer(modifier = Modifier.height(14.dp))
            if (balancesByCurrency.isEmpty()) {
                Text(
                    text = mask("0.00"),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 44.sp,
                        lineHeight = 48.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                )
                Text(
                    text = "Reconciled total • Tap to create your first account",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                balancesByCurrency.values.forEach { total ->
                    Text(
                        text = mask(total.formatPlain()),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 40.sp,
                            lineHeight = 44.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                    )
                }
                Text(text = "Reconciled balance by currency", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun DashboardTopBrandBar(
    privacyMode: Boolean,
    isSignedIn: Boolean,
    isPro: Boolean,
    onOpenPro: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onOpenAccountAuth: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(Res.drawable.mintara_logo),
                        contentDescription = "Mintara logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Mintara",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MintaraTopCrownButton(
                isPro = isPro,
                onClick = onOpenPro,
            )
            Surface(
                shape = CircleShape,
                color = if (isSignedIn) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
            ) {
                IconButton(onClick = onOpenAccountAuth) {
                    Icon(
                        imageVector = if (isSignedIn) Icons.Outlined.CloudDone else Icons.Outlined.AccountCircle,
                        contentDescription = if (isSignedIn) "Manage connected account" else "Sign in or create account",
                    )
                }
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                IconButton(onClick = onTogglePrivacy) {
                    Icon(
                        imageVector = if (privacyMode) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (privacyMode) "Show financial values" else "Hide financial values",
                    )
                }
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Open settings")
                }
            }
        }
    }
}

@Suppress("LongMethod")
@Composable
private fun SettingsShellScreen(
    appearance: AppearanceHostState,
    keyStore: app.mintara.database.SecureKeyStore?,
    deps: MintaraDependencies,
    workspaceId: String,
) {
    var showAbout by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    if (showAbout) {
        AboutMintaraScreen(onBack = { showAbout = false })
        return
    }
    val settings = appearance.themeSettings
    val str = LocalStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = str.settingsTitle,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, fontWeight = FontWeight.ExtraBold),
                )
                MintaraTopCrownButton(
                    isPro = appearance.connectedAccount?.isProOrSelfHosted == true,
                    onClick = { AuthSessionUiMemory.openProUpgrade() },
                )
            }
        }
        item {
            AccountSummarySettingsCard(
                connectedAccount = appearance.connectedAccount,
                onOpenAuthDialog = appearance.onOpenAccountAuth,
                onAccountChange = appearance.onAccountChange,
            )
        }
        item {
            MintaraCard {
                Text(
                    text = str.languageTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = str.languageSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                MintaraExpressiveSegmentedBar(
                    options = AppLanguage.entries.map { it.label },
                    selectedIndex = AppLanguage.entries.indexOf(AuthSessionUiMemory.appLanguage),
                    onSelect = { idx -> AuthSessionUiMemory.appLanguage = AppLanguage.entries[idx] },
                )
            }
        }
        item { AppearanceSettingsCard(settings = settings, onSettingsChange = appearance.onThemeSettingsChange) }
        item {
            MintaraCard {
                Text(
                    text = str.ambientShapesTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = str.ambientShapesSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                MintaraExpressiveSegmentedBar(
                    options = AmbientShapeStyle.entries.map { it.label },
                    selectedIndex = AmbientShapeStyle.entries.indexOf(appearance.ambientStyle),
                    onSelect = { idx -> appearance.onAmbientStyleChange(AmbientShapeStyle.entries[idx]) },
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MintaraGroupedCardRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = str.privacyMode,
                    subtitle = str.privacySubtitle,
                    position = GroupPosition.TOP,
                    trailing = { Switch(checked = appearance.privacyMode, onCheckedChange = { appearance.onTogglePrivacy() }) },
                )
                MintaraGroupedCardRow(
                    icon = Icons.Outlined.Palette,
                    title = str.dynamicColor,
                    subtitle = str.dynamicColorSubtitle,
                    position = GroupPosition.MIDDLE,
                    trailing = {
                        Switch(
                            checked = settings.dynamicColorEnabled,
                            onCheckedChange = { appearance.onThemeSettingsChange(settings.copy(dynamicColorEnabled = it)) },
                        )
                    },
                )
                MintaraGroupedCardRow(
                    icon = Icons.Outlined.Animation,
                    title = str.reducedMotion,
                    subtitle = str.reducedMotionSubtitle,
                    position = GroupPosition.BOTTOM,
                    trailing = {
                        Switch(
                            checked = settings.reducedMotion,
                            onCheckedChange = { appearance.onThemeSettingsChange(settings.copy(reducedMotion = it)) },
                        )
                    },
                )
            }
        }
        item {
            MintaraGroupedCardRow(
                icon = Icons.Outlined.PieChartOutline,
                title = str.planAndUsage,
                subtitle = appearance.connectedAccount?.limits?.tierName ?: "Free • Quotas & Pro Upgrade",
                position = GroupPosition.SINGLE,
                onClick = { AuthSessionUiMemory.openUsageScreen() },
            )
        }
        item {
            PrivacyAndTelemetrySettingsCard(
                keyStore = keyStore,
                deps = deps,
                workspaceId = workspaceId,
                onOpenPrivacyPolicy = { showPrivacyDialog = true },
            )
        }
        item {
            FeedbackAndBugsSettingsCard()
        }
        item {
            MintaraGroupedCardRow(
                icon = Icons.Outlined.PlayCircleOutline,
                title = "Replay Welcome Intro",
                subtitle = "Run the first-time setup walkthrough again",
                position = GroupPosition.SINGLE,
                onClick = { PrivacyPreferencesStore.setOnboardingCompleted(keyStore, false) },
            )
        }
        item {
            MintaraGroupedCardRow(
                icon = Icons.Outlined.Info,
                title = str.aboutMintara,
                subtitle = "v$MINTARA_APP_VERSION • Updates & Developer (7_starred_wix)",
                position = GroupPosition.SINGLE,
                onClick = { showAbout = true },
            )
        }
    }
    if (showPrivacyDialog) {
        PrivacyPolicyAndDataSafetyDialog(onDismiss = { showPrivacyDialog = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrivacyAndTelemetrySettingsCard(
    keyStore: app.mintara.database.SecureKeyStore?,
    deps: MintaraDependencies,
    workspaceId: String,
    onOpenPrivacyPolicy: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var statusMsg by remember { mutableStateOf<String?>(null) }
    MintaraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Anonymous Crash Reports",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = "Off by default • Sends only crash summary & continent (never email, IDs, or ledger data)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = AuthSessionUiMemory.crashReportsEnabled,
                onCheckedChange = {
                    PrivacyPreferencesStore.setCrashReportsEnabled(keyStore, it)
                    statusMsg = null
                },
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Continent (coarse region only)",
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MintaraContinent.entries.forEach { cont ->
                FilterChip(
                    selected = AuthSessionUiMemory.userContinent == cont,
                    onClick = { PrivacyPreferencesStore.setContinent(keyStore, cont) },
                    label = { Text(cont.label) },
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            app.mintara.designsystem.components.MintaraUniformPillButton(
                label = "Send Crash Report",
                enabled = AuthSessionUiMemory.crashReportsEnabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    scope.launch {
                        AnonymousCrashReporter.sendAnonymousReport(
                            enabled = AuthSessionUiMemory.crashReportsEnabled,
                            continent = AuthSessionUiMemory.userContinent,
                            summary = "User-initiated anonymous diagnostic test",
                        ).onSuccess {
                            statusMsg = "Anonymous report sent (continent: ${AuthSessionUiMemory.userContinent.code})."
                        }.onFailure {
                            statusMsg = "Saved locally; server endpoint unavailable (${it.message})."
                        }
                    }
                },
            )
            app.mintara.designsystem.components.MintaraUniformPillButton(
                label = "Privacy Policy",
                icon = Icons.Outlined.PrivacyTip,
                modifier = Modifier.weight(1f),
                onClick = onOpenPrivacyPolicy,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        app.mintara.designsystem.components.MintaraUniformPillButton(
            label = "Export Local Data (JSON File)",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val raw = WorkspaceBackupCodec.exportJson(deps.database, workspaceId)
                val fname = "mintara-local-export-${MintaraClock.nowEpochMillis()}.json"
                MintaraFileExporter.exportJsonFile(fname, raw).fold(
                    onSuccess = { path -> statusMsg = "Local workspace JSON saved to $path" },
                    onFailure = { statusMsg = "Export failed: ${it.message}" },
                )
            },
        )
        statusMsg?.let {
            Spacer(modifier = Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun FeedbackAndBugsSettingsCard() {
    val uriHandler = LocalUriHandler.current
    MintaraCard {
        Text(
            text = "Feedback, Bugs & Features",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
        Text(
            text = "Found a bug or have an idea? Open a GitHub issue or star Mintara to support development.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            app.mintara.designsystem.components.MintaraUniformPillButton(
                label = "Report Bug",
                modifier = Modifier.weight(1f),
                onClick = { uriHandler.openUri(GITHUB_BUG_REPORT_URL) },
            )
            app.mintara.designsystem.components.MintaraUniformPillButton(
                label = "Request Feature",
                filled = true,
                modifier = Modifier.weight(1f),
                onClick = { uriHandler.openUri(GITHUB_FEATURE_REQUEST_URL) },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        app.mintara.designsystem.components.MintaraUniformPillButton(
            label = "Star Mintara on GitHub ★",
            modifier = Modifier.fillMaxWidth(),
            onClick = { uriHandler.openUri("https://github.com/timpim-dev/Mintara-app") },
        )
    }
}

@Composable
private fun GitHubStarPromptHost(keyStore: app.mintara.database.SecureKeyStore?) {
    val uriHandler = LocalUriHandler.current
    var showPrompt by remember(keyStore) {
        mutableStateOf(GitHubStarPromptStore.shouldShow(keyStore, MintaraClock.nowEpochMillis()))
    }
    if (!showPrompt) return
    AlertDialog(
        onDismissRequest = {
            GitHubStarPromptStore.snooze30Days(keyStore, MintaraClock.nowEpochMillis())
            showPrompt = false
        },
        title = { Text("Enjoying Mintara? ★") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Mintara is free, open-source, and privacy-first. Starring the repository on GitHub " +
                        "helps others discover it and supports future updates!",
                    style = MaterialTheme.typography.bodyMedium,
                )
                app.mintara.designsystem.components.MintaraUniformPillButton(
                    label = "Star on GitHub ★",
                    filled = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        GitHubStarPromptStore.dismissForever(keyStore)
                        showPrompt = false
                        uriHandler.openUri("https://github.com/timpim-dev/Mintara-app")
                    },
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    app.mintara.designsystem.components.MintaraUniformPillButton(
                        label = "Already Done",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            GitHubStarPromptStore.dismissForever(keyStore)
                            showPrompt = false
                        },
                    )
                    app.mintara.designsystem.components.MintaraUniformPillButton(
                        label = "Don't Remind",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            GitHubStarPromptStore.dismissForever(keyStore)
                            showPrompt = false
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    GitHubStarPromptStore.snooze30Days(keyStore, MintaraClock.nowEpochMillis())
                    showPrompt = false
                },
            ) { Text("Remind in 30 days") }
        },
    )
}

@Composable
private fun PrivacyPolicyAndDataSafetyDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Privacy & Google Play Data Safety") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "• Local-first & E2EE Backup: Accounts, ledger, budgets, 3D prints, trades, and debts stay on " +
                        "your device. Cloud backups are encrypted client-side using a key derived from your login " +
                        "password (PBKDF2-HMAC-SHA256 + AES-256-CBC + HMAC-SHA256; never stored in plaintext on " +
                        "the server). Resetting a forgotten password creates a new key.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "• Server-side Features & Third Parties: Public commission links, submissions, web chat, and " +
                        "support tickets are encrypted at rest on the server (not E2EE). Optional SMTP (emails), " +
                        "Cloudflare/reverse proxy (IP at transport layer), Gemini/OpenAI (Pro AI Trade Estimate), " +
                        "and GitHub API (manual update checks) process data only when those features are used.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "• Opt-in Crash Reports & Retention: Off by default. Sends only version, platform, coarse " +
                        "continent, and redacted error summary. Expired links/uploads/crashes auto-purge after " +
                        "30 days (resolved tickets 30d, open tickets & completed commissions 90d). Account deletion " +
                        "erases live server data immediately.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                app.mintara.designsystem.components.MintaraUniformPillButton(
                    label = "Open Full Privacy Policy",
                    filled = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { uriHandler.openUri("https://cloud-minitra.felixx.dev/privacy") },
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    app.mintara.designsystem.components.MintaraUniformPillButton(
                        label = "Recover",
                        modifier = Modifier.weight(1f),
                        onClick = { uriHandler.openUri("https://cloud-minitra.felixx.dev/account/recover") },
                    )
                    app.mintara.designsystem.components.MintaraUniformPillButton(
                        label = "Delete",
                        modifier = Modifier.weight(1f),
                        onClick = { uriHandler.openUri("https://cloud-minitra.felixx.dev/account/delete") },
                    )
                }
                app.mintara.designsystem.components.MintaraUniformPillButton(
                    label = "Contact Support",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { uriHandler.openUri("https://cloud-minitra.felixx.dev/support") },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun AppearanceSettingsCard(
    settings: MintaraThemeSettings,
    onSettingsChange: (MintaraThemeSettings) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MintaraExpressiveSegmentedBar(
            options = ThemeMode.entries.map { it.label },
            selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
            onSelect = { idx -> onSettingsChange(settings.copy(themeMode = ThemeMode.entries[idx])) },
        )
        val swatches = listOf(
            Triple(AccentPalette.MINT_SAGE, Color(0xFF235205), Color(0xFFD9F7A3)),
            Triple(AccentPalette.PLUM_INK, Color(0xFF5D1384), Color(0xFFF7D8FF)),
            Triple(AccentPalette.DEEP_COBALT, Color(0xFF064C8C), Color(0xFFEAF4FF)),
            Triple(AccentPalette.WARM_TERRACOTTA, Color(0xFF8B3100), Color(0xFFFFEDE4)),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            swatches.take(2).forEach { (palette, bg, fg) ->
                val active = settings.accentPalette == palette && !settings.dynamicColorEnabled
                MintaraBentoTile(
                    valueText = if (active) "Active" else "Tap",
                    label = palette.label,
                    containerColor = bg,
                    contentColor = fg,
                    minHeight = 96.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { onSettingsChange(settings.copy(accentPalette = palette, dynamicColorEnabled = false)) },
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            swatches.drop(2).forEach { (palette, bg, fg) ->
                val active = settings.accentPalette == palette && !settings.dynamicColorEnabled
                MintaraBentoTile(
                    valueText = if (active) "Active" else "Tap",
                    label = palette.label,
                    containerColor = bg,
                    contentColor = fg,
                    minHeight = 96.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { onSettingsChange(settings.copy(accentPalette = palette, dynamicColorEnabled = false)) },
                )
            }
        }
    }
}
