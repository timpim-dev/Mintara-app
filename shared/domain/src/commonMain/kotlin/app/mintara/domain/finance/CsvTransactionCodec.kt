package app.mintara.domain.finance

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.domain.model.LedgerTransaction
import app.mintara.domain.model.TransactionKind

data class CsvImportPreviewRow(
    val lineNumber: Int,
    val occurredAtUtc: Long,
    val kind: TransactionKind,
    val amount: Money,
    val payee: String?,
    val notes: String?,
    val dedupeHash: String,
    val isDuplicate: Boolean,
    val error: String? = null,
)

/**
 * RFC 4180 CSV exporter/importer with spreadsheet formula-injection neutralization
 * (mitigating TM-13) and deterministic duplicate detection.
 */
object CsvTransactionCodec {
    private val FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t', '\r')
    private const val HEADER = "occurred_at_utc,kind,amount,currency,payee,notes"

    fun export(transactions: List<LedgerTransaction>): String = buildString {
        appendLine(HEADER)
        for (tx in transactions) {
            val plainAmount = tx.amount.formatPlain().substringBefore(' ')
            append(tx.occurredAtUtc).append(',')
            append(tx.kind.name).append(',')
            append(plainAmount).append(',')
            append(tx.amount.currency.code).append(',')
            append(escapeCsvCell(tx.payee.orEmpty())).append(',')
            appendLine(escapeCsvCell(tx.notes.orEmpty()))
        }
    }

    fun previewImport(
        csvContent: String,
        accountId: String,
        existingDedupeHashes: Set<String>,
    ): List<CsvImportPreviewRow> {
        val lines = csvContent.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return emptyList()
        val startIndex = if (lines.first().startsWith("occurred_at_utc,")) 1 else 0
        val seenInBatch = mutableSetOf<String>()
        val results = mutableListOf<CsvImportPreviewRow>()

        for (idx in startIndex until lines.size) {
            val cols = parseCsvLine(lines[idx])
            val lineNum = idx + 1
            if (cols.size < 4) {
                results += CsvImportPreviewRow(
                    lineNumber = lineNum,
                    occurredAtUtc = 0L,
                    kind = TransactionKind.EXPENSE,
                    amount = Money.zero(CurrencyCode.USD),
                    payee = null,
                    notes = null,
                    dedupeHash = "",
                    isDuplicate = false,
                    error = "Expected at least 4 columns (occurred_at_utc,kind,amount,currency)",
                )
                continue
            }
            val parsed = runCatching {
                val occurredAt = cols[0].trim().toLong()
                val kind = TransactionKind.valueOf(cols[1].trim().uppercase())
                val currency = CurrencyCode(cols[3].trim().uppercase())
                val amount = Money.parse(cols[2].trim(), currency)
                require(amount.isPositive) { "Imported amount must be positive" }
                val payee = cols.getOrNull(4)?.trim()?.ifEmpty { null }
                val notes = cols.getOrNull(5)?.trim()?.ifEmpty { null }
                val hash = computeDedupeHash(accountId, occurredAt, kind, amount, payee)
                val duplicate = hash in existingDedupeHashes || !seenInBatch.add(hash)
                CsvImportPreviewRow(
                    lineNumber = lineNum,
                    occurredAtUtc = occurredAt,
                    kind = kind,
                    amount = amount,
                    payee = payee,
                    notes = notes,
                    dedupeHash = hash,
                    isDuplicate = duplicate,
                )
            }
            results += parsed.getOrElse { err ->
                CsvImportPreviewRow(
                    lineNumber = lineNum,
                    occurredAtUtc = 0L,
                    kind = TransactionKind.EXPENSE,
                    amount = Money.zero(CurrencyCode.USD),
                    payee = null,
                    notes = null,
                    dedupeHash = "",
                    isDuplicate = false,
                    error = err.message ?: "Invalid CSV row",
                )
            }
        }
        return results
    }

    fun computeDedupeHash(
        accountId: String,
        occurredAtUtc: Long,
        kind: TransactionKind,
        amount: Money,
        payee: String?,
    ): String {
        val canonical = "$accountId|$occurredAtUtc|${kind.name}|${amount.minorUnits}|${amount.currency.code}|${
            payee.orEmpty().trim().lowercase()
        }"
        // Deterministic 64-bit FNV-1a hex fingerprint for fast local deduplication
        var hash = -0x340d631b7bdddcdbL
        for (ch in canonical) {
            hash = hash xor ch.code.toLong()
            hash *= 0x100000001b3L
        }
        return hash.toULong().toString(16).padStart(16, '0')
    }

    internal fun escapeCsvCell(raw: String): String {
        val neutralized = if (raw.isNotEmpty() && raw.first() in FORMULA_PREFIXES) {
            "'$raw"
        } else {
            raw
        }
        val needsQuotes = neutralized.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) {
            "\"${neutralized.replace("\"", "\"\"")}\""
        } else {
            neutralized
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                inQuotes && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                inQuotes && c == '"' -> inQuotes = false
                inQuotes -> current.append(c)
                c == '"' -> inQuotes = true
                c == ',' -> {
                    result += current.toString()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result += current.toString()
        return result
    }
}
