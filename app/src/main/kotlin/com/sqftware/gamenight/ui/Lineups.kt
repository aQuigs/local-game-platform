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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Lineup
import com.sqftware.gamenight.platform.Prize

val Prize.title get() = when (this) {
    Prize.PLACES -> R.string.prize_places
    Prize.WINS -> R.string.prize_wins
}

val Prize.text get() = when (this) {
    Prize.PLACES -> R.string.prize_places_text
    Prize.WINS -> R.string.prize_wins_text
}

/** What a player has some of. */
private val Prize.unit get() = when (this) {
    Prize.PLACES -> R.string.prize_points
    Prize.WINS -> R.string.prize_wins
}

/** The games of a [lineup] in order, which are played and up next, and what they are played for. */
@Composable
fun LinedUp(lineup: Lineup) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Caption(stringResource(lineup.prize.text))

        lineup.games.forEachIndexed { index, game ->
            val color = if (index == lineup.played) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp)) {
                Text("${index + 1}", color = color, style = MaterialTheme.typography.bodyLarge)
                Text(LocalWording.current.of(game), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)

                if (index <= lineup.played) {
                    Text(stringResource(if (index < lineup.played) R.string.lineup_played else R.string.lineup_next), color = color, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** How everyone stands in a [lineup], with what its last game gave them, and who won once it is over. There is nothing to say before its first has ended. */
@Composable
fun LineupScores(lineup: Lineup) {
    if (lineup.scores.isEmpty()) return

    val winners = lineup.winners

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (winners.isNotEmpty()) {
            val said = stringResource(if (winners.size == 1) R.string.lineup_wins else R.string.lineup_tie, winners.joinToString())

            Text(said, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        }

        TallyLine(stringResource(R.string.lineup_after, lineup.played, lineup.games.size), listOf("", stringResource(lineup.prize.unit)), MaterialTheme.typography.labelMedium)

        for ((player, total, gained) in lineup.scores) {
            TallyLine(player, listOf(if (gained > 0) "+$gained" else "", "$total"), MaterialTheme.typography.bodyLarge, Modifier.semantics(mergeDescendants = true) {})
        }
    }
}
