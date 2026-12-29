package com.sqftware.gamenight.exact

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/** That each comes out as Java's own do, to the last bit, wherever a number may lie. */
class ExactTest {
    private val random = Random(1)

    private val odd = listOf(0.0, 0.5, 1.0, 1.5, 2.0, 3.0, 1024.0, 1075.0, Double.MIN_VALUE, Double.MAX_VALUE, Double.POSITIVE_INFINITY).flatMap { listOf(it, -it) } + Double.NaN + Math.PI + -Math.PI / 2 +
        // Beside a few quarters of a turn, where Java leaves off sooner, which random ones hardly ever come to
        listOf(17.2785265911697, 34.55712161217054)

    /** Any at all, those that games have, and those near a power of two or quarters of a turn, where the least is lost by most. */
    private fun number(): Double = when (random.nextInt(6)) {
        0 -> Double.fromBits(random.nextLong())
        1 -> random.nextDouble(-1.0, 1.0)
        2 -> random.nextDouble(-1000.0, 1000.0)
        3 -> nearly(Math.pow(2.0, if (random.nextBoolean()) 0.0 else random.nextInt(-1080, 1024).toDouble()))
        4 -> nearly(random.nextInt(-40, 40) * Math.PI / 2)
        else -> random.nextInt(-2_000_000, 2_000_000) * Math.PI / 2 * (1 + random.nextInt(-3, 4) * Math.ulp(1.0))
    }

    private fun nearly(x: Double) = x * (1 + random.nextDouble(-1.0, 1.0) * Math.pow(2.0, -random.nextInt(50).toDouble()))

    @Test
    fun `sines and cosines`() = alike(::sin, StrictMath::sin) { alike(::cos, StrictMath::cos) }

    @Test
    fun `angles of tangents and sines`() = alike(::atan, StrictMath::atan) { alike(::asin, StrictMath::asin) }

    @Test
    fun `powers and logarithms of e`() = alike(::exp, StrictMath::exp) { alike(::ln, StrictMath::log) }

    @Test
    fun `lengths and the angles they point at`() = alikeOfTwo(::hypot, StrictMath::hypot) { alikeOfTwo(::atan2, StrictMath::atan2) }

    @Test
    fun powers() = alikeOfTwo(::pow, StrictMath::pow) {
        // As large or small as a number can be, or nearly
        repeat(TIMES) {
            val x = Math.abs(nearly(1.0))
            val y = nearly(random.nextInt(-1080, 1030) / (Math.log(x) / Math.log(2.0)))
            assertSame("of $x and $y", StrictMath.pow(x, y), pow(x, y))
        }
    }

    private fun alike(ours: (Double) -> Double, javas: (Double) -> Double, then: () -> Unit = {}) {
        (odd.asSequence() + generateSequence(::number).take(TIMES)).forEach { x -> assertSame("of $x", javas(x), ours(x)) }
        then()
    }

    private fun alikeOfTwo(ours: (Double, Double) -> Double, javas: (Double, Double) -> Double, then: () -> Unit = {}) {
        val pairs = odd.asSequence().flatMap { x -> odd.map { x to it } } + generateSequence { number() to number() }.take(TIMES) + generateSequence { number().let { it to it * random.nextDouble(-2.0, 2.0) } }.take(TIMES)
        pairs.forEach { (x, y) -> assertSame("of $x and $y", javas(x, y), ours(x, y)) }
        then()
    }

    private fun assertSame(what: String, javas: Double, ours: Double) {
        if (javas.toBits() != ours.toBits()) assertEquals(what, javas, ours, 0.0).also { error("$what: $javas is not $ours to the bit") }
    }

    private companion object {
        const val TIMES = 500_000
    }
}
