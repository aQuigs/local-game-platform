package com.sqftware.gamenight.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.platform.Examples
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.ui.table.GlimpseTable

/**
 * The game called [game], wherever it is listed: its picture, and under that its name and no more than [detailLines] of [detail], with a checkbox if it
 * [isChecked] or not, and whatever else is [over] them. Holding it pops up what the game is, and so does a tap where that has nothing else to do.
 */
@Composable
fun GameTile(
    game: String,
    detail: String,
    modifier: Modifier = Modifier,
    isChecked: Boolean? = null,
    detailLines: Int = 1,
    onTap: (() -> Unit)? = null,
    over: @Composable BoxScope.() -> Unit = {},
) {
    // A guest's may be one that only another version of the app has
    val known = remember(game) { Catalog.find { it.name == game } }
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val open = { isOpen = true }
    val checked = if (isChecked == null) modifier else modifier.semantics { toggleableState = ToggleableState(isChecked) }
    val touched = checked.clip(CardDefaults.shape).combinedClickable(
        role = if (isChecked == null) Role.Button else Role.Checkbox,
        onLongClickLabel = stringResource(R.string.overview),
        onLongClick = open.takeIf { known != null },
        onClick = onTap ?: open,
    )

    Card(touched) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(start = 2.dp, top = 20.dp, end = 2.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                GamePicture(game, Modifier.size(56.dp))
                Spacer(Modifier.height(6.dp))
                Text(LocalWording.current.of(game), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = detailLines, overflow = TextOverflow.Ellipsis)
            }
            if (isChecked != null) Checkbox(isChecked, onCheckedChange = null, Modifier.align(Alignment.TopEnd).padding(6.dp))
            over()
        }
    }
    if (known != null && isOpen) Overview(known) { isOpen = false }
}

/** What [game] is, in a few words and in a few moves of it. */
@Composable
private fun Overview(game: Game<*>, onClose: () -> Unit) {
    val wording = LocalWording.current
    val glimpse by produceState<Example?>(null, game) { value = Examples.glimpseOf(game) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(wording.of(game.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp)) {
                GlimpseTable(glimpse)
                Text(wording.of(game.overview), style = MaterialTheme.typography.bodyLarge)
                Caption(stringResource(R.string.overview_traits, stringResource(game.traits.length.title), stringResource(game.traits.difficulty.title)))
            }
        },
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.how_to_play_close)) } },
    )
}
