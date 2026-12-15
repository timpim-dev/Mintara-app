package app.mintara

import androidx.compose.animation.Crossfade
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
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WorkOutline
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mintara.core.time.MintaraClock
import app.mintara.designsystem.components.GroupPosition
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
import app.mintara.designsystem.components.MintaraExpressiveBarChart
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraLoadingState
import app.mintara.designsystem.components.MintaraScallopBadge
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
import mintara.composeapp.generated.resources.Res
import mintara.composeapp.generated.resources.mintara_logo
import org.jetbrains.compose.resources.painterResource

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
    var privacyMode by remember { mutableStateOf(false) }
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
        val subscriptions by deps.subscriptionRepository.observeSubscriptions(activeWs.id).collectAsState(initial = emptyList())
        val candidates by deps.subscriptionRepository.observePendingCandidates(activeWs.id).collectAsState(initial = emptyList())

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
                privacyMode = privacyMode,
                onTogglePrivacy = { privacyMode = !privacyMode },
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
                    MintaraFloatingNavBar(
                        currentDestination = currentDestination,
                        onNavigate = onNavigate,
                    )
                },
            ) { innerPadding -> content(Modifier.padding(innerPadding)) }
        }
    }
}

/**
 * Floating rounded pill navigation dock inspired by PixelPlayer & Material 3 Expressive.
 */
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
            .padding(horizontal = MintaraSpacing.md, vertical = MintaraSpacing.sm),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MintaraDestination.entries.forEach { destination ->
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
                            .padding(horizontal = 8.dp, vertical = 4.dp),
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
                            text = destination.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MintaraDestinationHost(
    destination: MintaraDestination,
    financeState: WorkspaceFinanceState,
    deps: MintaraDependencies,
    themeSettings: MintaraThemeSettings,
    privacyMode: Boolean,
    onTogglePrivacy: () -> Unit,
    onThemeSettingsChange: (MintaraThemeSettings) -> Unit,
    onNavigate: (MintaraDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    Crossfade(
        targetState = destination,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 220),
        modifier = modifier.fillMaxSize(),
    ) { target ->
        when (target) {
            MintaraDestination.HOME -> DashboardScreen(
                state = financeState,
                privacyMode = privacyMode,
                onTogglePrivacy = onTogglePrivacy,
                onNavigate = onNavigate,
            )
            MintaraDestination.MONEY -> MoneyFeatureScreen(
                state = financeState,
                repository = deps.financeRepository,
                subscriptionRepository = deps.subscriptionRepository,
            )
            MintaraDestination.WORK -> WorkFeatureScreen(
                workspaceId = financeState.workspace.id,
                deps = deps,
            )
            MintaraDestination.TOOLS -> ToolsFeatureScreen(
                workspaceId = financeState.workspace.id,
                deps = deps,
            )
            MintaraDestination.SETTINGS -> SettingsShellScreen(
                settings = themeSettings,
                privacyMode = privacyMode,
                onTogglePrivacy = onTogglePrivacy,
                onSettingsChange = onThemeSettingsChange,
            )
        }
    }
}

@Composable
private fun DashboardScreen(
    state: WorkspaceFinanceState,
    privacyMode: Boolean,
    onTogglePrivacy: () -> Unit,
    onNavigate: (MintaraDestination) -> Unit,
) {
    val reconciled = state.accounts.map { LedgerAccountingEngine.reconcileAccount(it, state.transactions) }
    val balancesByCurrency = LedgerAccountingEngine.totalBalancesByCurrency(reconciled)
    val periodSummaries = LedgerAccountingEngine.summarizePeriodByCurrency(
        transactions = state.transactions,
        startUtcInclusive = 0L,
        endUtcInclusive = Long.MAX_VALUE,
    )
    fun mask(value: String): String = if (privacyMode) "••••" else value

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MintaraSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MintaraSpacing.md),
    ) {
        item {
            DashboardTopBrandBar(
                privacyMode = privacyMode,
                onTogglePrivacy = onTogglePrivacy,
                onOpenSettings = { onNavigate(MintaraDestination.SETTINGS) },
            )
        }
        item {
            DashboardHeroBalanceCard(
                accountCount = state.accounts.size,
                balancesByCurrency = balancesByCurrency,
                mask = ::mask,
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val primarySummary = periodSummaries.values.firstOrNull()
                MintaraBentoTile(
                    valueText = primarySummary?.let { mask(it.totalExpenses.formatPlain()) } ?: mask("0.00"),
                    label = "Total Spent",
                    subtitle = "Transfers excluded",
                    containerColor = Color(0xFFEAE7DC),
                    contentColor = Color(0xFF1A1C16),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MintaraDestination.MONEY) },
                )
                MintaraScallopBadge(
                    primaryText = state.transactions.size.toString(),
                    secondaryText = "Entries",
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MintaraSpacing.md),
            ) {
                MintaraBentoTile(
                    valueText = state.budgets.size.toString(),
                    label = "Budgets",
                    subtitle = "${state.subscriptions.size} recurring",
                    containerColor = Color(0xFF064C8C),
                    contentColor = Color(0xFFEAF4FF),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MintaraDestination.MONEY) },
                )
                MintaraBentoTile(
                    valueText = "Tools",
                    label = "3D & Trade",
                    subtitle = "Offline calculators",
                    containerColor = Color(0xFF8B3100),
                    contentColor = Color(0xFFFFEDE4),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MintaraDestination.TOOLS) },
                )
            }
        }
        item { DashboardActivityPulseCard(transactionCount = state.transactions.size) }
        if (state.accounts.isEmpty()) {
            item {
                MintaraEmptyState(
                    title = "Start your local command center",
                    description = "Everything works 100% offline with zero account required.",
                    actionLabel = "Add First Account",
                    onAction = { onNavigate(MintaraDestination.MONEY) },
                )
            }
        }
    }
}

