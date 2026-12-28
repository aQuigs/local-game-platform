package com.sqftware.gamenight.exact

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

/*
 * Sines, powers and the like that come out the same to the last bit on every device, which each platform's own do not:
 * where each screen works out the physics for itself, one bit apart would soon show them different games.
 *
 * They are those of fdlibm, https://netlib.org/fdlibm, by way of Java's StrictMath, which is made of them too.
 *
 * ====================================================
 * Copyright (C) 1993, 2004 by Sun Microsystems, Inc. All rights reserved.
 *
 * Developed at SunSoft, a Sun Microsystems, Inc. business.
 * Permission to use, copy, modify, and distribute this
 * software is freely granted, provided that this notice
 * is preserved.
 * ====================================================
 */

// The most that a number's high half can be below a quarter turn, below an infinity, and at one
private const val EIGHTH_TURN = 0x3fe921fb
private const val INFINITE = 0x7ff00000
private const val ONE = 0x3ff00000

private const val UNSIGNED = 0x7fffffff
private const val EXPONENT = 20
private const val BIAS = 1023

private const val TWO_24 = 1.6777216E7
private const val TWO_54 = 1.80143985094819840000e+16

private fun Double.high(): Int = (toRawBits() ushr 32).toInt()

private fun Double.low(): Int = toRawBits().toInt()

private fun Double.withHigh(high: Int): Double = Double.fromBits(high.toLong() shl 32 or (toRawBits() and 0xffffffffL))

private fun Double.withoutLow(): Double = Double.fromBits(toRawBits() and (-1L shl 32))

private fun ofHigh(high: Int): Double = Double.fromBits(high.toLong() shl 32)

/** Times two to the [power], rounded once however small it gets. */
private fun Double.scaled(power: Int): Double {
    if (this == 0.0) return this

    val exponent = (high() and UNSIGNED shr EXPONENT) + power
    val mantissa = high() and (INFINITE.inv())

    return when {
        exponent > 0 -> withHigh(mantissa or (exponent shl EXPONENT))
        exponent <= -54 -> 0.0 * this
        else -> withHigh(mantissa or (exponent + 54 shl EXPONENT)) / TWO_54
    }
}

fun sin(x: Double): Double {
    val high = x.high() and UNSIGNED

    if (high <= EIGHTH_TURN) return sinNear(x, 0.0)
    if (high >= INFINITE) return x - x

    val left = Reduced(x)

    return when (left.quarters and 3) {
        0 -> sinNear(left.angle, left.rest)
        1 -> cosNear(left.angle, left.rest)
        2 -> -sinNear(left.angle, left.rest)
        else -> -cosNear(left.angle, left.rest)
    }
}

fun cos(x: Double): Double {
    val high = x.high() and UNSIGNED

    if (high <= EIGHTH_TURN) return cosNear(x, 0.0)
    if (high >= INFINITE) return x - x

    val left = Reduced(x)

    return when (left.quarters and 3) {
        0 -> cosNear(left.angle, left.rest)
        1 -> -sinNear(left.angle, left.rest)
        2 -> -cosNear(left.angle, left.rest)
        else -> sinNear(left.angle, left.rest)
    }
}

/** The sine of [x] and the [rest] too small to add to it, within an eighth of a turn. */
private fun sinNear(x: Double, rest: Double): Double {
    if (x.high() and UNSIGNED < 0x3e400000) return x

    val z = x * x
    val v = z * x
    val r = 8.33333333332248946124e-03 + z * (-1.98412698298579493134e-04 + z * (2.75573137070700676789e-06 + z * (-2.50507602534068634195e-08 + z * 1.58969099521155010221e-10)))

    return if (rest == 0.0) x + v * (S1 + z * r) else x - (z * (0.5 * rest - v * r) - rest - v * S1)
}

private const val S1 = -1.66666666666666324348e-01

