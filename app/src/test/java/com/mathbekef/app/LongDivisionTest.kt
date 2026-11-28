package com.mathbekef.app

import org.junit.Assert.assertEquals
import org.junit.Test

class LongDivisionTest {
    @Test
    fun example545by7() {
        val d = LongDivision(545, 7)
        assertEquals(2, d.startLength)
        assertEquals(
            listOf(
                DivStep(54, 7, 49, 5, 5, 55),
                DivStep(55, 7, 49, 6, null, null),
            ),
            d.steps,
        )
    }

    @Test
    fun zeroDigitInMiddle() {
        val d = LongDivision(714, 7)
        assertEquals(listOf(7 to 1, 1 to 0, 14 to 2), d.steps.map { it.number to it.quotientDigit })
    }

    @Test
    fun quotientDigitsAlwaysMatchRealDivision() {
        for (divisor in 1..30) for (dividend in 0..3000) {
            val d = LongDivision(dividend, divisor)
            val q = d.steps.joinToString("") { it.quotientDigit.toString() }.toInt()
            assertEquals("$dividend/$divisor", dividend / divisor, q)
            assertEquals("$dividend%$divisor", dividend % divisor, d.steps.last().remainder)
            d.steps.forEach { assert(it.quotientDigit in 0..9) }
        }
    }
}
