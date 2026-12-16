package app.mintara

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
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
        return "$low – $high (Mid $mid)"
    }
}

@Serializable
private data class BackendAiEstimateBody(
    val itemTitle: String,
    val condition: String,
    val currencyCode: String,
    val baselineMinor: Long,
)

object AiTradePriceClient {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun estimateProductPrice(
        itemTitle: String,
        condition: String,
        currency: CurrencyCode,
        baselineMinor: Long,
        connectedAccount: ConnectedCloudAccount?,
    ): Result<AiPriceEstimateDto> = runCatching {
        val cleanTitle = itemTitle.trim()
        require(cleanTitle.isNotEmpty()) { "Enter a product name first" }
        val account = requireNotNull(connectedAccount) { "Sign in to Mintara Pro to use AI Price Estimation." }
        require(account.limits.aiTradeEstimationEnabled) { "Upgrade to Mintara Pro to unlock AI Price Estimation." }

        val client = HttpClient { install(ContentNegotiation) { json(json) } }
        try {
            val resp = client.post("${account.apiBaseUrl}/v1/trade/ai-estimate") {
                header(HttpHeaders.Authorization, "Bearer ${account.accessToken}")
                contentType(ContentType.Application.Json)
                setBody(BackendAiEstimateBody(cleanTitle, condition, currency.code, baselineMinor))
            }
            if (!resp.status.isSuccess()) {
                val raw = resp.bodyAsText()
                val msg = runCatching {
                    json.parseToJsonElement(raw).jsonObject["error"]?.jsonPrimitive?.content
                }.getOrNull()
                error(msg ?: "AI estimate failed (HTTP ${resp.status.value})")
            }
            resp.body<AiPriceEstimateDto>()
        } finally {
            client.close()
        }
    }
}
