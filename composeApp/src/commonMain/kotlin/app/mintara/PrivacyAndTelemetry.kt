package app.mintara

import app.mintara.database.SecureKeyStore
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class MintaraContinent(val code: String, val label: String) {
    UNSPECIFIED("UNSPECIFIED", "Not set"),
    EUROPE("EU", "Europe"),
    NORTH_AMERICA("NA", "North America"),
    SOUTH_AMERICA("SA", "South America"),
    ASIA("AS", "Asia"),
    AFRICA("AF", "Africa"),
    OCEANIA("OC", "Oceania"),
    ANTARCTICA("AN", "Antarctica"),
}

@Serializable
data class AnonymousCrashPayload(
    val appVersion: String,
    val platform: String,
    val continentCode: String,
    val summary: String,
)

internal object PrivacyPreferencesStore {
    private const val KEY_CRASH_OPT_IN = "mintara.privacy.crash_reports_opt_in"
    private const val KEY_CONTINENT = "mintara.privacy.continent"
    private const val KEY_ONBOARDING_DONE = "mintara.onboarding.completed"
    private const val KEY_PENDING_CRASH = "mintara.privacy.pending_crash_summary"

    fun loadIntoMemory(keyStore: SecureKeyStore?) {
        if (keyStore == null) return
        AuthSessionUiMemory.crashReportsEnabled = keyStore.getSecret(KEY_CRASH_OPT_IN) == "true"
        val rawCont = keyStore.getSecret(KEY_CONTINENT)
        AuthSessionUiMemory.userContinent = MintaraContinent.entries
            .firstOrNull { it.code == rawCont || it.name == rawCont }
            ?: MintaraContinent.UNSPECIFIED
        AuthSessionUiMemory.onboardingCompleted = keyStore.getSecret(KEY_ONBOARDING_DONE) == "true"
    }

    fun setCrashReportsEnabled(keyStore: SecureKeyStore?, enabled: Boolean) {
        AuthSessionUiMemory.crashReportsEnabled = enabled
        runCatching { keyStore?.putSecret(KEY_CRASH_OPT_IN, enabled.toString()) }
        if (!enabled) {
            runCatching { keyStore?.deleteSecret(KEY_PENDING_CRASH) }
        }
    }

    fun savePendingCrashSummary(keyStore: SecureKeyStore?, summary: String) {
        if (!AuthSessionUiMemory.crashReportsEnabled) return
        val sanitized = summary.replace(Regex("[\\r\\n]+"), " ").trim().take(220)
        if (sanitized.isNotEmpty()) {
            runCatching { keyStore?.putSecret(KEY_PENDING_CRASH, sanitized) }
        }
    }

    fun consumePendingCrashSummary(keyStore: SecureKeyStore?): String? {
        if (keyStore == null) return null
        val pending = runCatching { keyStore.getSecret(KEY_PENDING_CRASH) }.getOrNull()
        if (!pending.isNullOrBlank()) {
            runCatching { keyStore.deleteSecret(KEY_PENDING_CRASH) }
        }
        return pending?.takeIf { it.isNotBlank() }
    }

    fun setContinent(keyStore: SecureKeyStore?, continent: MintaraContinent) {
        AuthSessionUiMemory.userContinent = continent
        runCatching { keyStore?.putSecret(KEY_CONTINENT, continent.code) }
    }

    fun setOnboardingCompleted(keyStore: SecureKeyStore?, completed: Boolean) {
        AuthSessionUiMemory.onboardingCompleted = completed
        runCatching { keyStore?.putSecret(KEY_ONBOARDING_DONE, completed.toString()) }
    }
}

internal object GitHubStarPromptStore {
    private const val KEY_DISMISSED_FOREVER = "mintara.github_star.dismissed_forever"
    private const val KEY_LAST_PROMPT_UTC = "mintara.github_star.last_prompt_utc"
    private const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L

    fun shouldShow(keyStore: SecureKeyStore?, nowUtc: Long): Boolean {
        if (keyStore == null) return false
        if (keyStore.getSecret(KEY_DISMISSED_FOREVER) == "true") return false
        val last = keyStore.getSecret(KEY_LAST_PROMPT_UTC)?.toLongOrNull() ?: 0L
        return last == 0L || (nowUtc - last) >= THIRTY_DAYS_MS
    }

    fun snooze30Days(keyStore: SecureKeyStore?, nowUtc: Long) {
        runCatching { keyStore?.putSecret(KEY_LAST_PROMPT_UTC, nowUtc.toString()) }
    }

    fun dismissForever(keyStore: SecureKeyStore?) {
        runCatching { keyStore?.putSecret(KEY_DISMISSED_FOREVER, "true") }
    }
}

internal object AnonymousCrashReporter {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /**
     * Sends an anonymous diagnostic/crash ping ONLY if the user explicitly opted in.
     * Never transmits account email, tenant ID, financial data, or precise location.
     */
    suspend fun sendAnonymousReport(
        enabled: Boolean,
        continent: MintaraContinent,
        summary: String,
        apiBaseUrl: String = DEFAULT_MINTARA_CLOUD_API_URL,
    ): Result<Unit> = runCatching {
        require(enabled) { "Anonymous crash reporting is turned off." }
        val payload = AnonymousCrashPayload(
            appVersion = MINTARA_APP_VERSION,
            platform = "Android/KMP",
            continentCode = continent.code,
            summary = summary.take(240),
        )
        val client = HttpClient { install(ContentNegotiation) { json(json) } }
        try {
            client.post("${apiBaseUrl.trimEnd('/')}/v1/telemetry/anonymous-crash") {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            Unit
        } finally {
            client.close()
        }
    }
}

internal object NotifiedEventHistoryStore {
    private const val KEY_SEEN_IDS = "mintara.notifier.seen_ids"
    private const val MAX_STORED_IDS = 300
    private val memorySeen = linkedSetOf<String>()
    private var loadedFromStore = false

    private fun ensureLoaded(keyStore: SecureKeyStore?) {
        if (loadedFromStore) return
        loadedFromStore = true
        val raw = runCatching { keyStore?.getSecret(KEY_SEEN_IDS) }.getOrNull().orEmpty()
        raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { memorySeen.add(it) }
    }

    private fun persist(keyStore: SecureKeyStore?) {
        while (memorySeen.size > MAX_STORED_IDS) {
            val oldest = memorySeen.firstOrNull() ?: break
            memorySeen.remove(oldest)
        }
        runCatching { keyStore?.putSecret(KEY_SEEN_IDS, memorySeen.joinToString("\n")) }
    }

    fun hasNotified(keyStore: SecureKeyStore?, id: String): Boolean {
        ensureLoaded(keyStore)
        return id in memorySeen
    }

    fun markNotified(keyStore: SecureKeyStore?, id: String): Boolean {
        ensureLoaded(keyStore)
        if (!memorySeen.add(id)) return false
        persist(keyStore)
        return true
    }

    fun seedAll(keyStore: SecureKeyStore?, ids: Collection<String>) {
        if (ids.isEmpty()) return
        ensureLoaded(keyStore)
        var changed = false
        ids.forEach { id ->
            if (id.isNotBlank() && memorySeen.add(id)) {
                changed = true
            }
        }
        if (changed) {
            persist(keyStore)
        }
    }
}
