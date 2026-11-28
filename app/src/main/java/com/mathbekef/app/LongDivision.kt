package com.mathbekef.app

/**
 * One step of long division:
 * how many times does [divisor] go into [number] -> [quotientDigit], remainder [remainder],
 * then bring down [nextDigit] to get [nextNumber] (null on the last step).
 */
data class DivStep(
    val number: Int,
    val quotientDigit: Int,
    val product: Int,
    val remainder: Int,
    val nextDigit: Int?,
    val nextNumber: Int?,
)

class LongDivision(val dividend: Int, val divisor: Int) {
    val digits: List<Int> = dividend.toString().map { it - '0' }

    /** How many leading digits of the dividend form the first working number. */
    val startLength: Int

    val steps: List<DivStep>

    val quotient: Int get() = dividend / divisor
    val remainder: Int get() = dividend % divisor

    init {
        require(divisor > 0) { "divisor must be > 0" }
        require(dividend >= 0) { "dividend must be >= 0" }
        var i = 0
        var n = digits[0]
        while (n < divisor && i < digits.size - 1) {
            i++
            n = n * 10 + digits[i]
        }
        startLength = i + 1
        val list = mutableListOf<DivStep>()
        while (true) {
            val q = n / divisor
            val r = n % divisor
            if (i < digits.size - 1) {
                i++
                val nd = digits[i]
                val nn = r * 10 + nd
                list += DivStep(n, q, q * divisor, r, nd, nn)
                n = nn
            } else {
                list += DivStep(n, q, q * divisor, r, null, null)
                break
            }
        }
        steps = list
    }

    /** True when the first working number needed more than one digit (e.g. 7 doesn't go into 5, so we take 54). */
    val firstNeedsMoreDigits: Boolean get() = startLength > 1 && digits[0] < divisor
}
