package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Tally

/** Games played, won and lost, a line for each of those [rows] names. */
@Composable
fun Tallies(rows: List<Pair<String, Tally>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Each line is read out with the words that head its columns
        val heads = listOf(R.string.tally_played, R.string.tally_won, R.string.tally_lost).map { stringResource(it) }
        Line("", heads, MaterialTheme.typography.labelMedium, Modifier.clearAndSetSemantics {})

        for ((name, tally) in rows) {
            val described = stringResource(R.string.tally_described, name, tally.played, tally.won, tally.lost)
            val counts = listOf(tally.played, tally.won, tally.lost).map { "$it" }

            Line(name, counts, MaterialTheme.typography.bodyLarge, Modifier.clearAndSetSemantics { contentDescription = described })
        }
    }
}

@Composable
private fun Line(name: String, columns: List<String>, style: TextStyle, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(name, Modifier.weight(2f), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)

        for (column in columns) {
            Text(column, Modifier.weight(1f), style = style, textAlign = TextAlign.End, maxLines = 1)
        }
    }
}
