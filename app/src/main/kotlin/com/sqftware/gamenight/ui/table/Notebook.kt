package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.ui.Mark
import com.sqftware.gamenight.ui.theme.Cloth
import com.sqftware.gamenight.ui.theme.insideRail

/** What a touch on a place in a notebook writes there, after what is there now. */
private val MARKS = listOf("", "✗", "✓")

/** What a player has penciled in on each line, in the column of each seat. */
class Pencil {
    private val marks = mutableStateMapOf<Pair<String, Seat>, String>()

    operator fun get(line: String, seat: Seat): String = marks[line to seat].orEmpty()

    fun touch(line: String, seat: Seat) {
        marks[line to seat] = MARKS[(MARKS.indexOf(this[line, seat]) + 1) % MARKS.size]
    }
}

/** The marks of each seat played here in the latest game, which no other device is told of. They outlast its line. */
class Notebooks {
    private var latest: Any? = null
    private val pencils = mutableMapOf<Seat, Pencil>()

    /** [match] tells the game from any other. */
    operator fun get(match: Any?, seat: Seat): Pencil {
        if (match != latest) pencils.clear()
        latest = match

        return pencils.getOrPut(seat, ::Pencil)
    }
}

@Composable
internal fun NotebookMark(onOpen: () -> Unit) = Mark(stringResource(R.string.notebook), onOpen) { Text("✎", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge) }

/** What a seat has seen for itself, over the whole screen, to add to with a [pencil]. */
@Composable
fun Notebook(sheet: Sheet, seats: List<SeatUi>, pencil: Pencil, onClose: () -> Unit) = Dialog(onDismissRequest = onClose, DialogProperties(usePlatformDefaultWidth = false)) {
    Cloth {
        Column(Modifier.fillMaxSize().insideRail().padding(12.dp), Arrangement.spacedBy(Gap)) {
            ScoreSheet(sheet, seats, Modifier.weight(1f), pencil = pencil)
            Button(onClick = onClose, Modifier.fillMaxWidth()) { Text(stringResource(R.string.how_to_play_close)) }
        }
    }
}
