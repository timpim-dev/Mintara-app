package app.mintara

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.designsystem.components.MintaraStatusBadge
import app.mintara.designsystem.components.StatusTone
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class AiPriceEstimateDto(
    val itemTitle: String,
    val estimatedLowMinor: Long,
    val estimatedMidMinor: Long,
    val estimatedHighMinor: Long,
    val currencyCode: String,
    val confidenceNote: String,
) {
    fun formatMid(currency: CurrencyCode): String = Money(estimatedMidMinor, currency).formatPlain().substringBefore(' ')
    fun formatRange(currency: CurrencyCode): String {
        val low = Money(estimatedLowMinor, currency).formatPlain()
        val mid = Money(estimatedMidMinor, currency).formatPlain()
        val high = Money(estimatedHighMinor, currency).formatPlain()
        return "Low $low • Mid $mid • High $high"
    }
}

@Serializable
private data class BackendAiEstimateBody(
    val itemTitle: String,
    val condition: String,
    val currencyCode: String,
    val baselineMinor: Long,
)

@Serializable
private data class GeminiPart(val text: String)

@Serializable
private data class GeminiContent(val parts: List<GeminiPart>)

@Serializable
private data class GeminiGenerateBody(val contents: List<GeminiContent>)

@Serializable
private data class OpenAiMsg(val role: String, val content: String)

@Serializable
private data class OpenAiChatBody(val model: String, val messages: List<OpenAiMsg>, val temperature: Double = 0.2)

object AiTradePriceClient {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun estimateProductPrice(
        itemTitle: String,
        condition: String,
        currency: CurrencyCode,
        baselineMinor: Long,
        connectedAccount: ConnectedCloudAccount?,
        personalApiKey: String,
    ): Result<AiPriceEstimateDto> = runCatching {
        val cleanTitle = itemTitle.trim()
        require(cleanTitle.isNotEmpty()) { "Enter a product name first (e.g. 'Nintendo Switch OLED')" }
        val key = personalApiKey.trim()
        val client = HttpClient { install(ContentNegotiation) { json(json) } }
        try {
            when {
                key.startsWith("sk-") -> callOpenAiDirect(client, key, cleanTitle, condition, currency)
                key.isNotEmpty() -> callGeminiDirect(client, key, cleanTitle, condition, currency)
                connectedAccount != null -> callMintaraBackend(client, connectedAccount, cleanTitle, condition, currency, baselineMinor)
                else -> error("Add an AI API key (🔑 button) or sign in to a Pro / Self-Hosted Mintara account.")
            }
        } finally {
            client.close()
        }
    }

    private suspend fun callMintaraBackend(
        client: HttpClient,
        account: ConnectedCloudAccount,
        title: String,
        condition: String,
        currency: CurrencyCode,
        baselineMinor: Long,
    ): AiPriceEstimateDto {
        val resp = client.post("${account.apiBaseUrl}/v1/trade/ai-estimate") {
            header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
            contentType(ContentType.Application.Json)
            setBody(BackendAiEstimateBody(title, condition, currency.code, baselineMinor))
        }
        if (!resp.status.isSuccess()) {
            val raw = resp.bodyAsText()
            val msg = runCatching { json.parseToJsonElement(raw).jsonObject["error"]?.jsonPrimitive?.content }.getOrNull()
            error(msg ?: "AI estimate failed (HTTP ${resp.status.value})")
        }
        return resp.body()
    }

    private suspend fun callGeminiDirect(
        client: HttpClient,
        apiKey: String,
        title: String,
        condition: String,
        currency: CurrencyCode,
    ): AiPriceEstimateDto {
        val prompt = buildValuationPrompt(title, condition, currency.code)
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        val resp = client.post(url) {
            contentType(ContentType.Application.Json)
            setBody(GeminiGenerateBody(listOf(GeminiContent(listOf(GeminiPart(prompt))))))
        }
        if (!resp.status.isSuccess()) error("Gemini API returned HTTP ${resp.status.value}. Check your API key.")
        val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.content.orEmpty()
        return parseAiJsonReply(title, currency.code, text, "Gemini 2.5 Flash")
    }

    private suspend fun callOpenAiDirect(
        client: HttpClient,
        apiKey: String,
        title: String,
        condition: String,
        currency: CurrencyCode,
    ): AiPriceEstimateDto {
        val prompt = buildValuationPrompt(title, condition, currency.code)
        val resp = client.post("https://api.openai.com/v1/chat/completions") {
            header(HttpHeaders.Authorization, "Bearer $apiKey")
            contentType(ContentType.Application.Json)
            setBody(OpenAiChatBody(model = "gpt-4o-mini", messages = listOf(OpenAiMsg("user", prompt))))
        }
        if (!resp.status.isSuccess()) error("OpenAI API returned HTTP ${resp.status.value}. Check your API key.")
        val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val text = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content.orEmpty()
        return parseAiJsonReply(title, currency.code, text, "GPT-4o mini")
    }

    private fun buildValuationPrompt(title: String, condition: String, currencyCode: String): String =
        "Estimate realistic secondhand resale market prices in $currencyCode for item \"$title\" in $condition condition. " +
            "Reply ONLY with compact JSON: {\"low\":120.0,\"mid\":150.0,\"high\":185.0,\"note\":\"brief 1-sentence rationale\"}"

    private fun parseAiJsonReply(title: String, currencyCode: String, rawText: String, modelLabel: String): AiPriceEstimateDto {
        val jsonBlock = Regex("\\{[^{}]*\\}").find(rawText)?.value
            ?: error("Could not parse AI price response")
        val obj = json.parseToJsonElement(jsonBlock).jsonObject
        val low = ((obj["low"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(100L)
        val mid = ((obj["mid"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(low)
        val high = ((obj["high"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(mid)
        val note = obj["note"]?.jsonPrimitive?.content ?: "Live $modelLabel secondhand market estimate."
        return AiPriceEstimateDto(
            itemTitle = title,
            estimatedLowMinor = low,
            estimatedMidMinor = mid,
            estimatedHighMinor = high,
            currencyCode = currencyCode,
            confidenceNote = "$modelLabel: $note",
        )
    }
}

@Composable
internal fun AiApiKeyConfigDialog(
    sessionStore: LocalCloudSessionStore,
    onDismiss: () -> Unit,
) {
    val existing = remember { sessionStore.getPersonalAiKey() }
    var apiKey by remember { mutableStateOf(existing) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Key, contentDescription = null)
                Text("AI Price Estimator API Key")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MintaraStatusBadge(
                    label = if (existing.isNotBlank()) "Personal Key Configured (Encrypted)" else "Using Cloud Server Key",
                    tone = if (existing.isNotBlank()) StatusTone.POSITIVE else StatusTone.NEUTRAL,
                )
                Text(
                    text = "Where you can put your AI API key:\n" +
                        "1. Right here on your device (encrypted in Keystore/Keychain): " +
                        "paste a Gemini key (AIza…) or OpenAI key (sk-…).\n" +
                        "2. Or server-wide in your Mintara Admin Dashboard → Global Settings → AI API Key " +
                        "(shared automatically with your signed-in Pro / Self-Hosted app).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Gemini (AIza…) or OpenAI (sk-…) API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existing.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            apiKey = ""
                            sessionStore.savePersonalAiKey("")
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Clear Device Key (Use Server Key)") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    sessionStore.savePersonalAiKey(apiKey)
                    onDismiss()
                },
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                Text("  Save Key")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
