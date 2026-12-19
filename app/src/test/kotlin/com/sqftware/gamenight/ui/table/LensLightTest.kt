package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Lenses.Lit
import org.junit.Assert.assertEquals
import org.junit.Test

class LensLightTest {
    private val lights = mutableListOf<LensLight>()
    private val spans get() = lights.map { Triple(it.lens, it.from, it.until) }

    @Test
    fun aLightStillLitGoesDarkForTheNextOnceLitLongEnoughAndAGapBefore() {
        lights.light(listOf(Lit(1, 0, 480)), now = 0, off = 90, starts = false)
        lights.light(listOf(Lit(1, 0, 480)), now = 20, off = 90, starts = false)
        lights.light(listOf(Lit(2, 0, 480)), now = 1_000, off = 90, starts = false)

        assertEquals(listOf(Triple(1, 0L, 90L), Triple(1, 180L, 660L), Triple(2, 1_000L, 1_480L)), spans)
    }

    @Test
    fun aViewThatLightsNothingLeavesWhatIsLitAlone() {
        lights.light(listOf(Lit(3, 0, 480), Lit(2, 570, 1_050)), now = 0, off = 90, starts = false)
        lights.light(emptyList(), now = 100, off = 90, starts = false)

        assertEquals(listOf(Triple(3, 0L, 480L), Triple(2, 570L, 1_050L)), spans)
    }

    @Test
    fun aBuzzCutsInAtOnceInPlaceOfWhatIsYetToLight() {
        lights.light(listOf(Lit(3, 0, 480), Lit(2, 570, 1_050)), now = 0, off = 90, starts = false)
        lights.light(listOf(Lit(0, 0, 2_500)), now = 100, off = 0, starts = true, isHeard = false)

        assertEquals(listOf(Triple(3, 0L, 100L), Triple(0, 100L, 2_600L)), spans)
    }
}
