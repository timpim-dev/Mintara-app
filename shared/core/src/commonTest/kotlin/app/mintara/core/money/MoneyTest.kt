package app.mintara.core.money

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MoneyTest {

    @Test
    fun parsesAndFormatsExactDecimalStrings() {
        val usd = Money.parse("123.45", CurrencyCode.USD)
        assertEquals(12345L, usd.minorUnits)
        assertEquals("123.45 USD", usd.formatPlain())

        val neg = Money.parse("-0.05", CurrencyCode.EUR)
        assertEquals(-5L, neg.minorUnits)
        assertEquals("-0.05 EUR", neg.formatPlain())

        val jpy = Money.parse("1500", CurrencyCode.JPY)
        assertEquals(1500L, jpy.minorUnits)
        assertEquals("1500 JPY", jpy.formatPlain())
    }

    @Test
    fun rejectsExcessFractionalDigits() {
        assertFailsWith<IllegalArgumentException> {
            Money.parse("10.123", CurrencyCode.USD)
        }
        assertFailsWith<IllegalArgumentException> {
            Money.parse("10.5", CurrencyCode.JPY)
        }
    }

    @Test
    fun prohibitsCrossCurrencyArithmetic() {
        val usd = Money.parse("10.00", CurrencyCode.USD)
        val eur = Money.parse("10.00", CurrencyCode.EUR)
        assertFailsWith<IllegalArgumentException> { usd + eur }
        assertFailsWith<IllegalArgumentException> { usd - eur }
        assertFailsWith<IllegalArgumentException> { usd.compareTo(eur) }
    }

    @Test
    fun basisPointsRoundingModesAreDeterministic() {
        // 1.00 USD * 2.5% = 0.025 USD -> 2.5 cents
        val oneDollar = Money.ofMajor(1, CurrencyCode.USD)
        assertEquals(2L, oneDollar.multiplyBasisPoints(250, RoundingMode.HALF_EVEN).minorUnits)
        assertEquals(3L, oneDollar.multiplyBasisPoints(250, RoundingMode.HALF_UP).minorUnits)
        assertEquals(2L, oneDollar.multiplyBasisPoints(250, RoundingMode.DOWN).minorUnits)
        assertEquals(3L, oneDollar.multiplyBasisPoints(250, RoundingMode.UP).minorUnits)

        // 1.00 USD * 3.5% = 0.035 USD -> 3.5 cents -> HALF_EVEN rounds to 4 (even)
        assertEquals(4L, oneDollar.multiplyBasisPoints(350, RoundingMode.HALF_EVEN).minorUnits)
    }
}
