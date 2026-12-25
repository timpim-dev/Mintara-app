package app.mintara

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.MintaraWavyCircularIndicator
import app.mintara.designsystem.components.MintaraWavyLinearIndicator
import app.mintara.designsystem.components.StatusTone

private val CrownGoldBg = Color(0xFF3E3006)
private val CrownGoldFg = Color(0xFFFFDF73)

/**
 * Custom crisp 5-point vector Crown icon so it renders cleanly across Android & iOS without external assets.
 */
@Composable
internal fun MintaraCrownGlyph(
    tint: Color = CrownGoldFg,
    size: Dp = 20.dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val crown = Path().apply {
            moveTo(w * 0.12f, h * 0.78f)
            lineTo(w * 0.08f, h * 0.30f)
            lineTo(w * 0.33f, h * 0.52f)
            lineTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.67f, h * 0.52f)
            lineTo(w * 0.92f, h * 0.30f)
            lineTo(w * 0.88f, h * 0.78f)
            close()
        }
        drawPath(path = crown, color = tint, style = Fill)
        drawPath(path = crown, color = tint, style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round))
    }
}

/**
 * Top-bar Crown button: warm gold pill/circle opening the Pro Upgrade & Wavy Usage screen.
 */
@Composable
internal fun MintaraTopCrownButton(
    isPro: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (isPro) Color(0xFF5D1384) else CrownGoldBg,
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            MintaraCrownGlyph(
                tint = if (isPro) Color(0xFFF7D8FF) else CrownGoldFg,
                size = 21.dp,
            )
        }
    }
}

/**
 * Compact inline Crown "PRO" pill placed on grayed-out Pro features when on the Free plan.
 */
@Composable
internal fun MintaraProCrownPill(
    onClick: () -> Unit,
    label: String = "PRO",
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(percent = 50),
        color = CrownGoldBg,
        contentColor = CrownGoldFg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            MintaraCrownGlyph(tint = CrownGoldFg, size = 15.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                maxLines = 1,
            )
        }
    }
}

/**
 * Dedicated full-screen M3 Expressive Pro Upgrade & Visual Wavy Usage screen:
 * - Tab 0 ("Mintara Pro"): bold visual Free vs Pro bento cards + "Payment Coming Soon" banner.
 * - Tab 1 ("Usage"): space-filling large visual usage cards using curvy/wavy progress bars
 *   that flatten automatically into a static thick straight line when 100% full.
 */
