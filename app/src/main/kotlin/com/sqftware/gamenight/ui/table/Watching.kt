package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.sqftware.gamenight.R
import com.sqftware.gamenight.ui.WideMark
import com.sqftware.gamenight.ui.theme.LocalTableColors

/**
 * Where a seat's cards and buttons would be, on a device that only watches: that it does, and [words] on what next. While the table is held
 * up, what it is held up by says instead, with any way out of it.
 */
@Composable
internal fun Watching(words: String, ui: TableUi, margin: Dp) {
    val said = ui.holdupWords().ifEmpty { if (ui.holdup == null) words else "" }
    val watching = stringResource(R.string.table_watching)
    // A way out leaves room for the words on why alone, and the eye says the rest
    val onlySaid = ui.holdup != null && said.isNotEmpty()

    TableBar(Modifier.outTo(margin), margin) {
        Icon(painterResource(R.drawable.ic_show), watching.takeIf { onlySaid }, Modifier.size(22.dp), LocalTableColors.current.playable)
        if (!onlySaid) Text(watching, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (!onlySaid && said.isNotEmpty()) Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (said.isNotEmpty()) Text(said, Modifier.weight(1f, fill = false), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        ui.holdup?.let { OutlinedButton(it.onWayOut) { Text(it.wayOut) } }
    }
}

/** How many of [watchers] are at a table without a seat, if any are, on one line or if it [isUpright] no wider than any other mark, for a touch to show who. */
@Composable
internal fun WatchersMark(watchers: List<String>, isUpright: Boolean) {
    if (watchers.isEmpty()) return

    val described = pluralStringResource(R.plurals.table_watchers, watchers.size, watchers.size)
    var isOpen by remember { mutableStateOf(false) }

    Box {
        WideMark(described, { isOpen = true }, isUpright) {
            Icon(painterResource(R.drawable.ic_show), contentDescription = null, Modifier.size(16.dp))
            Fitted("${watchers.size}", MaterialTheme.typography.labelLarge, lines = 1, Modifier.clearAndSetSemantics {})
        }

        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
            Text(stringResource(R.string.table_watching), NamePadding.semantics { heading() }, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            for (name in watchers) Text(name, NamePadding.widthIn(max = 240.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private val NamePadding = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)

/** A bar across the foot of a table, as where a device that only watches would have its cards, with [top] over a row of its [content] kept [padding] in from its sides. */
@Composable
internal fun TableBar(modifier: Modifier, padding: Dp, top: @Composable () -> Unit = { HorizontalDivider() }, content: @Composable RowScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))) {
            top()
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = padding), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically, content)
        }
    }
}

/** Out past the [margin] on either side, to the table's edges. */
private fun Modifier.outTo(margin: Dp) = layout { measurable, constraints ->
    val out = margin.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = out * 2))

    layout(placeable.width - out * 2, placeable.height) { placeable.place(-out, 0) }
}
