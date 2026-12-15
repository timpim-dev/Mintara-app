package app.mintara.core.money

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * Exact fixed/arbitrary-scale decimal value backed by integer unscaled value and scale.
 * Used for exchange rates, electricity kWh prices, filament weights, and fee percentages
 * without ever using IEEE-754 Float or Double.
 */
@Serializable
data class DecimalAmount(
    val unscaled: Long,
    val scale: Int,
) : Comparable<DecimalAmount> {

    init {
        require(scale in 0..9) { "Scale must be in 0..9, got $scale" }
    }

    val isZero: Boolean get() = unscaled == 0L
    val isNegative: Boolean get() = unscaled < 0L
    val isPositive: Boolean get() = unscaled > 0L

    fun rescale(newScale: Int, roundingMode: RoundingMode = RoundingMode.HALF_EVEN): DecimalAmount {
        require(newScale in 0..9) { "newScale must be in 0..9, got $newScale" }
        if (newScale == scale) return this
        return if (newScale > scale) {
            val factor = pow10(newScale - scale)
            DecimalAmount(multiplyExact(unscaled, factor), newScale)
        } else {
            val factor = pow10(scale - newScale)
            DecimalAmount(Money.divideWithRounding(unscaled, factor, roundingMode), newScale)
        }
    }

    operator fun plus(other: DecimalAmount): DecimalAmount {
        val targetScale = maxOf(scale, other.scale)
        val a = rescale(targetScale)
        val b = other.rescale(targetScale)
        return DecimalAmount(addExact(a.unscaled, b.unscaled), targetScale)
    }

    operator fun minus(other: DecimalAmount): DecimalAmount {
        val targetScale = maxOf(scale, other.scale)
        val a = rescale(targetScale)
        val b = other.rescale(targetScale)
        return DecimalAmount(subtractExact(a.unscaled, b.unscaled), targetScale)
    }

    fun multiply(
        other: DecimalAmount,
        resultScale: Int = maxOf(scale, other.scale),
        roundingMode: RoundingMode = RoundingMode.HALF_EVEN,
    ): DecimalAmount {
        val rawProduct = multiplyExact(unscaled, other.unscaled)
        val rawScale = scale + other.scale
        return if (rawScale == resultScale) {
            DecimalAmount(rawProduct, resultScale)
        } else if (rawScale > resultScale) {
            val factor = pow10(rawScale - resultScale)
            DecimalAmount(Money.divideWithRounding(rawProduct, factor, roundingMode), resultScale)
        } else {
            val factor = pow10(resultScale - rawScale)
            DecimalAmount(multiplyExact(rawProduct, factor), resultScale)
        }
    }

    fun divide(
        divisor: DecimalAmount,
        resultScale: Int = maxOf(scale, 4),
        roundingMode: RoundingMode = RoundingMode.HALF_EVEN,
    ): DecimalAmount {
        require(!divisor.isZero) { "Division by zero in DecimalAmount" }
        val shift = resultScale + divisor.scale - scale
        val scaledNumerator = if (shift >= 0) {
            multiplyExact(unscaled, pow10(shift))
        } else {
            Money.divideWithRounding(unscaled, pow10(-shift), roundingMode)
        }
        val sign = if (divisor.unscaled < 0L) -1L else 1L
        val positiveDivisor = abs(divisor.unscaled)
        val quotient = Money.divideWithRounding(scaledNumerator * sign, positiveDivisor, roundingMode)
        return DecimalAmount(quotient, resultScale)
    }

    fun toMoney(
        currency: CurrencyCode,
        roundingMode: RoundingMode = RoundingMode.HALF_EVEN,
    ): Money {
        val rescaled = rescale(currency.minorUnitDigits, roundingMode)
        return Money(rescaled.unscaled, currency)
    }

    override fun compareTo(other: DecimalAmount): Int {
        val targetScale = maxOf(scale, other.scale)
        return rescale(targetScale).unscaled.compareTo(other.rescale(targetScale).unscaled)
    }

    fun toPlainString(): String {
        val sign = if (unscaled < 0L) "-" else ""
        val absVal = abs(unscaled)
        if (scale == 0) return "$sign$absVal"
        val factor = pow10(scale)
        val intPart = absVal / factor
        val fracPart = (absVal % factor).toString().padStart(scale, '0')
        return "$sign$intPart.$fracPart"
    }

    companion object {
        val ZERO = DecimalAmount(0L, 0)
        val ONE = DecimalAmount(1L, 0)

        fun ofLong(value: Long): DecimalAmount = DecimalAmount(value, 0)

        fun parse(text: String): DecimalAmount {
            val trimmed = text.trim()
            require(trimmed.isNotEmpty()) { "Decimal string must not be empty" }
            val negative = trimmed.startsWith('-')
            val unsigned = when {
                negative || trimmed.startsWith('+') -> trimmed.substring(1)
                else -> trimmed
            }
            val parts = unsigned.split('.')
            require(parts.size <= 2) { "Invalid decimal: '$text'" }
            val intPart = parts[0].ifEmpty { "0" }
            val fracPart = parts.getOrElse(1) { "" }
            require(intPart.all { it.isDigit() } && fracPart.all { it.isDigit() }) {
                "Non-digit character in decimal: '$text'"
            }
            require(fracPart.length <= 9) { "Scale exceeds max 9 digits: '$text'" }
            val combinedStr = intPart + fracPart
            val unscaled = combinedStr.toLong()
            return DecimalAmount(if (negative) -unscaled else unscaled, fracPart.length)
        }

        private fun pow10(exp: Int): Long {
            var result = 1L
            repeat(exp) { result *= 10L }
            return result
        }

        private fun addExact(a: Long, b: Long): Long {
            val r = a + b
            if (((a xor r) and (b xor r)) < 0L) throw ArithmeticException("Long overflow")
            return r
        }

        private fun subtractExact(a: Long, b: Long): Long {
            val r = a - b
            if (((a xor b) and (a xor r)) < 0L) throw ArithmeticException("Long overflow")
            return r
        }

        private fun multiplyExact(a: Long, b: Long): Long {
            val r = a * b
            if (a != 0L && r / a != b) throw ArithmeticException("Long overflow")
            return r
        }
    }
}
