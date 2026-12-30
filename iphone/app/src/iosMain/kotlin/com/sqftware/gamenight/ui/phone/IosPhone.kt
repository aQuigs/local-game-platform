package com.sqftware.gamenight.ui.phone

import androidx.compose.runtime.Composable
import com.sqftware.gamenight.iphone.label
import com.sqftware.gamenight.iphone.top
import com.sqftware.gamenight.iphone.window
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.writeString
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSBundle
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIColor
import platform.UIKit.UIPasteboard
import platform.UIKit.popoverPresentationController

@Composable
fun phone(): Phone = IosPhone

private object IosPhone : Phone {
    override val appVersion get() = listOf("CFBundleShortVersionString", "CFBundleVersion").joinToString(".") { NSBundle.mainBundle.objectForInfoDictionaryKey(it)?.toString().orEmpty() }
    override val animates get() = !UIAccessibilityIsReduceMotionEnabled()

    /** In the words that Android has for it. */
    override fun dayOf(moment: Instant): String {
        val days = daysSince(moment)

        return when {
            days <= 0 -> "Today"
            days == 1L -> "Yesterday"
            days < 7 -> "$days days ago"
            else -> (if (moment.isThisYear) DayThisYear else Day).stringFromDate(moment.date)
        }
    }

    override fun copy(text: String) {
        UIPasteboard.generalPasteboard.string = text
    }

    override fun copiedText() = UIPasteboard.generalPasteboard.string.orEmpty()

    override fun share(text: String) = send(text)

    override suspend fun share(name: String, lines: Sequence<String>) {
        val path = Path(NSTemporaryDirectory(), name)

        withContext(Dispatchers.IO) {
            SystemFileSystem.sink(path).buffered().use { file -> for (line in lines) file.writeString("$line\n") }
        }
        send(NSURL.fileURLWithPath("$path"))
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun send(what: Any) {
        val screen = top() ?: return
        val sheet = UIActivityViewController(listOf(what), null)

        // An iPad has it come out of some place on the screen, and stops the app where it is told none
        sheet.popoverPresentationController?.run {
            sourceView = screen.view
            sourceRect = screen.view.bounds
        }
        screen.presentViewController(sheet, animated = true, completion = null)
    }

    /** On the window itself, as iOS has nothing of the kind, and where no touch is stopped by it. */
    @OptIn(ExperimentalForeignApi::class)
    override fun say(words: String) {
        val window = window() ?: return
        val (wide, high) = window.bounds.useContents { size.width to size.height }
        val label = label(words).apply {
            backgroundColor = UIColor.blackColor.colorWithAlphaComponent(0.85)
            layer.cornerRadius = 16.0
            clipsToBounds = true
        }
        val (needed, tall) = label.sizeThatFits(CGSizeMake(wide - 96, high)).useContents { width + 32 to height + 24 }

        label.setFrame(CGRectMake((wide - needed) / 2, high - tall - 72, needed, tall))
        window.addSubview(label)
        MainScope().launch {
            delay(4.seconds)
            label.removeFromSuperview()
        }
    }

    override fun openAppSettings() {
        NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let { UIApplication.sharedApplication.openURL(it, emptyMap<Any?, Any>(), null) }
    }
}

private fun daysSince(moment: Instant): Long = NSCalendar.currentCalendar.run {
    components(NSCalendarUnitDay, fromDate = startOfDayForDate(moment.date), toDate = startOfDayForDate(NSDate()), options = 0u).day
}

// Slow to make, and a long list asks for many days
private val DayThisYear by lazy { NSDateFormatter().apply { setLocalizedDateFormatFromTemplate("MMMd") } }
private val Day by lazy { NSDateFormatter().apply { setLocalizedDateFormatFromTemplate("yMMMd") } }

private val Instant.isThisYear get() = NSCalendar.currentCalendar.isDate(date, equalToDate = NSDate(), toUnitGranularity = NSCalendarUnitYear)

private val Instant.date get() = NSDate.dateWithTimeIntervalSince1970(toEpochMilliseconds() / 1000.0)