private fun cosNear(x: Double, rest: Double): Double {
    val high = x.high() and UNSIGNED
    if (high < 0x3e400000) return 1.0

    val z = x * x
    val r = z * (4.16666666666666019037e-02 + z * (-1.38888888888741095749e-03 + z * (2.48015872894767294178e-05 + z * (-2.75573143513906633035e-07 + z * (2.08757232129817482790e-09 + z * -1.13596475577881948265e-11)))))
    if (high < 0x3fd33333) return 1.0 - (0.5 * z - (z * r - x * rest))

    val quarter = if (high > 0x3fe90000) 0.28125 else ofHigh(high - 0x00200000)

    return 1.0 - quarter - (0.5 * z - quarter - (z * r - x * rest))
}

/** What is left of an angle [of] more than an eighth of a turn once its [quarters] are taken off: an [angle], and the [rest] too small to add to it. */
private class Reduced(of: Double) {
    var quarters = 0
        private set

    var angle = 0.0
        private set

    var rest = 0.0
        private set

    init {
        val high = of.high() and UNSIGNED
        if (high <= 0x413921fb) takeOff(abs(of), high) else takeOffMany(abs(of), high)

        if (of < 0) {
            quarters = -quarters
            angle = -angle
            rest = -rest
        }
    }

    private fun leave(from: Double, off: Double) {
        angle = from - off
        rest = from - angle - off
    }

    private fun takeOff(x: Double, high: Int) {
        // One alone goes by whether it is near a quarter, the others by how much was lost
        if (high < 0x4002d97c) {
            quarters = 1
            if (high != 0x3ff921fb) leave(x - QUARTER_1, QUARTER_1_REST) else leave(x - QUARTER_1 - QUARTER_2, QUARTER_2_REST)
            return
        }

        quarters = (x * PER_QUARTER + 0.5).toInt()
        val count = quarters.toDouble()

        var from = x - count * QUARTER_1
        var off = count * QUARTER_1_REST
        fun lost() = (high shr EXPONENT) - ((from - off).high() shr EXPONENT and 0x7ff)

        if (lost() > 16) {
            var before = from
            off = count * QUARTER_2
            from = before - off
            off = count * QUARTER_2_REST - (before - from - off)

            if (lost() > 49) {
                before = from
                off = count * QUARTER_3
                from = before - off
                off = count * QUARTER_3_REST - (before - from - off)
            }
        }

        leave(from, off)
    }

