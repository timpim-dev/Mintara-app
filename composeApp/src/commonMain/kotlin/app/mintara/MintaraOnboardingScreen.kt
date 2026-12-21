package app.mintara

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mintara.database.SecureKeyStore
import app.mintara.designsystem.components.AmbientShapeStyle
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraExpressiveSegmentedBar
import app.mintara.designsystem.components.MintaraScallopBadge
import app.mintara.designsystem.theme.MintaraThemeSettings
import app.mintara.designsystem.theme.ThemeMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import mintara.composeapp.generated.resources.Res
import mintara.composeapp.generated.resources.mintara_logo
import org.jetbrains.compose.resources.painterResource

private const val TOTAL_SETUP_STEPS = 5

@Suppress("LongMethod")
@Composable
internal fun MintaraOnboardingScreen(
    keyStore: SecureKeyStore?,
    themeSettings: MintaraThemeSettings,
    ambientStyle: AmbientShapeStyle,
    onThemeSettingsChange: (MintaraThemeSettings) -> Unit,
    onAmbientStyleChange: (AmbientShapeStyle) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAccountAuth: () -> Unit,
    onComplete: () -> Unit,
) {
    var step by remember { mutableStateOf(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            if (step > 0) {
                OnboardingFloatingBottomBar(
                    step = step,
                    totalSteps = TOTAL_SETUP_STEPS,
                    onBack = { step = (step - 1).coerceAtLeast(0) },
                    onNextOrFinish = {
                        if (step >= TOTAL_SETUP_STEPS) {
                            PrivacyPreferencesStore.setOnboardingCompleted(keyStore, true)
                            onComplete()
                        } else {
                            step += 1
                        }
                    },
                    onSkipAll = {
                        PrivacyPreferencesStore.setOnboardingCompleted(keyStore, true)
                        onComplete()
                    },
                )
            }
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = step,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            label = "mintara_onboarding_step",
        ) { activeStep ->
            when (activeStep) {
                0 -> OnboardingWelcomePage(
                    onStart = { step = 1 },
                )
                1 -> OnboardingPrivacyStep(
                    keyStore = keyStore,
                    onSkip = { step = 2 },
                )
                2 -> OnboardingNotificationsStep(
                    onEnable = {
                        onRequestNotificationPermission()
                        step = 3
                    },
                    onSkip = { step = 3 },
                )
                3 -> OnboardingCloudSyncStep(
                    onOpenAuth = onOpenAccountAuth,
                    onSkip = { step = 4 },
                )
                4 -> OnboardingAppearanceStep(
                    themeSettings = themeSettings,
                    ambientStyle = ambientStyle,
                    onThemeSettingsChange = onThemeSettingsChange,
                    onAmbientStyleChange = onAmbientStyleChange,
                )
                else -> OnboardingReadyStep(
                    onFinish = {
                        PrivacyPreferencesStore.setOnboardingCompleted(keyStore, true)
                        onComplete()
                    },
                )
            }
        }
    }
}

@Suppress("LongMethod")
@Composable
private fun OnboardingWelcomePage(
    onStart: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Welcome\nto",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 46.sp,
                    lineHeight = 50.sp,
                    fontWeight = FontWeight.Light,
                ),
            )
            Text(
                text = "Mintara",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 48.sp,
                    lineHeight = 52.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = MaterialTheme.colorScheme.primary,
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        val entries = AppLanguage.entries
                        val nextIdx = (entries.indexOf(AuthSessionUiMemory.appLanguage) + 1) % entries.size
                        AuthSessionUiMemory.appLanguage = entries[nextIdx]
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = "Language",
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (AuthSessionUiMemory.appLanguage == AppLanguage.AUTO) {
                            "System default"
                        } else {
                            AuthSessionUiMemory.appLanguage.label
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                MintaraScallopBadge(
                    primaryText = "",
                    secondaryText = "",
                    size = 186.dp,
                    lobes = 12,
                    fillColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    strokeColor = MaterialTheme.colorScheme.primary,
                )
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(Res.drawable.mintara_logo),
                        contentDescription = "Mintara logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            OnboardingWavyDivider(color = MaterialTheme.colorScheme.primary)
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = "Let's get everything set up privately for you.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onStart),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Let's Go!",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun OnboardingWavyDivider(color: Color) {
    Canvas(modifier = Modifier.fillMaxWidth(0.86f).height(18.dp)) {
        val path = Path()
        val cy = size.height / 2f
        val amp = 6.dp.toPx()
        val wavelength = 34.dp.toPx()
        val steps = 80
        for (i in 0..steps) {
            val x = size.width * (i.toFloat() / steps.toFloat())
            val y = cy + amp * sin((x / wavelength) * (2.0 * PI)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path = path, color = color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingPrivacyStep(
    keyStore: SecureKeyStore?,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Private by Default",
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
        )
        Text(
            text = "Your finances stay offline on your device. Anonymous crash reports are off by default.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExpressiveShapeCluster(
            centerIcon = Icons.Outlined.Lock,
            topLeftIcon = Icons.Outlined.VisibilityOff,
            topRightIcon = Icons.Outlined.Security,
            bottomLeftIcon = Icons.Outlined.Public,
            bottomRightIcon = Icons.Outlined.BugReport,
        )
        MintaraCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Anonymous Crash Reports",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Off by default • Zero personal or ledger data",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = AuthSessionUiMemory.crashReportsEnabled,
                    onCheckedChange = { PrivacyPreferencesStore.setCrashReportsEnabled(keyStore, it) },
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Your Continent (coarse region only)",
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
        }
        TextButton(onClick = onSkip) { Text("Skip / Not now") }
    }
}

@Composable
private fun OnboardingNotificationsStep(
    onEnable: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Notifications",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
            )
            Text(
                text = "Enable notifications for commission messages, budget alerts, and scheduled income deposits.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ExpressiveShapeCluster(
            centerIcon = Icons.Outlined.NotificationsActive,
            topLeftIcon = Icons.Outlined.Lock,
            topRightIcon = Icons.Outlined.Mail,
            bottomLeftIcon = Icons.Outlined.EventRepeat,
            bottomRightIcon = Icons.Outlined.Sync,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onSkip) { Text("Skip / Not now") }
            OnboardingActionPill(label = "Enable Notifications", onClick = onEnable)
        }
    }
}

