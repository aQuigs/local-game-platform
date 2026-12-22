package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.sqftware.gamenight.platform.Goal
import com.sqftware.gamenight.platform.Prize
import com.sqftware.gamenight.platform.Standing
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.ui.table.marked
import com.sqftware.gamenight.ui.table.written

val Prize.title get() = when (this) {
    Prize.PLACES -> R.string.prize_places
    Prize.WINS -> R.string.prize_wins
    Prize.MONEY -> R.string.prize_money
}

/** How it is counted. */
val Goal.text: String
    @Composable get() = when (prize) {
        Prize.PLACES -> stringResource(R.string.prize_places_text)
        Prize.WINS -> stringResource(R.string.prize_wins_text)
        Prize.MONEY -> stringResource(R.string.prize_money_text, start.dollars, buyIn.dollars)
    }

/** What a player has some of. */
private val Prize.unit get() = when (this) {
    Prize.PLACES -> R.string.prize_points
    Prize.WINS -> R.string.prize_wins
    Prize.MONEY -> R.string.prize_money
}

/** What it is counted in. */
val Prize.measure get() = if (this == Prize.MONEY) Measure.DOLLARS else Measure.COUNT

/** How much of it wins the night. */
@Composable
fun Prize.saying(target: Int): String = stringResource(
    when (this) {
        Prize.PLACES -> R.string.prize_places_target
        Prize.WINS -> R.string.prize_wins_target
        Prize.MONEY -> R.string.prize_money_target
    },
    measure.written(target),
)

/** How everyone stands in a night that is played for [goal], with what the last game gave them, and who has won it. There is nothing to say before its first game has ended. */
@Composable
fun NightScores(goal: Goal, standings: List<Standing>) {
    if (standings.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        goal.winner(standings)?.let {
            Text(stringResource(R.string.night_won, it), Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        }

        val heads = listOf(stringResource(R.string.night_last), stringResource(goal.prize.unit))
        TallyLine(goal.target?.let { stringResource(R.string.night_target, goal.prize.measure.marked(it)) }.orEmpty(), heads, MaterialTheme.typography.labelMedium)

        for ((player, _, score, gained) in standings) {
            val change = if (gained == 0) "" else (if (gained > 0) "+" else "") + goal.prize.measure.written(gained)

            TallyLine(player, listOf(change, goal.prize.measure.written(score)), MaterialTheme.typography.bodyLarge, Modifier.semantics(mergeDescendants = true) {})
        }
    }
}