    /** So many quarters that a number cannot hold them: only what they leave of a whole turn is worked out, 24 bits at a time. */
    private fun takeOffMany(x: Double, high: Int) {
        val exponent = (high shr EXPONENT) - 1046
        var z = x.withHigh(high - (exponent shl EXPONENT))
        val parts = DoubleArray(3)
        for (i in 0..1) {
            parts[i] = z.toInt().toDouble()
            z = (z - parts[i]) * TWO_24
        }
        parts[2] = z

        val last = parts.indexOfLast { it != 0.0 }
        val skipped = maxOf((exponent - 3) / 24, 0)
        var q0 = exponent - 24 * (skipped + 1)

        val f = DoubleArray(20) { i -> (skipped - last + i).let { if (it in TWO_OVER_PI.indices) TWO_OVER_PI[it].toDouble() else 0.0 } }
        val q = DoubleArray(20)
        val whole = IntArray(20)
        fun product(i: Int) = (0..last).fold(0.0) { sum, j -> sum + parts[j] * f[last + i - j] }
        for (i in 0..TERMS) q[i] = product(i)

        var top = TERMS
        var isMore: Boolean
        while (true) {
            z = q[top]
            for (i in 0 until top) {
                val carried = (z / TWO_24).toInt().toDouble()
                whole[i] = (z - TWO_24 * carried).toInt()
                z = q[top - i - 1] + carried
            }

            z = z.scaled(q0)
            z -= 8.0 * floor(z * 0.125)
            quarters = z.toInt()
            z -= quarters.toDouble()

            var half = 0
            if (q0 > 0) {
                val over = whole[top - 1] shr 24 - q0
                quarters += over
                whole[top - 1] -= over shl 24 - q0
                half = whole[top - 1] shr 23 - q0
            } else if (q0 == 0) {
                half = whole[top - 1] shr 23
            } else if (z >= 0.5) {
                half = 2
            }

            isMore = half > 0
            if (isMore) {
                quarters++

                var isCarried = false
                for (i in 0 until top) {
                    if (isCarried) {
                        whole[i] = 0xffffff - whole[i]
                    } else if (whole[i] != 0) {
                        isCarried = true
                        whole[i] = 0x1000000 - whole[i]
                    }
                }

                if (q0 == 1) whole[top - 1] = whole[top - 1] and 0x7fffff
                if (q0 == 2) whole[top - 1] = whole[top - 1] and 0x3fffff

                if (half == 2) {
                    z = 1.0 - z
                    if (isCarried) z -= 1.0.scaled(q0)
                }
            }

            if (z != 0.0 || (TERMS until top).any { whole[it] != 0 }) break

            var more = 1
            while (whole[TERMS - more] == 0) more++
            for (i in top + 1..top + more) q[i] = product(i)
            top += more
        }

        if (z == 0.0) {
            do {
                top--
                q0 -= 24
            } while (whole[top] == 0)
        } else {
            z = z.scaled(-q0)
            if (z >= TWO_24) {
                val carried = (z / TWO_24).toInt().toDouble()
                whole[top] = (z - TWO_24 * carried).toInt()
                top++
                q0 += 24
                whole[top] = carried.toInt()
            } else {
                whole[top] = z.toInt()
            }
        }

        var scale = 1.0.scaled(q0)
        for (i in top downTo 0) {
            q[i] = scale * whole[i]
            scale /= TWO_24
        }

        val turned = DoubleArray(top + 1) { back -> (0..minOf(TERMS, back)).fold(0.0) { sum, k -> sum + QUARTER_PARTS[k] * q[top - back + k] } }
        val sum = turned.foldRight(0.0) { part, sum -> sum + part }
        val left = (1..top).fold(turned[0] - sum) { rest, i -> rest + turned[i] }

        quarters = quarters and 7
        angle = if (isMore) -sum else sum
        rest = if (isMore) -left else left
    }

    private companion object {
        const val PER_QUARTER = 6.36619772367581382433e-01

        // A quarter of a turn, in parts of 33 bits and what each leaves
        const val QUARTER_1 = 1.57079632673412561417e+00
        const val QUARTER_1_REST = 6.07710050650619224932e-11
        const val QUARTER_2 = 6.07710050630396597660e-11
        const val QUARTER_2_REST = 2.02226624879595063154e-21
        const val QUARTER_3 = 2.02226624871116645580e-21
        const val QUARTER_3_REST = 8.47842766036889956997e-32

        const val TERMS = 4

        /** A quarter of a turn, in parts of 24 bits. */
        val QUARTER_PARTS = doubleArrayOf(1.57079625129699707031e+00, 7.54978941586159635335e-08, 5.39030252995776476554e-15, 3.28200341580791294123e-22, 1.27065575308067607349e-29)

        /** Two over pi, 24 bits at a time. */
        val TWO_OVER_PI = intArrayOf(
            0xA2F983, 0x6E4E44, 0x1529FC, 0x2757D1, 0xF534DD, 0xC0DB62, 0x95993C, 0x439041, 0xFE5163, 0xABDEBB, 0xC561B7, 0x246E3A,
            0x424DD2, 0xE00649, 0x2EEA09, 0xD1921C, 0xFE1DEB, 0x1CB129, 0xA73EE8, 0x8235F5, 0x2EBB44, 0x84E99C, 0x7026B4, 0x5F7E41,
            0x3991D6, 0x398353, 0x39F49C, 0x845F8B, 0xBDF928, 0x3B1FF8, 0x97FFDE, 0x05980F, 0xEF2F11, 0x8B5A0A, 0x6D1F6D, 0x367ECF,
            0x27CB09, 0xB74F46, 0x3F669E, 0x5FEA2D, 0x7527BA, 0xC7EBE5, 0xF17B3D, 0x0739F7, 0x8A5292, 0xEA6BFB, 0x5FB11F, 0x8D5D08,
            0x560330, 0x46FC7B, 0x6BABF0, 0xCFBC20, 0x9AF436, 0x1DA9E3, 0x91615E, 0xE61B08, 0x659985, 0x5F14A0, 0x68408D, 0xFFD880,
            0x4D7327, 0x310606, 0x1556CA, 0x73A8C9, 0x60E27B, 0xC08C6B,
        )
    }
}