@Composable
private fun DashboardActivityPulseCard(transactionCount: Int) {
    MintaraCard {
        Text("Activity pulse", style = MaterialTheme.typography.titleMedium)
        Text(
            "Local ledger entries • Tap Money to add or inspect",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val count = transactionCount.coerceAtLeast(1)
        MintaraExpressiveBarChart(
            labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
            fractions = listOf(
                0.15f,
                (transactionCount.toFloat() / (count + 2)).coerceIn(0.2f, 1f),
                0.25f,
                0.18f,
                0.40f,
                0.22f,
                0.15f,
            ),
        )
    }
}

@Composable
private fun DashboardHeroBalanceCard(
    accountCount: Int,
    balancesByCurrency: Map<app.mintara.core.money.CurrencyCode, app.mintara.core.money.Money>,
    mask: (String) -> String,
) {
    MintaraCard(emphasized = true) {
        MintaraStatusBadge(
            label = if (accountCount == 0) "Local-only • Ready" else "$accountCount active account(s)",
            tone = StatusTone.POSITIVE,
        )
        Spacer(modifier = Modifier.height(MintaraSpacing.md))
        if (balancesByCurrency.isEmpty()) {
            Text(
                text = mask("0.00"),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "Add your first account in Money. Unlike currencies stay separate.",
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            balancesByCurrency.values.forEach { total ->
                Text(
                    text = mask(total.formatPlain()),
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                )
            }
            Text(text = "Reconciled total by currency", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DashboardTopBrandBar(
    privacyMode: Boolean,
    onTogglePrivacy: () -> Unit,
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
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(Res.drawable.mintara_logo),
                    contentDescription = "Mintara logo",
                    modifier = Modifier.size(26.dp).clip(CircleShape),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Mintara",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

@Composable
private fun SettingsShellScreen(
    settings: MintaraThemeSettings,
    privacyMode: Boolean,
    onTogglePrivacy: () -> Unit,
    onSettingsChange: (MintaraThemeSettings) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(MintaraSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MintaraSpacing.md),
    ) {
        item {
            MintaraSectionHeader(
                title = "Settings",
                subtitle = "Expressive theming, privacy mode, and local-first backend control",
            )
        }
        item { AppearanceSettingsCard(settings = settings, onSettingsChange = onSettingsChange) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MintaraGroupedCardRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = "Privacy mode",
                    subtitle = "Hide financial values across the dashboard",
                    position = GroupPosition.TOP,
                    trailing = { Switch(checked = privacyMode, onCheckedChange = { onTogglePrivacy() }) },
                )
                MintaraGroupedCardRow(
                    icon = Icons.Outlined.Palette,
                    title = "Dynamic color (Android 12+)",
                    subtitle = "Follow system wallpaper colors where supported",
                    position = GroupPosition.MIDDLE,
                    trailing = {
                        Switch(
                            checked = settings.dynamicColorEnabled,
                            onCheckedChange = { onSettingsChange(settings.copy(dynamicColorEnabled = it)) },
                        )
                    },
                )
                MintaraGroupedCardRow(
                    icon = Icons.Outlined.Animation,
                    title = "Reduced motion",
                    subtitle = "Pause scalloped rotation and spring animations",
                    position = GroupPosition.BOTTOM,
                    trailing = {
                        Switch(
                            checked = settings.reducedMotion,
                            onCheckedChange = { onSettingsChange(settings.copy(reducedMotion = it)) },
                        )
                    },
                )
            }
        }
        item {
            MintaraGroupedCardRow(
                icon = Icons.Outlined.CloudOff,
                title = "Backend: Local-Only",
                subtitle = "No account required • Strictly one optional backend (Cloud or Self-Hosted)",
                position = GroupPosition.SINGLE,
            )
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