@Composable
internal fun MintaraProAndUsageScreen(
    workspaceId: String,
    deps: MintaraDependencies,
    connectedAccount: ConnectedCloudAccount?,
    initialTab: Int,
    onClose: () -> Unit,
    onOpenAuth: () -> Unit,
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab.coerceIn(0, 1)) }
    val links by deps.commissionRepository.observeLinks(workspaceId).collectAsState(initial = emptyList())
    val commissions by deps.commissionRepository.observeCommissions(workspaceId).collectAsState(initial = emptyList())
    val activeLinks = links.count { it.isActive }
    val isPro = connectedAccount?.isProOrSelfHosted == true

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            IconButton(onClick = onClose) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        val str = LocalStrings.current
                        Text(
                            text = if (selectedTab == 0) "Mintara Pro" else str.visualUsageLabel,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        )
                    }
                    MintaraProCrownPill(
                        onClick = { selectedTab = if (selectedTab == 0) 1 else 0 },
                        label = if (isPro) "PRO ACTIVE" else "FREE PLAN",
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val str = LocalStrings.current
                MintaraExpressiveSegmentedBar(
                    options = listOf(str.proLabel, str.visualUsageLabel),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (selectedTab == 0) {
                    ProUpgradeTabBody(
                        isPro = isPro,
                        isSignedIn = connectedAccount != null,
                        onOpenAuth = {
                            onClose()
                            onOpenAuth()
                        },
                        onSwitchToUsage = { selectedTab = 1 },
                    )
                } else {
                    VisualWavyUsageTabBody(
                        connectedAccount = connectedAccount,
                        activeLinksCount = activeLinks,
                        totalCommissionsCount = commissions.size,
                        onSwitchToUpgrade = { selectedTab = 0 },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProUpgradeTabBody(
    isPro: Boolean,
    isSignedIn: Boolean,
    onOpenAuth: () -> Unit,
    onSwitchToUsage: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item { ProUpgradeHeroCard(isPro = isPro) }
        item {
            val str = LocalStrings.current
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MintaraBentoTile(
                    valueText = "50",
                    label = str.tabRequestLinks,
                    subtitle = "Free: 5",
                    containerColor = Color(0xFF235205),
                    contentColor = Color(0xFFD9F7A3),
                    minHeight = 136.dp,
                    modifier = Modifier.weight(1f),
                )
                MintaraBentoTile(
                    valueText = "200",
                    label = str.ordersPerLinkLabel,
                    subtitle = "Free: 10",
                    containerColor = Color(0xFF064C8C),
                    contentColor = Color(0xFFEAF4FF),
                    minHeight = 136.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            val str = LocalStrings.current
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MintaraBentoTile(
                    valueText = "AI",
                    label = str.tradePricing,
                    subtitle = str.proExclusive,
                    containerColor = CrownGoldBg,
                    contentColor = CrownGoldFg,
                    minHeight = 136.dp,
                    modifier = Modifier.weight(1f),
                )
                MintaraBentoTile(
                    valueText = "500 MB",
                    label = str.imagesAndSync,
                    subtitle = "Free: 25 MB • 500ch",
                    containerColor = Color(0xFF8B3100),
                    contentColor = Color(0xFFFFEDE4),
                    minHeight = 136.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            val str = LocalStrings.current
            if (!isSignedIn) {
                MintaraExpressiveCtaButton(
                    label = str.signInToMintaraAccount,
                    icon = Icons.AutoMirrored.Outlined.Login,
                    onClick = onOpenAuth,
                )
            } else if (!isPro) {
                MintaraExpressiveCtaButton(
                    label = str.paymentsComingSoon,
                    enabled = false,
                    onClick = {},
                )
            } else {
                MintaraExpressiveCtaButton(
                    label = str.openVisualUsage,
                    onClick = onSwitchToUsage,
                )
            }
        }
    }
}

@Composable
private fun VisualWavyUsageTabBody(
    connectedAccount: ConnectedCloudAccount?,
    activeLinksCount: Int,
    totalCommissionsCount: Int,
    onSwitchToUpgrade: () -> Unit,
) {
    val limits = connectedAccount?.limits ?: AppQuotaLimits()
    val storageUsedMb = (connectedAccount?.storageUsedBytes ?: 0L).toFloat() / (1024f * 1024f)
    val storageMaxMb = limits.maxStorageMb.coerceAtLeast(1L).toFloat()
    val storageProgress = (storageUsedMb / storageMaxMb).coerceIn(0f, 1f)
    val linksProgress = (activeLinksCount.toFloat() / limits.maxRequestLinks.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val commProgress = (totalCommissionsCount.toFloat() / limits.maxCommissionsPerLink.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val msgCapProgress = (limits.maxMessageChars.toFloat() / 500f).coerceIn(0f, 1f)

    val str = LocalStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            StorageWavyUsageHeroCard(
                tierName = limits.tierName,
                isPro = connectedAccount?.isProOrSelfHosted == true,
                storageUsedMb = storageUsedMb,
                maxStorageMb = limits.maxStorageMb,
                storageProgress = storageProgress,
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MintaraCard(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$activeLinksCount / ${limits.maxRequestLinks}",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    )
                    Text(
                        text = str.tabRequestLinks,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    MintaraWavyLinearIndicator(progress = linksProgress)
                }
                MintaraScallopBadge(
                    primaryText = "$totalCommissionsCount",
                    secondaryText = str.ordersLabel,
                    size = 132.dp,
                    lobes = 12,
                )
            }
        }
        item {
            WavyMetricRowCard(
                title = str.ordersPerLink,
                valueText = "$totalCommissionsCount / ${limits.maxCommissionsPerLink}",
                progress = commProgress,
            )
        }
        item {
            WavyMetricRowCard(
                title = str.perMessageLimit,
                valueText = "${limits.maxMessageChars} ${str.charsPerMsg}",
                progress = msgCapProgress,
            )
        }
        if (connectedAccount?.isProOrSelfHosted != true) {
            item {
                MintaraExpressiveCtaButton(
                    label = str.viewProUpgrade,
                    onClick = onSwitchToUpgrade,
                )
            }
        }
    }
}

@Composable
private fun ProUpgradeHeroCard(isPro: Boolean) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = Color(0xFF5D1384),
        contentColor = Color(0xFFF7D8FF),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MintaraProCrownPill(onClick = {}, label = if (isPro) "UNLOCKED" else "UPGRADE")
                MintaraStatusBadge(
                    label = if (isPro) "Active" else "Payments Coming Soon",
                    tone = StatusTone.POSITIVE,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (isPro) "Pro Unlocked" else "Go Pro",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isPro) "AI Price Estimator • Images • 50 Links" else "Online payments coming soon",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@Composable
private fun StorageWavyUsageHeroCard(
    tierName: String,
    isPro: Boolean,
    storageUsedMb: Float,
    maxStorageMb: Long,
    storageProgress: Float,
) {
    MintaraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                MintaraStatusBadge(
                    label = tierName,
                    tone = if (isPro) StatusTone.POSITIVE else StatusTone.WARNING,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${formatOneDecimal(storageUsedMb)} / $maxStorageMb MB",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                )
                Text(
                    text = "Cloud Storage",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MintaraWavyCircularIndicator(
                progress = storageProgress,
                primaryLabel = "${(storageProgress * 100).toInt()}%",
                secondaryLabel = if (storageProgress >= 0.995f) "Full" else "Used",
                size = 114.dp,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        MintaraWavyLinearIndicator(progress = storageProgress)
    }
}

@Composable
private fun WavyMetricRowCard(
    title: String,
    valueText: String,
    progress: Float,
) {
    MintaraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        MintaraWavyLinearIndicator(progress = progress)
    }
}

private fun formatOneDecimal(value: Float): String {
    val tenths = ((value * 10f).toInt()).coerceAtLeast(0)
    return "${tenths / 10}.${tenths % 10}"
}