private const val QUARTER_TURN = 1.57079632679489655800e+00
private const val QUARTER_TURN_REST = 6.12323399573676603587e-17
private const val HALF_TURN = 3.1415926535897931160E+00
private const val HALF_TURN_REST = 1.2246467991473531772E-16

private val AtanHigh = doubleArrayOf(4.63647609000806093515e-01, 7.85398163397448278999e-01, 9.82793723247329054082e-01, QUARTER_TURN)
private val AtanLow = doubleArrayOf(2.26987774529616870924e-17, 3.06161699786838301793e-17, 1.39033110312309984516e-17, QUARTER_TURN_REST)

fun atan(x: Double): Double {
    val high = x.high() and UNSIGNED

    if (x.isNaN()) return x
    if (high >= 0x44100000) return if (x > 0) QUARTER_TURN + QUARTER_TURN_REST else -QUARTER_TURN - QUARTER_TURN_REST
    if (high < 0x3e200000) return x

    val size = abs(x)
    val near = when {
        high < 0x3fdc0000 -> return x - x * atanSeries(x)
        high < 0x3fe60000 -> 0
        high < 0x3ff30000 -> 1
        high < 0x40038000 -> 2
        else -> 3
    }
    val from = when (near) {
        0 -> (2.0 * size - 1.0) / (2.0 + size)
        1 -> (size - 1.0) / (size + 1.0)
        2 -> (size - 1.5) / (1.0 + 1.5 * size)
        else -> -1.0 / size
    }

    val angle = AtanHigh[near] - (from * atanSeries(from) - AtanLow[near] - from)

    return if (x < 0) -angle else angle
}

private fun atanSeries(x: Double): Double {
    val z = x * x
    val w = z * z
    val odd = z * (3.33333333333329318027e-01 + w * (1.42857142725034663711e-01 + w * (9.09088713343650656196e-02 + w * (6.66107313738753120669e-02 + w * (4.97687799461593236017e-02 + w * 1.62858201153657823623e-02)))))
    val even = w * (-1.99999999998764832476e-01 + w * (-1.11111104054623557880e-01 + w * (-7.69187620504482999495e-02 + w * (-5.83357013379057348645e-02 + w * -3.65315727442169155270e-02))))

    return odd + even
}

fun atan2(y: Double, x: Double): Double {
    if (x.isNaN() || y.isNaN()) return x + y
    if (x == 1.0) return atan(y)

    val isLeft = x.high() < 0
    val isDown = y.high() < 0
    fun signed(angle: Double) = if (isDown) -angle else angle

    if (y == 0.0) return if (isLeft) signed(HALF_TURN) else y
    if (x == 0.0) return signed(QUARTER_TURN)
    if (x.isInfinite()) {
        val isBoth = y.isInfinite()
        return signed(if (isBoth) (if (isLeft) 3.0 * AtanHigh[1] else AtanHigh[1]) else if (isLeft) HALF_TURN else 0.0)
    }
    if (y.isInfinite()) return signed(QUARTER_TURN)

    val steeper = (y.high() and UNSIGNED) - (x.high() and UNSIGNED) shr EXPONENT
    val angle = when {
        steeper > 60 -> QUARTER_TURN + 0.5 * HALF_TURN_REST
        isLeft && steeper < -60 -> 0.0
        else -> atan(abs(y / x))
    }

    return when {
        !isLeft -> signed(angle)
        isDown -> angle - HALF_TURN_REST - HALF_TURN
        else -> HALF_TURN - (angle - HALF_TURN_REST)
    }
}

