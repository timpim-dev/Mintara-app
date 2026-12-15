package app.mintara.core.money

import app.mintara.core.id.IdGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DecimalAmountAndIdTest {

    @Test
    fun parsesAddsMultipliesAndDividesWithoutFloatingPoint() {
        val kwh = DecimalAmount.parse("0.325")
        val hours = DecimalAmount.parse("4.5")
        val totalKwh = kwh.multiply(hours, resultScale = 4)
        assertEquals("1.4625", totalKwh.toPlainString())

        val ratePerKwh = DecimalAmount.parse("0.28")
        val cost = totalKwh.multiply(ratePerKwh, resultScale = 4)
        assertEquals("0.4095", cost.toPlainString())
        assertEquals(41L, cost.toMoney(CurrencyCode.EUR, RoundingMode.HALF_EVEN).minorUnits)
    }

    @Test
    fun divisionByZeroFailsCleanly() {
        assertFailsWith<IllegalArgumentException> {
            DecimalAmount.parse("10.00").divide(DecimalAmount.ZERO)
        }
    }

    @Test
    fun generatesValidUniqueUuidV4AndHighEntropyTokens() {
        val u1 = IdGenerator.newUuid()
        val u2 = IdGenerator.newUuid()
        assertNotEquals(u1, u2)
        assertEquals(36, u1.length)
        assertEquals('4', u1[14])
        assertTrue(u1[19] in setOf('8', '9', 'a', 'b'))

        val token = IdGenerator.randomHexToken(32)
        assertEquals(64, token.length)
        assertFailsWith<IllegalArgumentException> { IdGenerator.randomHexToken(8) }
    }
}
