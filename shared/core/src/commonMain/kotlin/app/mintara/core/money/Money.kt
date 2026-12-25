package app.mintara.core.money

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * ISO 4217 currency code or documented custom currency (`X-*`).
 * Never uses binary floating point for scale or arithmetic.
 */
@Serializable
data class CurrencyCode(
    val code: String,
    val minorUnitDigits: Int = defaultMinorUnits(code),
) {
    init {
        require(code.length in 3..8 && code == code.uppercase()) {
            "Currency code must be 3-8 uppercase characters: '$code'"
        }
        require(minorUnitDigits in 0..4) {
            "minorUnitDigits must be in 0..4, got $minorUnitDigits"
        }
    }

    companion object {
        val USD = CurrencyCode("USD", 2)
        val EUR = CurrencyCode("EUR", 2)
        val GBP = CurrencyCode("GBP", 2)
        val CHF = CurrencyCode("CHF", 2)
        val JPY = CurrencyCode("JPY", 0)
        val CNY = CurrencyCode("CNY", 2)
        val CAD = CurrencyCode("CAD", 2)
        val AUD = CurrencyCode("AUD", 2)
        val MXN = CurrencyCode("MXN", 2)
        val BRL = CurrencyCode("BRL", 2)
        val KRW = CurrencyCode("KRW", 0)

        val SUPPORTED: List<CurrencyCode> = listOf(
            USD,
            EUR,
            GBP,
            CHF,
            JPY,
            CNY,
            CAD,
            AUD,
            MXN,
            BRL,
            KRW,
        )

        fun symbolFor(code: String): String =
            when (code.uppercase()) {
                "USD" -> "$"
                "EUR" -> "€"
                "GBP" -> "£"
                "CHF" -> "CHF"
                "JPY" -> "¥"
                "CNY" -> "CN¥"
                "CAD" -> "CA$"
                "AUD" -> "A$"
                "MXN" -> "MX$"
                "BRL" -> "R$"
                "KRW" -> "₩"
                else -> code.uppercase()
            }

        fun defaultMinorUnits(code: String): Int =
            when (code.uppercase()) {
                "JPY", "KRW", "VND", "CLP", "ISK" -> 0
                "BHD", "IQD", "JOD", "KWD", "LYD", "OMR", "TND" -> 3
                else -> 2
            }
    }

    val symbol: String get() = symbolFor(code)

    val dropdownLabel: String
        get() = if (symbol == code) code else "$code ($symbol)"
}

enum class RoundingMode {
    HALF_EVEN,
    HALF_UP,
    DOWN,
    UP,
}

/**
 * Immutable, decimal-safe monetary value stored as exact 64-bit minor units.
 * Prohibits silent cross-currency arithmetic.
 */
