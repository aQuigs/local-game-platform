package com.sqftware.gamenight

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** On what most cars' screens come to once all is drawn larger, 800x480dp, which is as low as a small phone on its side. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w600dp-h360dp-land-213dpi")
class CarScreensTest : PhonesNearby() {
    @Test
    fun homeShowsGamesBeforeItIsScrolled() {
        show(phone("Ann"))

        compose.onNodeWithText("BS", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun theWayToWatchAnExampleIsOnOneLine() {
        show(phone("Ann"))
        compose.tap("War")
        compose.tap("How to play")

        assertTrue(compose.onNodeWithText("Watch an example").getUnclippedBoundsInRoot().height <= 48.dp)
    }
}
