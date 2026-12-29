package com.sqftware.gamenight.ui.lobby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Goal
import com.sqftware.gamenight.platform.Prize
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Choices
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.SwitchRow
import com.sqftware.gamenight.ui.measure
import com.sqftware.gamenight.ui.phone.KeepScreenOn
import com.sqftware.gamenight.ui.saying
import com.sqftware.gamenight.ui.table.marked
import com.sqftware.gamenight.ui.text
import com.sqftware.gamenight.ui.title

/** What a night for [prize] may be played to. */
private fun Goal.targets(prize: Prize) = when (prize) {
    Prize.PLACES -> listOf(10, 20, 30, 50)
    Prize.WINS -> listOf(3, 5, 7, 10)
    Prize.MONEY -> listOf(200_000, 300_000, 500_000, 1_000_000).map { it + toppedUp }
}

private val buyIns = listOf(1_000, 5_000, 20_000, 50_000)

/** The host picks what the night is played for, and how much of it wins. It may already be played for a [goal]. */
@Composable
fun GoalScreen(goal: Goal?, onPlay: (Goal) -> Unit, onBack: () -> Unit) {
    val before = goal ?: Goal()
    var prize by rememberSaveable { mutableStateOf(before.prize) }
    var target by rememberSaveable { mutableStateOf(before.target) }
    var buyIn by rememberSaveable { mutableIntStateOf(before.buyIn) }
    val picked = before.copy(prize = prize, target = target, buyIn = buyIn)

    KeepScreenOn()

    Page(
        stringResource(R.string.night),
        onBack,
        footer = { Button(onClick = { onPlay(picked) }, Modifier.fillMaxWidth()) { Text(stringResource(if (goal == null) R.string.night_start else R.string.night_change)) } },
    ) {
        Caption(stringResource(R.string.night_text))

        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.night_prize), style = MaterialTheme.typography.titleMedium)
            Choices("prize", Prize.entries, prize, title = { stringResource(it.title) }) {
                if (target != null && it != prize) target = before.targets(it)[1]
                prize = it
            }
        }
        Caption(picked.text)

        if (prize == Prize.MONEY) {
            Text(stringResource(R.string.night_buy_in), style = MaterialTheme.typography.titleMedium)
            Choices("buy-in", buyIns, buyIn, title = { "${(it / 1_000).dollars}k" }) { buyIn = it }
        }

        SwitchRow(stringResource(R.string.night_to_target), target != null, "target") { target = if (it) before.targets(prize)[1] else null }
        target?.let { chosen ->
            Choices("target", before.targets(prize), chosen, title = { prize.measure.marked(it) }) { target = it }
            Caption(prize.saying(chosen))
        } ?: Caption(stringResource(R.string.night_endless))
    }
}