@Serializable
data class Money(
    val minorUnits: Long,
    val currency: CurrencyCode,
) : Comparable<Money> {

    val isZero: Boolean get() = minorUnits == 0L
    val isPositive: Boolean get() = minorUnits > 0L
    val isNegative: Boolean get() = minorUnits < 0L

    operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return copy(minorUnits = addExact(minorUnits, other.minorUnits))
    }

    operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return copy(minorUnits = subtractExact(minorUnits, other.minorUnits))
    }

    operator fun unaryMinus(): Money {
        require(minorUnits != Long.MIN_VALUE) { "Overflow negating Long.MIN_VALUE" }
        return copy(minorUnits = -minorUnits)
    }

    fun abs(): Money = if (minorUnits < 0L) -this else this

    /**
     * Multiplies this monetary value by basis points (10_000 bps = 100.00%)
     * using exact integer arithmetic and explicit rounding.
     */
    fun multiplyBasisPoints(
        basisPoints: Long,
        roundingMode: RoundingMode = RoundingMode.HALF_EVEN,
    ): Money {
        val numerator = multiplyExact(minorUnits, basisPoints)
        val rounded = divideWithRounding(numerator, BPS_DENOMINATOR, roundingMode)
        return copy(minorUnits = rounded)
    }

    override fun compareTo(other: Money): Int {
        requireSameCurrency(other)
        return minorUnits.compareTo(other.minorUnits)
    }

    fun formatPlain(): String {
        val sign = if (minorUnits < 0L) "-" else ""
        val absMinor = if (minorUnits == Long.MIN_VALUE) {
            throw ArithmeticException("Cannot format Long.MIN_VALUE")
        } else {
            abs(minorUnits)
        }
        val digits = currency.minorUnitDigits
        if (digits == 0) {
            return "$sign$absMinor ${currency.code}"
        }
        val factor = pow10(digits)
        val major = absMinor / factor
        val frac = (absMinor % factor).toString().padStart(digits, '0')
        return "$sign$major.$frac ${currency.code}"
    }

    private fun requireSameCurrency(other: Money) {
        require(currency == other.currency) {
            "Cannot combine different currencies without explicit conversion: ${currency.code} vs ${other.currency.code}"
        }
    }

    companion object {
        private const val BPS_DENOMINATOR = 10_000L

        fun zero(currency: CurrencyCode): Money = Money(0L, currency)

        fun ofMajor(major: Long, currency: CurrencyCode): Money =
            Money(multiplyExact(major, pow10(currency.minorUnitDigits)), currency)

        /**
         * Parses an exact decimal string like "123.45" or "-0.50" without using Double/Float.
         */
        fun parse(decimalString: String, currency: CurrencyCode): Money {
            val trimmed = decimalString.trim()
            require(trimmed.isNotEmpty()) { "Amount string must not be empty" }
            val negative = trimmed.startsWith('-')
            val unsigned = when {
                negative || trimmed.startsWith('+') -> trimmed.substring(1)
                else -> trimmed
            }
            require(unsigned.isNotEmpty()) { "Invalid amount: '$decimalString'" }
            val parts = unsigned.split('.')
            require(parts.size <= 2) { "Invalid decimal format: '$decimalString'" }
            val majorStr = parts[0].ifEmpty { "0" }
            val fracStr = parts.getOrElse(1) { "" }
            require(majorStr.all { it.isDigit() } && fracStr.all { it.isDigit() }) {
                "Non-digit character in amount: '$decimalString'"
            }
            val digits = currency.minorUnitDigits
            require(fracStr.length <= digits) {
                "Too many fractional digits for ${currency.code} (max $digits): '$decimalString'"
            }
            val paddedFrac = fracStr.padEnd(digits, '0')
            val majorVal = majorStr.toLong()
            val fracVal = if (paddedFrac.isEmpty()) 0L else paddedFrac.toLong()
            val factor = pow10(digits)
            val combined = addExact(multiplyExact(majorVal, factor), fracVal)
            return Money(if (negative) -combined else combined, currency)
        }

        fun divideWithRounding(
            numerator: Long,
            denominator: Long,
            mode: RoundingMode,
        ): Long {
            require(denominator > 0L) { "Denominator must be positive" }
            val quotient = numerator / denominator
            val remainder = numerator % denominator
            if (remainder == 0L) return quotient

            val absRem = abs(remainder)
            val sign = if (numerator < 0L) -1L else 1L
            val twiceRem = absRem * 2L

            val increment = when (mode) {
                RoundingMode.DOWN -> false
                RoundingMode.UP -> true
                RoundingMode.HALF_UP -> twiceRem >= denominator
                RoundingMode.HALF_EVEN -> when {
                    twiceRem > denominator -> true
                    twiceRem < denominator -> false
                    else -> (quotient % 2L) != 0L
                }
            }
            return if (increment) quotient + sign else quotient
        }

        private fun pow10(exp: Int): Long {
            var result = 1L
            repeat(exp) { result *= 10L }
            return result
        }

        private fun addExact(a: Long, b: Long): Long {
            val r = a + b
            if (((a xor r) and (b xor r)) < 0L) {
                throw ArithmeticException("Long overflow in addExact($a, $b)")
            }
            return r
        }

        private fun subtractExact(a: Long, b: Long): Long {
            val r = a - b
            if (((a xor b) and (a xor r)) < 0L) {
                throw ArithmeticException("Long overflow in subtractExact($a, $b)")
            }
            return r
        }

        private fun multiplyExact(a: Long, b: Long): Long {
            val r = a * b
            if (a != 0L && r / a != b) {
                throw ArithmeticException("Long overflow in multiplyExact($a, $b)")
            }
            return r
        }
    }
}
