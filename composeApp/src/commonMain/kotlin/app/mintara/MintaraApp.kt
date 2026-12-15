package app.mintara

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraLoadingState
import app.mintara.designsystem.components.MintaraOfflineBanner
import app.mintara.designsystem.components.MintaraSectionHeader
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
import app.mintara.domain.subscriptions.Subscription
import app.mintara.domain.subscriptions.SubscriptionCandidate
import kotlinx.coroutines.launch
import app.mintara.core.time.MintaraClock

data class WorkspaceFinanceState(
    val workspace: LocalWorkspace,
    val accounts: List<FinancialAccount>,
    val categories: List<Category>,
    val transactions: List<LedgerTransaction>,
    val budgets: List<Budget>,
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

@Composable
fun MintaraApp(deps: MintaraDependencies) {
    var workspace by remember { mutableStateOf<LocalWorkspace?>(null) }
    var currentDestination by remember { mutableStateOf(MintaraDestination.HOME) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(deps) {
        workspace = deps.workspaceRepository.getOrCreateDefaultWorkspace(
            nowUtc = MintaraClock.nowEpochMillis(),
        )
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

    MintaraTheme(settings = themeSettings) {
        if (activeWs == null) {
            Scaffold(containerColor = MaterialTheme.colorScheme.surface) { padding ->
                Column(modifier = Modifier.padding(padding).padding(MintaraSpacing.lg)) {
                    MintaraLoadingState("Initializing local workspace…")
                }
            }
            return@MintaraTheme
        }

        val accounts by deps.financeRepository.observeAccounts(activeWs.id).collectAsState(initial = emptyList())
        val categories by deps.financeRepository.observeCategories(activeWs.id).collectAsState(initial = emptyList())
        val transactions by deps.financeRepository.observeTransactions(activeWs.id).collectAsState(initial = emptyList())
        val budgets by deps.financeRepository.observeBudgets(activeWs.id).collectAsState(initial = emptyList())
        val subscriptions by deps.subscriptionRepository.observeSubscriptions(activeWs.id)
            .collectAsState(initial = emptyList())
        val candidates by deps.subscriptionRepository.observePendingCandidates(activeWs.id)
            .collectAsState(initial = emptyList())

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

        val financeState = WorkspaceFinanceState(
            workspace = activeWs,
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            budgets = budgets,
            subscriptions = subscriptions,
            subscriptionCandidates = candidates,
        )

        AdaptiveAppScaffold(
            currentDestination = currentDestination,
            onNavigate = { currentDestination = it },
        ) { modifier ->
            MintaraDestinationHost(
                destination = currentDestination,
                financeState = financeState,
                deps = deps,
                themeSettings = themeSettings,
                onThemeSettingsChange = onThemeChange,
                onNavigate = { currentDestination = it },
                modifier = modifier,
            )
        }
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
                        NavigationRailItem(
                            selected = currentDestination == destination,
                            onClick = { onNavigate(destination) },
                            icon = { Icon(destination.icon, contentDescription = destination.contentDescription) },
                            label = { Text(destination.label) },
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
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        MintaraDestination.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = currentDestination == destination,
                                onClick = { onNavigate(destination) },
                                icon = { Icon(destination.icon, contentDescription = destination.contentDescription) },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                },
            ) { innerPadding -> content(Modifier.padding(innerPadding)) }
        }
    }
}

@Composable
private fun MintaraDestinationHost(
    destination: MintaraDestination,
    financeState: WorkspaceFinanceState,
    deps: MintaraDependencies,
    themeSettings: MintaraThemeSettings,
    onThemeSettingsChange: (MintaraThemeSettings) -> Unit,
    onNavigate: (MintaraDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    Crossfade(
        targetState = destination,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 200),
        modifier = modifier.fillMaxSize(),
    ) { target ->
        when (target) {
            MintaraDestination.HOME -> DashboardScreen(
                accounts = financeState.accounts,
                transactions = financeState.transactions,
                budgets = financeState.budgets,
                onOpenMoney = { onNavigate(MintaraDestination.MONEY) },
            )
            MintaraDestination.MONEY -> MoneyFeatureScreen(
                state = financeState,
                repository = deps.financeRepository,
                subscriptionRepository = deps.subscriptionRepository,
            )
            MintaraDestination.WORK -> SectionShellScreen(
                title = "Work & Owed",
                subtitle = "Freelance commissions, deposits, repayments, and reminders",
                emptyTitle = "No commissions or balances yet",
                emptyDescription = "Commission workflows and money-owed schedules are wired in Stacks 6–7.",
            )
            MintaraDestination.TOOLS -> SectionShellScreen(
                title = "Specialist Tools",
                subtitle = "3D printing cost estimator, filament catalog, and trade evaluator",
                emptyTitle = "Calculators coming in Stacks 8–9",
                emptyDescription = "Decimal-safe 3D printing cost estimation and trade fairness evaluation will appear here.",
            )
            MintaraDestination.SETTINGS -> SettingsShellScreen(
                settings = themeSettings,
                onSettingsChange = onThemeSettingsChange,
            )
        }
    }
}

@Composable
private fun DashboardScreen(
    accounts: List<FinancialAccount>,
    transactions: List<LedgerTransaction>,
    budgets: List<Budget>,
    onOpenMoney: () -> Unit,
) {
    val reconciled = accounts.map { LedgerAccountingEngine.reconcileAccount(it, transactions) }
    val balancesByCurrency = LedgerAccountingEngine.totalBalancesByCurrency(reconciled)
    val periodSummaries = LedgerAccountingEngine.summarizePeriodByCurrency(
        transactions = transactions,
        startUtcInclusive = 0L,
        endUtcInclusive = Long.MAX_VALUE,
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MintaraSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MintaraSpacing.lg),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm)) {
                Text(
                    text = "Mintara",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MintaraOfflineBanner()
            }
        }
        item {
            MintaraCard(emphasized = true) {
                MintaraStatusBadge(
                    label = if (accounts.isEmpty()) "No accounts yet" else "${accounts.size} active account(s)",
                    tone = if (accounts.isEmpty()) StatusTone.NEUTRAL else StatusTone.POSITIVE,
                )
                Spacer(modifier = Modifier.height(MintaraSpacing.md))
                Text(text = "Balances by currency", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(MintaraSpacing.xs))
                if (balancesByCurrency.isEmpty()) {
                    Text(
                        text = "Add your first account in Money. Unlike currencies are always shown separately.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    balancesByCurrency.values.forEach { total ->
                        Text(text = total.formatPlain(), style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
        }
        if (periodSummaries.isNotEmpty()) {
            item {
                MintaraCard {
                    Text("Income vs. Expenses (transfers excluded)", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(MintaraSpacing.sm))
                    periodSummaries.values.forEach { summary ->
                        Text(
                            "In: ${summary.totalIncome.formatPlain()}  •  Out: ${summary.totalExpenses.formatPlain()}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
        if (accounts.isEmpty()) {
            item {
                MintaraEmptyState(
                    title = "Start your local ledger",
                    description = "All records stay privately on this device. No cloud account is required.",
                    actionLabel = "Add First Account",
                    onAction = onOpenMoney,
                )
            }
        } else {
            item {
                MintaraSectionHeader(
                    title = "Recent Activity",
                    subtitle = "${transactions.size} ledger entries • ${budgets.size} active budget(s)",
                )
            }
        }
    }
}

@Composable
private fun SectionShellScreen(
    title: String,
    subtitle: String,
    emptyTitle: String,
    emptyDescription: String,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MintaraSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MintaraSpacing.lg),
    ) {
        item { MintaraSectionHeader(title = title, subtitle = subtitle) }
        item { MintaraOfflineBanner() }
        item { MintaraEmptyState(title = emptyTitle, description = emptyDescription) }
    }
}

@Composable
private fun SettingsShellScreen(
    settings: MintaraThemeSettings,
    onSettingsChange: (MintaraThemeSettings) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MintaraSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MintaraSpacing.lg),
    ) {
        item {
            MintaraSectionHeader(
                title = "Settings",
                subtitle = "Preferences persist locally in SQLite across app restarts",
            )
        }
        item { AppearanceSettingsCard(settings = settings, onSettingsChange = onSettingsChange) }
        item {
            MintaraCard {
                SettingsToggleRow(
                    title = "Dynamic color (Android 12+)",
                    description = "Follow system wallpaper colors where supported.",
                    checked = settings.dynamicColorEnabled,
                    onCheckedChange = { onSettingsChange(settings.copy(dynamicColorEnabled = it)) },
                )
                Spacer(modifier = Modifier.height(MintaraSpacing.md))
                SettingsToggleRow(
                    title = "Reduced motion",
                    description = "Disable crossfade and decorative transitions.",
                    checked = settings.reducedMotion,
                    onCheckedChange = { onSettingsChange(settings.copy(reducedMotion = it)) },
                )
            }
        }
        item {
            MintaraCard {
                MintaraStatusBadge(label = "Backend: Local-Only", tone = StatusTone.POSITIVE)
                Spacer(modifier = Modifier.height(MintaraSpacing.sm))
                Text(
                    text = "No account or cloud server is required. Optional Mintara Cloud or Self-Hosted " +
                        "sync (strictly one backend at a time) will be configurable in Stack 11.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettingsCard(
    settings: MintaraThemeSettings,
    onSettingsChange: (MintaraThemeSettings) -> Unit,
) {
    MintaraCard {
        Text(text = "Theme mode", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(MintaraSpacing.sm))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { onSettingsChange(settings.copy(themeMode = mode)) },
                    label = { Text(mode.label) },
                )
            }
        }
        Spacer(modifier = Modifier.height(MintaraSpacing.lg))
        Text(text = "Accent palette", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(MintaraSpacing.sm))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(MintaraSpacing.sm),
        ) {
            AccentPalette.entries.forEach { palette ->
                FilterChip(
                    selected = settings.accentPalette == palette,
                    onClick = {
                        onSettingsChange(
                            settings.copy(
                                accentPalette = palette,
                                dynamicColorEnabled = false,
                            ),
                        )
                    },
                    label = { Text(palette.label) },
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = MintaraSpacing.md)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
