package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.ui.theme.insideRail

/** What pops up at a table for a moment: [message] in at most [mostLines], under its [title] if any, which a touch anywhere on it [onTouch]es, as its [actionLabel] may say. */
class PopUp(val title: String?, override val message: String, val onTouch: () -> Unit, val mostLines: Int = 2, override val actionLabel: String? = null) : SnackbarVisuals {
    override val withDismissAction = false
    override val duration = SnackbarDuration.Short
}

/** Where what pops up shows, one at a time, whatever pops each up. */
val LocalPopUps = staticCompositionLocalOf<SnackbarHostState?> { null }

/** [content], with what pops up over its top, since a player's own cards and buttons are at the foot. */
@Composable
fun PoppingUp(content: @Composable () -> Unit) {
    val host = remember { SnackbarHostState() }

    Box(propagateMinConstraints = true) {
        CompositionLocalProvider(LocalPopUps provides host, content)
        SnackbarHost(host, Modifier.wrapContentSize(Alignment.TopCenter).insideRail().padding(4.dp)) {
            val popUp = it.visuals as PopUp

            Surface(popUp.onTouch, Modifier.widthIn(max = 400.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 6.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Without links, since a tap anywhere on it does what it is for
                    Words(popUp.title, AnnotatedString(popUp.message), Modifier.weight(1f, fill = false), popUp.mostLines)
                    popUp.actionLabel?.let { Text(it, Modifier.padding(end = 14.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }
}

/** [text], under its [heading] if it has one, as of who said it. */
@Composable
internal fun Words(heading: String?, text: AnnotatedString, modifier: Modifier = Modifier, mostLines: Int = Int.MAX_VALUE) {
    Column(modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
        heading?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium) }
        Text(text, style = MaterialTheme.typography.bodyLarge, maxLines = mostLines, overflow = TextOverflow.Ellipsis)
    }
}