fun asin(x: Double): Double {
    val high = x.high() and UNSIGNED

    if (abs(x) == 1.0) return x * QUARTER_TURN + x * QUARTER_TURN_REST
    if (high >= ONE) return Double.NaN
    if (high < 0x3e400000) return x
    if (high < 0x3fe00000) return x + x * asinSeries(x * x)

    val t = (1.0 - abs(x)) * 0.5
    val s = sqrt(t)
    val angle = if (high >= 0x3fef3333) {
        QUARTER_TURN - (2.0 * (s + s * asinSeries(t)) - QUARTER_TURN_REST)
    } else {
        val w = s.withoutLow()
        val c = (t - w * w) / (s + w)
        val p = 2.0 * s * asinSeries(t) - (QUARTER_TURN_REST - 2.0 * c)

        AtanHigh[1] - (p - (AtanHigh[1] - 2.0 * w))
    }

    return if (x > 0) angle else -angle
}

private fun asinSeries(t: Double): Double {
    val p = t * (1.66666666666666657415e-01 + t * (-3.25565818622400915405e-01 + t * (2.01212532134862925881e-01 + t * (-4.00555345006794114027e-02 + t * (7.91534994289814532176e-04 + t * 3.47933107596021167570e-05)))))
    val q = 1.0 + t * (-2.40339491173441421878e+00 + t * (2.02094576023350569471e+00 + t * (-6.88283971605453293030e-01 + t * 7.70381505559019352791e-02)))

    return p / q
}

private const val LN2_HIGH = 6.93147180369123816490e-01
private const val LN2_LOW = 1.90821492927058770002e-10
private const val PER_LN2 = 1.44269504088896338700e+00

/** What [exp] and [pow] take off a power between two whole ones. */
private fun expSeries(t: Double) =
    t * (1.66666666666666019037e-01 + t * (-2.77777777770155933842e-03 + t * (6.61375632143793436117e-05 + t * (-1.65339022054652515390e-06 + t * 4.13813679705723846039e-08))))

fun exp(x: Double): Double {
    val high = x.high() and UNSIGNED

    if (x.isNaN()) return x
    if (x > 7.09782712893383973096e+02) return Double.POSITIVE_INFINITY
    if (x < -7.45133219101941108420e+02) return 0.0
    if (high < 0x3e300000) return 1.0 + x

    if (high <= 0x3fd62e42) {
        val c = x - expSeries(x * x)
        return 1.0 - (x * c / (c - 2.0) - x)
    }

    val sign = if (x < 0) -1 else 1
    val power = if (high < 0x3ff0a2b2) sign else (PER_LN2 * x + 0.5 * sign).toInt()
    val hi = x - power * LN2_HIGH
    val lo = power * LN2_LOW
    val left = hi - lo
    val c = left - expSeries(left * left)
    val y = 1.0 - (lo - left * c / (2.0 - c) - hi)

    return y.scaled(power)
}

fun ln(x: Double): Double {
    if (x.isNaN() || x == Double.POSITIVE_INFINITY) return x
    if (x == 0.0) return Double.NEGATIVE_INFINITY
    if (x < 0) return Double.NaN

    val isTiny = x.high() < 0x00100000
    val normal = if (isTiny) x * TWO_54 else x
    val mantissa = normal.high() and 0x000fffff
    val up = mantissa + 0x95f64 and 0x100000
    val power = ((if (isTiny) -54 else 0) + (normal.high() shr EXPONENT) - BIAS + (up shr EXPONENT)).toDouble()
    val f = normal.withHigh(mantissa or (up xor ONE)) - 1.0

    if (0x000fffff and 2 + mantissa < 3) {
        if (f == 0.0) return if (power == 0.0) 0.0 else power * LN2_HIGH + power * LN2_LOW

        val r = f * f * (0.5 - 0.33333333333333333 * f)
        return if (power == 0.0) f - r else power * LN2_HIGH - (r - power * LN2_LOW - f)
    }

    val s = f / (2.0 + f)
    val z = s * s
    val w = z * z
    val even = w * (3.999999999940941908e-01 + w * (2.222219843214978396e-01 + w * 1.531383769920937332e-01))
    val odd = z * (6.666666666666735130e-01 + w * (2.857142874366239149e-01 + w * (1.818357216161805012e-01 + w * 1.479819860511658591e-01)))
    val r = odd + even

    if (mantissa - 0x6147a or 0x6b851 - mantissa > 0) {
        val half = 0.5 * f * f
        return if (power == 0.0) f - (half - s * (half + r)) else power * LN2_HIGH - (half - (s * (half + r) + power * LN2_LOW) - f)
    }

    return if (power == 0.0) f - s * (f - r) else power * LN2_HIGH - (s * (f - r) - power * LN2_LOW - f)
}