@Composable
private fun OnboardingCloudSyncStep(
    onOpenAuth: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Offline or Cloud?",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
            )
            Text(
                text = "Use Mintara 100% locally with encrypted SQLite, or connect an account for public commission links & live chat.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ExpressiveShapeCluster(
            centerIcon = Icons.Outlined.CloudDone,
            topLeftIcon = Icons.Outlined.Storage,
            topRightIcon = Icons.Outlined.Link,
            bottomLeftIcon = Icons.Outlined.Sync,
            bottomRightIcon = Icons.Outlined.Security,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onSkip) { Text("Skip / Not now") }
            OnboardingActionPill(label = "Sign In or Create Account", onClick = onOpenAuth)
        }
    }
}

@Composable
private fun OnboardingAppearanceStep(
    themeSettings: MintaraThemeSettings,
    ambientStyle: AmbientShapeStyle,
    onThemeSettingsChange: (MintaraThemeSettings) -> Unit,
    onAmbientStyleChange: (AmbientShapeStyle) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "App Appearance",
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
        )
        Text(
            text = "Choose your theme mode and discreet ambient background shapes. You can customize palettes anytime in Settings.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MintaraCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Theme Mode",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            MintaraExpressiveSegmentedBar(
                options = ThemeMode.entries.map { it.label },
                selectedIndex = ThemeMode.entries.indexOf(themeSettings.themeMode),
                onSelect = { idx -> onThemeSettingsChange(themeSettings.copy(themeMode = ThemeMode.entries[idx])) },
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Home Ambient Shapes",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(8.dp))
            MintaraExpressiveSegmentedBar(
                options = AmbientShapeStyle.entries.map { it.label },
                selectedIndex = AmbientShapeStyle.entries.indexOf(ambientStyle),
                onSelect = { idx -> onAmbientStyleChange(AmbientShapeStyle.entries[idx]) },
            )
        }
    }
}

@Composable
private fun OnboardingReadyStep(
    onFinish: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "You're All Set",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
            )
            Text(
                text = "Your offline ledger, recurring budgets, 3D print costing, trade evaluator, and commission tools are ready.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ExpressiveShapeCluster(
            centerIcon = Icons.Outlined.Check,
            topLeftIcon = Icons.Outlined.Lock,
            topRightIcon = Icons.Outlined.Palette,
            bottomLeftIcon = Icons.Outlined.Storage,
            bottomRightIcon = Icons.Outlined.NotificationsActive,
        )
        OnboardingActionPill(label = "Start Using Mintara", onClick = onFinish)
    }
}

@Composable
private fun OnboardingActionPill(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun ExpressiveShapeCluster(
    centerIcon: ImageVector,
    topLeftIcon: ImageVector,
    topRightIcon: ImageVector,
    bottomLeftIcon: ImageVector,
    bottomRightIcon: ImageVector,
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(250.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 12.dp, y = 4.dp)
                .rotate(-12f)
                .size(width = 96.dp, height = 56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(topLeftIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-10).dp, y = 6.dp)
                .size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(topRightIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
        ScallopIconBubble(
            icon = centerIcon,
            size = 148.dp,
            fillColor = MaterialTheme.colorScheme.primaryContainer,
            iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        ScallopIconBubble(
            icon = bottomLeftIcon,
            size = 76.dp,
            fillColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconColor = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.align(Alignment.BottomStart).offset(x = 18.dp, y = (-6).dp),
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-12).dp, y = (-12).dp)
                .rotate(10f)
                .size(width = 104.dp, height = 54.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(bottomRightIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
private fun ScallopIconBubble(
    icon: ImageVector,
    size: Dp,
    fillColor: Color,
    iconColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val baseR = minOf(cx, cy) * 0.88f
            val amp = baseR * 0.085f
            val lobes = 12
            val steps = 120
            val path = Path()
            for (i in 0 until steps) {
                val theta = (2.0 * PI * i) / steps
                val r = baseR + amp * cos(lobes * theta).toFloat()
                val x = cx + r * cos(theta).toFloat()
                val y = cy + r * sin(theta).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path = path, color = fillColor)
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(size * 0.36f),
        )
    }
}

@Composable
private fun OnboardingFloatingBottomBar(
    step: Int,
    totalSteps: Int,
    onBack: () -> Unit,
    onNextOrFinish: () -> Unit,
    onSkipAll: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Step $step of $totalSteps",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (step == 1) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.size(44.dp),
                        ) {
                            IconButton(onClick = onSkipAll) {
                                Icon(Icons.Outlined.Close, contentDescription = "Skip setup")
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        IconButton(onClick = onNextOrFinish) {
                            Icon(
                                imageVector = if (step >= totalSteps) {
                                    Icons.Outlined.Check
                                } else {
                                    Icons.AutoMirrored.Outlined.ArrowForward
                                },
                                contentDescription = if (step >= totalSteps) "Finish" else "Next",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}
