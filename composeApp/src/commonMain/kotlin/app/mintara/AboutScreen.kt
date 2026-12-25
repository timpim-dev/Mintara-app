package app.mintara

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mintara.designsystem.components.GroupPosition
import app.mintara.designsystem.components.MintaraBentoTile
import app.mintara.designsystem.components.MintaraCard
import app.mintara.designsystem.components.MintaraExpressiveCtaButton
import app.mintara.designsystem.components.MintaraGroupedCardRow
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.MintaraUniformPillButton
import app.mintara.designsystem.components.StatusTone
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import mintara.composeapp.generated.resources.Res
import mintara.composeapp.generated.resources.dev_pfp_wix
import mintara.composeapp.generated.resources.mintara_logo
import org.jetbrains.compose.resources.painterResource

const val MINTARA_APP_VERSION = "1.0.4"
const val GITHUB_BUG_REPORT_URL =
    "https://github.com/timpim-dev/Mintara-app/issues/new?labels=bug&title=%5BBug%5D%20"
const val GITHUB_FEATURE_REQUEST_URL =
    "https://github.com/timpim-dev/Mintara-app/issues/new?labels=enhancement&title=%5BFeature%5D%20"
private const val GITHUB_RELEASES_API = "https://api.github.com/repos/timpim-dev/Mintara-app/releases?per_page=5"
private const val GITHUB_APP_REPO_URL = "https://github.com/timpim-dev/Mintara-app"
private const val GITHUB_BACKEND_REPO_URL = "https://github.com/timpim-dev/Mintara-backend"

@Serializable
private data class GitHubReleaseAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
)

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("html_url") val htmlUrl: String,
    val assets: List<GitHubReleaseAsset> = emptyList(),
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val latestTag: String) : UpdateCheckState
    data class UpdateAvailable(
        val latestTag: String,
        val isBeta: Boolean,
        val notesPreview: String,
        val releaseUrl: String,
        val apkUrl: String?,
    ) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

object MintaraUpdateChecker {
    private val jsonConfig = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(): UpdateCheckState = runCatching {
        val client = HttpClient { install(ContentNegotiation) { json(jsonConfig) } }
        try {
            val response = client.get(GITHUB_RELEASES_API) {
                header("Accept", "application/vnd.github+json")
                header("User-Agent", "Mintara/$MINTARA_APP_VERSION")
            }
            if (!response.status.isSuccess()) {
                return UpdateCheckState.Error("GitHub returned HTTP ${response.status.value}")
            }
            val releases = response.body<List<GitHubReleaseDto>>().filterNot { it.draft }
            val latest = releases.firstOrNull()
                ?: return UpdateCheckState.UpToDate("v$MINTARA_APP_VERSION")
            val latestNormalized = latest.tagName.removePrefix("v").trim()
            if (latestNormalized == MINTARA_APP_VERSION) {
                UpdateCheckState.UpToDate(latest.tagName)
            } else {
                val apk = latest.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }?.downloadUrl
                UpdateCheckState.UpdateAvailable(
                    latestTag = latest.tagName,
                    isBeta = latest.prerelease,
                    notesPreview = latest.body.lineSequence().filter { it.isNotBlank() }.take(3).joinToString("\n"),
                    releaseUrl = latest.htmlUrl,
                    apkUrl = apk,
                )
            }
        } finally {
            client.close()
        }
    }.getOrElse { ex ->
        UpdateCheckState.Error(friendlyNetworkErrorMessage(ex))
    }
}