fun hypot(x: Double, y: Double): Double {
    if (x.isInfinite() || y.isInfinite()) return Double.POSITIVE_INFINITY

    var a = maxOf(abs(x), abs(y))
    var b = minOf(abs(x), abs(y))
    if (a.isNaN() || a.high() - b.high() > 0x3c00000) return a + b

    // Kept from growing or shrinking out of a number's reach once squared
    val power = if (a.high() > 0x5f300000) 600 else if (b.high() < 0x20b00000) (if (b == 0.0) return a else if (b.high() <= 0x000fffff) -1022 else -600) else 0
    // The least numbers of all are still halved where they were before, which loses some of them, as Java's do
    val (aBefore, bBefore) = a.high() to b.high()
    if (power != 0) {
        val scale = ofHigh(BIAS - power shl EXPONENT)
        a *= scale
        b *= scale
    }
    val aHigh = if (power == -1022) aBefore else a.high()
    val bHigh = if (power == -1022) bBefore else b.high()

    val apart = a - b
    val long = if (apart > b) {
        val a1 = ofHigh(aHigh)
        val a2 = a - a1
        sqrt(a1 * a1 - (b * -b - a2 * (a + a1)))
    } else {
        val twice = a + a
        val b1 = ofHigh(bHigh)
        val b2 = b - b1
        val a1 = ofHigh(aHigh + 0x00100000)
        val a2 = twice - a1
        sqrt(a1 * b1 - (apart * -apart - (a1 * b2 + a2 * b)))
    }

    return if (power == 0) long else 1.0.withHigh(BIAS + power shl EXPONENT) * long
}

/** How [this], which may be too large for an [Int], is a whole number: 0 if it is not, 1 if odd and 2 if even. */
private fun Double.evenness(): Int = when {
    abs(this) >= 9007199254740992.0 -> 2
    floor(this) != this -> 0
    this % 2.0 == 0.0 -> 2
    else -> 1
}

fun pow(x: Double, y: Double): Double {
    if (y == 0.0) return 1.0
    if (x.isNaN() || y.isNaN()) return x + y

    val size = abs(x)
    if (y.isInfinite()) return if (size == 1.0) Double.NaN else if (size > 1.0 == y > 0) Double.POSITIVE_INFINITY else 0.0

    when (y) {
        1.0 -> return x
        -1.0 -> return 1.0 / x
        2.0 -> return x * x
        0.5 -> if (x.high() >= 0) return sqrt(x)
    }

    val isNegative = x.high() < 0
    val evenness = if (isNegative) y.evenness() else 2
    val sign = if (evenness == 1) -1.0 else 1.0

    if (size == 0.0 || size.isInfinite() || size == 1.0) {
        if (size == 1.0 && evenness == 0) return Double.NaN
        return sign * if (y < 0) 1.0 / size else size
    }
    if (evenness == 0) return Double.NaN

    val (t1, t2) = if (y.high() and UNSIGNED > 0x41e00000) {
        val high = size.high()
        if (y.high() and UNSIGNED > 0x43f00000 && high != ONE || high !in 0x3fefffff..ONE) return if (size > 1.0 == y > 0) sign * Double.POSITIVE_INFINITY else sign * 0.0
        if (y.high() and UNSIGNED > 0x43f00000) return if (y > 0) sign * Double.POSITIVE_INFINITY else sign * 0.0

        logNearOne(size - 1.0)
    } else {
        log2(size)
    }

    val y1 = y.withoutLow()
    val low = (y - y1) * t1 + y * t2
    var high = y1 * t1
    val z = low + high
    val j = z.high()

    if (j >= 0x40900000) {
        if (z != 1024.0 || low + 8.0085662595372944372e-17 > z - high) return sign * Double.POSITIVE_INFINITY
    } else if (j and UNSIGNED >= 0x4090cc00) {
        if (z != -1075.0 || low <= z - high) return sign * 0.0
    }

    var power = 0
    if (j and UNSIGNED > 0x3fe00000) {
        val rounded = j + (0x00100000 shr ((j and UNSIGNED shr EXPONENT) - BIAS + 1))
        val k = (rounded and UNSIGNED shr EXPONENT) - BIAS
        val whole = ofHigh(rounded and (0x000fffff shr k).inv())
        power = whole.toInt()
        high -= whole
    }

    val t = (low + high).withoutLow()
    val u = t * 6.93147182464599609375e-01
    val v = (low - (t - high)) * 6.93147180559945286227e-01 + t * -1.90465429995776804525e-09
    val sum = u + v
    val w = v - (sum - u)
    val c = sum - expSeries(sum * sum)
    val r = sum * c / (c - 2.0) - (w + sum * w)

    return sign * (1.0 - (r - sum)).scaled(power)
}

