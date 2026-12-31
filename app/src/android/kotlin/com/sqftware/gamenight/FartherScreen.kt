package com.sqftware.gamenight

import android.content.Context
import android.content.res.Configuration
import android.view.Display
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/** As a car's screen is read from its seats: this makes a button of 48dp the 64dp that Android Auto asks for. */
private const val LARGER = 4f / 3

/** What the smallest phone has across and along, which every screen fits in. */
private const val LEAST_ACROSS = 360f
private const val LEAST_ALONG = 640f

/** The screen this is shown on. */
internal val Context.screen: Display get() = ContextCompat.getDisplayOrDefault(this)

/** Whether that is the phone's own, rather than a car's. */
internal val Context.isOnPhone get() = screen.displayId == Display.DEFAULT_DISPLAY

/**
 * What to change for a screen that is not the phone's own, as a car's, or null for the phone's. It is farther from its players, so all of it is drawn
 * larger, but no more than leaves it as much room as the smallest phone, held as it is.
 */
internal fun Context.asSeenFromFartherAway(): Configuration? {
    if (isOnPhone) return null

    val seen = resources.configuration
    val along = maxOf(seen.screenWidthDp, seen.screenHeightDp)
    val larger = minOf(seen.smallestScreenWidthDp / LEAST_ACROSS, along / LEAST_ALONG).coerceIn(1f, LARGER)

    return Configuration().apply {
        densityDpi = (seen.densityDpi * larger).roundToInt()
        screenWidthDp = (seen.screenWidthDp / larger).roundToInt()
        screenHeightDp = (seen.screenHeightDp / larger).roundToInt()
        smallestScreenWidthDp = (seen.smallestScreenWidthDp / larger).roundToInt()
    }
}
