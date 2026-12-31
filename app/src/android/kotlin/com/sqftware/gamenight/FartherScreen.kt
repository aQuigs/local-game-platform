package com.sqftware.gamenight

import android.content.Context
import android.content.res.Configuration
import android.view.Display
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/** As a car's screen is read from its seats: this makes a button of 48dp the 64dp that Android Auto asks for. */
private const val LARGER = 4f / 3

/** What the smallest phone has across, which every screen fits in. */
private const val LEAST = 360f

/** Whether this is shown on the phone's own screen, rather than on a car's. */
internal val Context.isOnPhone get() = ContextCompat.getDisplayOrDefault(this).displayId == Display.DEFAULT_DISPLAY

/**
 * What to change for a screen that is not the phone's own, as a car's, or null for the phone's. It is farther from its players, so all of it is drawn
 * larger, but no more than leaves it as much room as the smallest phone on its side.
 */
internal fun Context.asSeenFromFartherAway(): Configuration? {
    if (isOnPhone) return null

    val screen = resources.configuration
    val larger = (screen.smallestScreenWidthDp / LEAST).coerceIn(1f, LARGER)

    return Configuration().apply {
        densityDpi = (screen.densityDpi * larger).roundToInt()
        screenWidthDp = (screen.screenWidthDp / larger).roundToInt()
        screenHeightDp = (screen.screenHeightDp / larger).roundToInt()
        smallestScreenWidthDp = (screen.smallestScreenWidthDp / larger).roundToInt()
    }
}