private const val PER_LN2_HIGH = 1.44269502162933349609e+00
private const val PER_LN2_LOW = 1.92596299112661746887e-08

/** The logarithm to base two of one and [t], which is next to nothing, in a high part and the rest. */
private fun logNearOne(t: Double): Pair<Double, Double> {
    val w = t * t * (0.5 - t * (0.3333333333333333333333 - t * 0.25))
    val u = PER_LN2_HIGH * t
    val v = t * PER_LN2_LOW - w * PER_LN2
    val high = (u + v).withoutLow()

    return high to v - (high - u)
}

/** The logarithm to base two of [size], in a high part and the rest. */
private fun log2(size: Double): Pair<Double, Double> {
    val isTiny = size.high() < 0x00100000
    val normal = if (isTiny) size * 9007199254740992.0 else size
    val mantissa = normal.high() and 0x000fffff

    var power = (if (isTiny) -53 else 0) + (normal.high() shr EXPONENT) - BIAS
    var high = mantissa or ONE
    val isNearerHalfMore = mantissa in 0x3988f until 0xbb67a
    if (mantissa >= 0xbb67a) {
        power++
        high -= 0x00100000
    }

    val base = if (isNearerHalfMore) 1.5 else 1.0
    val baseHigh = if (isNearerHalfMore) 5.84962487220764160156e-01 else 0.0
    val baseLow = if (isNearerHalfMore) 1.35003920212974897128e-08 else 0.0

    val ax = normal.withHigh(high)
    val u = ax - base
    val v = 1.0 / (ax + base)
    val ss = u * v
    val sHigh = ss.withoutLow()
    val sumHigh = ofHigh((high shr 1 or 0x20000000) + 0x00080000 + if (isNearerHalfMore) 1 shl 18 else 0)
    val sumLow = ax - (sumHigh - base)
    val sLow = v * (u - sHigh * sumHigh - sHigh * sumLow)

    val s2 = ss * ss
    val r = s2 * s2 * (5.99999999999994648725e-01 + s2 * (4.28571428578550184252e-01 + s2 * (3.33333329818377432918e-01 + s2 * (2.72728123808534006489e-01 + s2 * (2.30660745775561754067e-01 + s2 * 2.06975017800338417784e-01))))) + sLow * (sHigh + ss)
    val squared = sHigh * sHigh
    val threeHigh = (3.0 + squared + r).withoutLow()
    val threeLow = r - (threeHigh - 3.0 - squared)

    val product = sHigh * threeHigh
    val productRest = sLow * threeHigh + threeLow * ss
    val pHigh = (product + productRest).withoutLow()
    val pLow = productRest - (pHigh - product)

    val zHigh = 9.61796700954437255859e-01 * pHigh
    val zLow = -7.02846165095275826516e-09 * pHigh + pLow * 9.61796693925975554329e-01 + baseLow
    val whole = power.toDouble()
    val t1 = (zHigh + zLow + baseHigh + whole).withoutLow()

    return t1 to zLow - (t1 - whole - baseHigh - zHigh)
}
