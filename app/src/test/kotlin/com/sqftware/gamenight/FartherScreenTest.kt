package com.sqftware.gamenight

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.hardware.display.DisplayManager
import android.view.Display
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

    private fun on(display: Int) = phone.createDisplayContext(phone.getSystemService(DisplayManager::class.java).getDisplay(display))

    private fun on(screen: String) = on(ShadowDisplayManager.addDisplay(screen))

    @Test
    fun aCarsScreenIsDrawnAThirdLarger() {
        val larger = checkNotNull(on("w960dp-h540dp-land-mdpi").asSeenFromFartherAway())

        assertEquals(listOf(213, 720, 405, 405), listOf(larger.densityDpi, larger.screenWidthDp, larger.screenHeightDp, larger.smallestScreenWidthDp))
    }

    @Test
    fun aSmallScreenIsLeftAsMuchRoomAsThePhoneHeldAsItIs() {
        fun room(screen: String) = checkNotNull(on(screen).asSeenFromFartherAway()).run { screenWidthDp to screenHeightDp }

        assertEquals("on its side", 640 to 384, room("w800dp-h480dp-land-mdpi"))
        assertEquals("as low as one", 686 to 360, room("w800dp-h420dp-land-mdpi"))
        assertEquals("upright", 612 to 640, room("w660dp-h690dp-port-mdpi"))
    }

    @Test
    fun thePhonesOwnScreenIsLeftAsItIs() = assertNull(on(Display.DEFAULT_DISPLAY).asSeenFromFartherAway())

    @Test
    fun androidAutoFindsTheGame() {
        val found = phone.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.CAR_LAUNCHER").setPackage(phone.packageName), 0)

        assertEquals(listOf(MainActivity::class.java.name), found.map { it.activityInfo.name })
        assertEquals(ApplicationInfo.CATEGORY_GAME, phone.applicationInfo.category)
    }
}
