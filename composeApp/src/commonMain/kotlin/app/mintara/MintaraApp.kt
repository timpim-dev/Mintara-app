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
import androidx.compose.material.icons.outlined.Palette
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraEmptyState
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
fun MintaraApp() {
    var themeSettings by remember { mutableStateOf(MintaraThemeSettings()) }
    var currentDestination by remember { mutableStateOf(MintaraDestination.HOME) }

    MintaraTheme(settings = themeSettings) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            if (useNavRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Spacer(modifier = Modifier.height(MintaraSpacing.lg))
                        MintaraDestination.entries.forEach { destination ->
                            NavigationRailItem(
                                selected = currentDestination == destination,
                                onClick = { currentDestination = destination },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = destination.contentDescription,
                                    )
                                },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) { innerPadding ->
                        MintaraDestinationHost(
                            destination = currentDestination,
                            themeSettings = themeSettings,
                            onThemeSettingsChange = { themeSettings = it },
                            onNavigate = { currentDestination = it },
                            modifier = Modifier.padding(innerPadding),
                        )
                    }
                }
            } else {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            MintaraDestination.entries.forEach { destination ->
                                NavigationBarItem(
                                    selected = currentDestination == destination,
                                    onClick = { currentDestination = destination },
                                    icon = {
                                        Icon(
                                            imageVector = destination.icon,
                                            contentDescription = destination.contentDescription,
                                        )
                                    },
                                    label = { Text(destination.label) },
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    MintaraDestinationHost(
                        destination = currentDestination,
                        themeSettings = themeSettings,
                        onThemeSettingsChange = { themeSettings = it },
                        onNavigate = { currentDestination = it },
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun MintaraDestinationHost(
    destination: MintaraDestination,
    themeSettings: MintaraThemeSettings,
    onThemeSettingsChange: (MintaraThemeSettings) -> Unit,
    onNavigate: (MintaraDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val animDuration = if (reducedMotion) 0 else 200

    Crossfade(
        targetState = destination,
        animationSpec = tween(durationMillis = animDuration),
        modifier = modifier.fillMaxSize(),
    ) { target ->
        when (target) {
            MintaraDestination.HOME -> DashboardShellScreen(onOpenSettings = { onNavigate(MintaraDestination.SETTINGS) })
            MintaraDestination.MONEY -> SectionShellScreen(
                title = "Money",
                subtitle = "Accounts, ledger transactions, budgets, and recurring subscriptions",
                emptyTitle = "Local ledger not yet initialized",
                emptyDescription = "Accounts, transfers, budgets, and CSV import/export are wired in Stacks 3–5. " +
                    "No sample balances are fabricated here.",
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
                emptyDescription = "Decimal-safe 3D printing cost estimation and trade fairness evaluation will appear here " +
                    "with full offline support.",
            )
            MintaraDestination.SETTINGS -> SettingsShellScreen(
                settings = themeSettings,
                onSettingsChange = onThemeSettingsChange,
            )
        }
    }
}

@Composable
private fun DashboardShellScreen(
    onOpenSettings: () -> Unit,
) {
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
                    label = "Workspace ready • No accounts yet",
                    tone = StatusTone.NEUTRAL,
                )
                Spacer(modifier = Modifier.height(MintaraSpacing.md))
                Text(
                    text = "Balances by currency",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(MintaraSpacing.xs))
                Text(
                    text = "Add your first local account in Stack 4. Mintara never combines unlike currencies " +
                        "without an explicit exchange rate.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item {
            MintaraSectionHeader(
                title = "Overview",
                subtitle = "Real widgets populate automatically once local storage and features are wired.",
            )
        }
        item {
            MintaraEmptyState(
                title = "No financial records yet",
                description = "Your personal workspace runs 100% offline on this device. " +
                    "Customize appearance and accessibility in Settings while core modules are built.",
                icon = Icons.Outlined.Palette,
                actionLabel = "Open Appearance Settings",
                onAction = onOpenSettings,
            )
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
        item {
            MintaraSectionHeader(title = title, subtitle = subtitle)
        }
        item {
            MintaraOfflineBanner()
        }
        item {
            MintaraEmptyState(
                title = emptyTitle,
                description = emptyDescription,
            )
        }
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
                subtitle = "Appearance, accessibility, and local-first privacy controls",
            )
        }
        item {
            AppearanceSettingsCard(settings = settings, onSettingsChange = onSettingsChange)
        }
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
                MintaraStatusBadge(
                    label = "Backend: Local-Only",
                    tone = StatusTone.POSITIVE,
                )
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