@Composable
internal fun AboutMintaraScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<UpdateCheckState>(UpdateCheckState.Idle) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to Settings")
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "About Mintara",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold),
                )
            }
        }
        item { AboutAppHeroCard() }
        if (!MintaraDistribution.isPlayStoreBuild) {
            item {
                UpdateCheckerCard(
                    state = updateState,
                    onCheck = {
                        updateState = UpdateCheckState.Checking
                        scope.launch { updateState = MintaraUpdateChecker.checkLatestRelease() }
                    },
                    onOpenUrl = { url -> uriHandler.openUri(url) },
                )
            }
        }
        item { DeveloperProfileCard(onOpenUrl = { url -> uriHandler.openUri(url) }) }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val str = LocalStrings.current
                MintaraBentoTile(
                    valueText = "SQLite v8",
                    label = str.localFirstTitle,
                    subtitle = str.localFirstSubtitle,
                    containerColor = Color(0xFF235205),
                    contentColor = Color(0xFFD9F7A3),
                    minHeight = 118.dp,
                    modifier = Modifier.weight(1f),
                )
                MintaraBentoTile(
                    valueText = "KMP",
                    label = str.androidIosTitle,
                    subtitle = str.zeroAdTrackers,
                    containerColor = Color(0xFF064C8C),
                    contentColor = Color(0xFFEAF4FF),
                    minHeight = 118.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AboutAppHeroCard() {
    MintaraCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(Res.drawable.mintara_logo),
                    contentDescription = "Mintara app logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mintara",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                )
                Spacer(modifier = Modifier.height(4.dp))
                MintaraStatusBadge(label = "v$MINTARA_APP_VERSION • Release", tone = StatusTone.POSITIVE)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Offline-first personal finance, commissions, 3D print costing, trade evaluator, and owed/interest tools.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpdateCheckerCard(
    state: UpdateCheckState,
    onCheck: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    MintaraCard {
        Text(
            text = "App Updates",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            text = "Installed version: v$MINTARA_APP_VERSION",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        val str = LocalStrings.current
        when (state) {
            UpdateCheckState.Idle -> {
                MintaraExpressiveCtaButton(
                    label = str.checkForUpdates,
                    icon = Icons.Outlined.Refresh,
                    onClick = onCheck,
                )
            }
            UpdateCheckState.Checking -> {
                MintaraStatusBadge(label = str.checkingGithubReleases, tone = StatusTone.NEUTRAL)
            }
            is UpdateCheckState.UpToDate -> {
                MintaraStatusBadge(label = "${str.upToDatePrefix} (${state.latestTag})", tone = StatusTone.POSITIVE)
                Spacer(modifier = Modifier.height(10.dp))
                MintaraUniformPillButton(
                    label = str.checkAgain,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCheck,
                )
            }
            is UpdateCheckState.UpdateAvailable -> {
                MintaraStatusBadge(
                    label = "${str.updatePrefix}: ${state.latestTag}",
                    tone = StatusTone.WARNING,
                )
                Spacer(modifier = Modifier.height(10.dp))
                MintaraExpressiveCtaButton(
                    label = if (state.apkUrl != null) "Download APK (${state.latestTag})" else "View Release",
                    icon = Icons.Outlined.Download,
                    onClick = { onOpenUrl(state.apkUrl ?: state.releaseUrl) },
                )
            }
            is UpdateCheckState.Error -> {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(modifier = Modifier.height(10.dp))
                MintaraUniformPillButton(
                    label = str.retryLabel,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCheck,
                )
            }
        }
    }
}

@Composable
private fun DeveloperProfileCard(onOpenUrl: (String) -> Unit) {
    MintaraCard {
        Text(
            text = "Developer",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEDE4FF))
                    .padding(3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(Res.drawable.dev_pfp_wix),
                    contentDescription = "7_starred_wix developer avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "7_starred_wix",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                )
                Text(
                    text = "Creator & Lead Developer of Mintara",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        val str = LocalStrings.current
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            MintaraGroupedCardRow(
                icon = Icons.Outlined.Code,
                title = str.mintaraAppRepo,
                subtitle = "github.com/timpim-dev/Mintara-app",
                position = GroupPosition.TOP,
                onClick = { onOpenUrl(GITHUB_APP_REPO_URL) },
            )
            MintaraGroupedCardRow(
                icon = Icons.Outlined.Storage,
                title = str.mintaraBackendRepo,
                subtitle = "github.com/timpim-dev/Mintara-backend",
                position = GroupPosition.BOTTOM,
                onClick = { onOpenUrl(GITHUB_BACKEND_REPO_URL) },
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MintaraUniformPillButton(
                label = str.reportABug,
                modifier = Modifier.weight(1f),
                onClick = { onOpenUrl(GITHUB_BUG_REPORT_URL) },
            )
            MintaraUniformPillButton(
                label = str.requestFeature,
                filled = true,
                modifier = Modifier.weight(1f),
                onClick = { onOpenUrl(GITHUB_FEATURE_REQUEST_URL) },
            )
        }
    }
}
