package com.sarim.khata.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    @Test
    fun `parses the shapes people type`() {
        assertEquals(15000L, Money.parse("150"))
        assertEquals(15050L, Money.parse("150.50"))
        assertEquals(15050L, Money.parse("150.5"))
        assertEquals(150000L, Money.parse("1,500"))
        assertEquals(150000L, Money.parse("1 500"))
        assertEquals(15000L, Money.parse("Rs 150"))
        assertEquals(15000L, Money.parse("PKR 150"))
        assertEquals(15000L, Money.parse("₨150"))
        assertEquals(15000L, Money.parse("$150"))
        assertEquals(15000L, Money.parse("  150  "))
        assertEquals(0L, Money.parse("0"))
        assertEquals(0L, Money.parse("0.00"))
    }

    @Test
    fun `rejects what is not an amount`() {
        assertNull(Money.parse(""))
        assertNull(Money.parse("   "))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-150"))
        assertNull(Money.parse("150.555"))
        assertNull(Money.parse("1.2.3"))
        assertNull(Money.parse("15/2"))
        assertNull(Money.parse("99999999999999"))
    }

    @Test
    fun `formats without losing a paisa`() {
        assertEquals("160.00", Money.toPlain(16000L))
        assertEquals("0.07", Money.toPlain(7L))
        assertEquals("1.00", Money.toPlain(100L))
        assertEquals("1000000.00", Money.toPlain(100000000L))
    }

    @Test
    fun `even split always adds back to the total`() {
        assertEquals(listOf(10000L, 10000L, 10000L), Money.splitEvenly(30000L, 3))
        // 100 paisa over three people: 34, 33, 33.
        assertEquals(listOf(34L, 33L, 33L), Money.splitEvenly(100L, 3))
        assertEquals(100L, Money.splitEvenly(100L, 3).sum())
        assertEquals(listOf(1L), Money.splitEvenly(1L, 1))
        assertEquals(listOf(0L, 0L), Money.splitEvenly(0L, 2))
    }

    @Test
    fun `percent is safe at zero`() {
        assertEquals(0.0, Money.percent(5L, 0L), 0.0001)
        assertEquals(50.0, Money.percent(5L, 10L), 0.0001)
    }
}
