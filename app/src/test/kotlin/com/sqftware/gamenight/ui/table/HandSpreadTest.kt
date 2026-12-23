package com.sqftware.gamenight.ui.table

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandSpreadTest {
    private val card = 100f
    private val width = 400f
    private val long = HandSpread(count = 22, card, width)

    private fun HandSpread.xs(count: Int, scroll: Float) = (0 until count).map { x(it, scroll) }

    private val Float.rounded get() = (this * 10).roundToInt()

    private fun List<Float>.gaps() = zipWithNext { left, right -> right - left }

    @Test
    fun aHandThatFitsLiesEvenlyInTheMiddleAndDoesNotScroll() {
        for (count in 1..7) {
            val spread = HandSpread(count, card, width)
            val xs = spread.xs(count, scroll = 0f)

            assertEquals(0f, spread.maxScroll)
            assertEquals("as far from one side as from the other", xs.first(), width - card - xs.last(), 0.01f)
            xs.gaps().forEach { assertEquals(xs.gaps().first(), it, 0.01f) }
        }
    }

    @Test
    fun fewCardsOverlapNoMoreThanTheyNeedTo() = assertEquals(listOf(75f, 75f), HandSpread(3, card, width).xs(3, 0f).gaps())

    @Test
    fun aFanOfBacksNeverScrollsAndIsAsWideAsItIsLongUntilItRunsOutOfRoom() {
        fun reach(count: Int) = HandSpread(count, card, width = card * (1 + PEEK * 2), FANNED).apply { assertEquals(0f, maxScroll) }.xs(count, 0f).let { it.last() - it.first() }

        assertEquals(listOf(0f, 1f, 2f, 2f).map { (card * PEEK * it).rounded }, listOf(1, 2, 3, 10).map { reach(it).rounded })
    }

    @Test
    fun everyCardIsOnTheScreenInItsOrderHoweverFarItIsScrolled() {
        for ((count, width) in listOf(8 to width, 22 to width, 52 to width, 52 to card * 1.2f)) {
            val spread = HandSpread(count, card, width)

            for (tenth in 0..10) {
                val xs = spread.xs(count, spread.maxScroll * tenth / 10)

                assertEquals(xs.sorted(), xs)
                assertTrue("$xs", xs.first() >= 0 && xs.last() <= width - card)
            }
        }
    }

    @Test
    fun cardsArePackedAtASideThatMoreLieOnAndNotAtAnEnd() {
        val start = long.xs(22, 0f).gaps()
        val middle = long.xs(22, long.maxScroll / 2).gaps()
        val end = long.xs(22, long.maxScroll).gaps()
        val apart = middle.max()
        val packed = middle.first()

        assertTrue("packed much closer than spread", packed < apart / 5)
        assertEquals(listOf(apart, packed).map { it.rounded }, listOf(start.first(), start.last()).map { it.rounded })
        assertEquals(listOf(packed, apart).map { it.rounded }, listOf(end.first(), end.last()).map { it.rounded })
        assertEquals(listOf(packed, packed).map { it.rounded }, listOf(middle.first(), middle.last()).map { it.rounded })
    }

    @Test
    fun aLongerHandIsPackedNoWider() {
        fun spreadOut(count: Int) = HandSpread(count, card, width).let { spread -> (0 until count).count { spread.isSpread(it, spread.maxScroll / 2) } }

        assertEquals(listOf(7, 7, 7), listOf(22, 52, 200).map(::spreadOut))
    }

    @Test
    fun aCardScrolledToIsSpread() {
        for (count in listOf(8, 12, 22, 52)) {
            val spread = HandSpread(count, card, width)

            for (index in 0 until count) {
                assertTrue("card $index of $count", spread.isSpread(index, spread.scrollTo(index)))
            }
        }
    }

    @Test
    fun aCardIsSpreadOnlyWhenTheNextLeavesAsMuchOfItShowingAsOfAnyAndTheLastOnlyAtTheEnd() {
        for (count in listOf(8, 12, 22, 52)) {
            val spread = HandSpread(count, card, width)

            for (scroll in listOf(0f, spread.maxScroll / 3, spread.maxScroll / 2, spread.maxScroll)) {
                val showing = spread.xs(count, scroll).gaps()
                val spreadOut = (0 until count).filter { spread.isSpread(it, scroll) }

                val shown = showing.indices.filter { showing[it] > card * OVERLAP.start - 1.01f }
                assertEquals("$count at $scroll", if (scroll == spread.maxScroll) shown + (count - 1) else shown, spreadOut)
            }
        }
    }

    @Test
    fun scrollingMovesNoCardByMoreThanTheScroll() {
        for (scroll in 0 until long.maxScroll.toInt()) {
            for (index in 0..21) {
                val moved = long.x(index, scroll.toFloat()) - long.x(index, scroll + 1f)

                assertTrue("card $index moved $moved at $scroll", moved in -1f..1.01f)
            }
        }
    }

    /** What a phone 360 wide leaves for the cards of a hand. */
    private val phone = 328.dp
    private val largest = TableCard * NEARER

    private fun size(count: Int, width: Dp = phone) = handCard(count, width, TableCard, largest)

    private fun scrolls(count: Int, width: Dp = phone) = HandSpread(count, size(count, width).value, width.value).maxScroll > 0

    @Test
    fun aHandThatFitsIsOfTheLargestCards() = (1..7).forEach { assertEquals(largest, size(it)) }

    @Test
    fun aLongerHandIsOfSmallerCardsAllOfThemSpread() {
        for (count in 8..11) {
            assertTrue("$count of ${size(count)}", size(count) in TableCard..largest)
            assertFalse("$count", scrolls(count))
        }
        assertTrue(size(11) < size(10) && size(10) < largest)
    }

    @Test
    fun thirteenAreAllSpreadOnAPhone411WideAndScrollOnOne360Wide() {
        assertFalse(scrolls(13, width = 379.dp))
        assertTrue(scrolls(13))
    }

    @Test
    fun aHandTooLongEvenForTheSmallestCardsIsOfThoseAndScrolls() {
        assertEquals(TableCard, size(30))
        assertTrue(scrolls(30))
    }

    @Test
    fun whereEvenTheLargestThereIsRoomForAreSmallerThanThatTheHandIsOfThem() = assertEquals(50.dp, handCard(30, phone, TableCard, largest = 50.dp))

    @Test
    fun cardsThatAreToLieApartAreNarrowerInstead() {
        val card = handCard(6, phone, smallest = 48.dp, largest, apart = 1.06f)

        assertTrue("$card", card > 48.dp && card < size(6))
        assertFalse(HandSpread(6, card.value, phone.value, 0f..1.06f).maxScroll > 0)
        assertEquals(card.value * 1.06f, HandSpread(6, card.value, phone.value, 0f..1.06f).run { x(1, 0f) - x(0, 0f) }, 0.1f)
    }
}
