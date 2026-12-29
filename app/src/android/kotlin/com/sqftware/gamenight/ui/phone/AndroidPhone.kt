package com.sqftware.gamenight.ui.phone

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.sqftware.gamenight.ui.appVersion
import com.sqftware.gamenight.ui.copiedText
import com.sqftware.gamenight.ui.copy
import com.sqftware.gamenight.ui.share
import kotlin.time.Instant

@Composable
fun phone(): Phone = LocalContext.current.let { context -> remember(context) { AndroidPhone(context) } }

internal class AndroidPhone(private val context: Context) : Phone {
    override val appVersion get() = context.appVersion
    override val animates get() = ValueAnimator.areAnimatorsEnabled()

    override fun dayOf(moment: Instant) =
        DateUtils.getRelativeTimeSpanString(moment.toEpochMilliseconds(), System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS, DateUtils.FORMAT_ABBREV_MONTH).toString()

    override fun copy(text: String) = context.copy(text)

    override fun copiedText() = context.copiedText()

    override fun share(text: String) = context.share(text)

    override suspend fun share(name: String, lines: Sequence<String>) = context.share(name, lines)

    override fun say(words: String) = Toast.makeText(context, words, Toast.LENGTH_LONG).show()

    override fun openAppSettings() =
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
