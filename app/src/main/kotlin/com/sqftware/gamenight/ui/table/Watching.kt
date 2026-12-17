package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.sqftware.gamenight.R
import com.sqftware.gamenight.ui.theme.LocalTableColors

/**
 * Where a seat's cards and buttons would be, on a device that only watches: that it does, and [words] on what next. While the table is held
 * up, what it is held up by says instead, with the way out of it.
 */
@Composable
internal fun Watching(words: String, holdup: Holdup?, margin: Dp) {
    val said = if (holdup == null) words else holdup.words

    TableBar(Modifier.outTo(margin), margin) {
        Icon(painterResource(R.drawable.ic_show), contentDescription = null, Modifier.size(22.dp), LocalTableColors.current.playable)
        Text(stringResource(R.string.table_watching), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        said?.let {
            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(it, Modifier.weight(1f, fill = false), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        holdup?.let { OutlinedButton(it.onWayOut) { Text(it.wayOut) } }
    }
}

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
