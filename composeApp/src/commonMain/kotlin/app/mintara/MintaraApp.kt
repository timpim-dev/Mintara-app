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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WorkOutline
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
    var ambientStyle by remember { mutableStateOf(AmbientShapeStyle.SCALLOPS) }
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

        val appearance = AppearanceHostState(
            themeSettings = themeSettings,
            privacyMode = privacyMode,
            ambientStyle = ambientStyle,
            onAmbientStyleChange = { ambientStyle = it },
            onTogglePrivacy = { privacyMode = !privacyMode },
            onThemeSettingsChange = onThemeChange,
        )

        AdaptiveAppScaffold(
            currentDestination = currentDestination,
            onNavigate = { currentDestination = it },
        ) { modifier ->
            MintaraAmbientBackground(style = ambientStyle, modifier = modifier) {
                MintaraDestinationHost(
                    destination = currentDestination,
                    financeState = financeState,
                    deps = deps,
                    appearance = appearance,
                    onNavigate = { currentDestination = it },
                )
            }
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

private data class AppearanceHostState(
    val themeSettings: MintaraThemeSettings,
    val privacyMode: Boolean,
    val ambientStyle: AmbientShapeStyle,
    val onAmbientStyleChange: (AmbientShapeStyle) -> Unit,
    val onTogglePrivacy: () -> Unit,
    val onThemeSettingsChange: (MintaraThemeSettings) -> Unit,
)

@Composable
private fun MintaraDestinationHost(
    destination: MintaraDestination,
    financeState: WorkspaceFinanceState,
    deps: MintaraDependencies,
    appearance: AppearanceHostState,
    onNavigate: (MintaraDestination) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    Crossfade(
        targetState = destination,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 220),
        modifier = Modifier.fillMaxSize(),
    ) { target ->
        when (target) {
            MintaraDestination.HOME -> DashboardScreen(
                state = financeState,
                privacyMode = appearance.privacyMode,
                onTogglePrivacy = appearance.onTogglePrivacy,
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
                settings = appearance.themeSettings,
                privacyMode = appearance.privacyMode,
                ambientStyle = appearance.ambientStyle,
                onAmbientStyleChange = appearance.onAmbientStyleChange,
                onTogglePrivacy = appearance.onTogglePrivacy,
                onSettingsChange = appearance.onThemeSettingsChange,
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
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                onClick = { onNavigate(MintaraDestination.MONEY) },
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val primarySummary = periodSummaries.values.firstOrNull()
                MintaraBentoTile(
                    valueText = primarySummary?.let { mask(it.totalExpenses.formatPlain()) } ?: mask("0.00"),
                    label = "Total Spent",
                    subtitle = "Transfers excluded",
                    containerColor = Color(0xFFEAE7DC),
                    contentColor = Color(0xFF1A1C16),
                    minHeight = 148.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MintaraDestination.MONEY) },
                )
                MintaraScallopBadge(
                    primaryText = state.transactions.size.toString(),
                    secondaryText = "Entries",
                    size = 144.dp,
                    lobes = 12,
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MintaraBentoTile(
                    valueText = state.budgets.size.toString(),
                    label = "Budgets",
                    subtitle = "${state.subscriptions.size} recurring",
                    containerColor = Color(0xFF064C8C),
                    contentColor = Color(0xFFEAF4FF),
                    minHeight = 140.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MintaraDestination.MONEY) },
                )
                MintaraBentoTile(
                    valueText = "Work",
                    label = "Commissions",
                    subtitle = "Links, chat & status",
                    containerColor = Color(0xFF8B3100),
                    contentColor = Color(0xFFFFEDE4),
                    minHeight = 140.dp,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MintaraDestination.WORK) },
                )
            }
        }
        item { DashboardActivityPulseCard(transactionCount = state.transactions.size) }
        item {
            MintaraExpressiveCtaButton(
                label = if (state.accounts.isEmpty()) "Add First Local Account" else "Open Ledger & Accounts",
                icon = Icons.Outlined.Add,
                onClick = { onNavigate(MintaraDestination.MONEY) },
            )
        }
    }
}

@Composable
private fun DashboardActivityPulseCard(transactionCount: Int) {
    MintaraCard {
        Text(
            text = "Activity pulse",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            text = "Week to date • $transactionCount local ledger entries",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val count = transactionCount.coerceAtLeast(1)
        MintaraExpressiveBarChart(
            labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
            fractions = listOf(
                0.22f,
                (transactionCount.toFloat() / (count + 1)).coerceIn(0.35f, 1f),
                0.38f,
                0.28f,
                0.62f,
                0.34f,
                0.22f,
            ),
        )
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
            MintaraStatusBadge(
                label = if (accountCount == 0) "Local-only • Offline Ready" else "$accountCount active account(s)",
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
                modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Crisp solid white circular backing so transparent parts & dark arrows pop in any theme
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(Res.drawable.mintara_logo),
                        contentDescription = "Mintara logo",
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
    ambientStyle: AmbientShapeStyle,
    onAmbientStyleChange: (AmbientShapeStyle) -> Unit,
    onTogglePrivacy: () -> Unit,
    onSettingsChange: (MintaraThemeSettings) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
        item { AppearanceSettingsCard(settings = settings, onSettingsChange = onSettingsChange) }
        item {
            MintaraCard {
                Text(
                    text = "Home ambient shapes",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = "Discreet slowly rotating shapes blended close to your background color",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                MintaraExpressiveSegmentedBar(
                    options = AmbientShapeStyle.entries.map { it.label },
                    selectedIndex = AmbientShapeStyle.entries.indexOf(ambientStyle),
                    onSelect = { idx -> onAmbientStyleChange(AmbientShapeStyle.entries[idx]) },
                )
            }
        }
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
