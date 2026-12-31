package com.sqftware.gamenight

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.Intent
import android.hardware.display.DisplayManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowDisplayManager

@RunWith(AndroidJUnit4::class)
class FartherScreenTest {
    private val phone = ApplicationProvider.getApplicationContext<Context>()

    private fun on(screen: String): Context {
        val display = phone.getSystemService(DisplayManager::class.java).getDisplay(ShadowDisplayManager.addDisplay(screen))

        return phone.createDisplayContext(display)
    }

    @Test
    fun aCarsScreenIsDrawnAThirdLarger() {
        val larger = checkNotNull(on("w800dp-h480dp-land-mdpi").asSeenFromFartherAway())

        assertEquals(listOf(213, 600, 360, 360), listOf(larger.densityDpi, larger.screenWidthDp, larger.screenHeightDp, larger.smallestScreenWidthDp))
    }

    @Test
    fun aScreenNoLargerThanAPhoneIsLeftAsMuchRoomAsOne() {
        val larger = checkNotNull(on("w700dp-h400dp-land-mdpi").asSeenFromFartherAway())

        assertEquals(360, larger.screenHeightDp)
    }

    @Test
    fun thePhonesOwnScreenIsLeftAsItIs() = assertNull(phone.createDisplayContext(phone.getSystemService(DisplayManager::class.java).getDisplay(0)).asSeenFromFartherAway())

    @Test
    fun androidAutoFindsTheGame() {
        val found = phone.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.CAR_LAUNCHER").setPackage(phone.packageName), 0)

        assertEquals(listOf(MainActivity::class.java.name), found.map { it.activityInfo.name })
        assertEquals(ApplicationInfo.CATEGORY_GAME, phone.applicationInfo.category)
    }
}
