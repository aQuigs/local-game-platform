package com.sqftware.gamenight.ui.lobby

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.sqftware.gamenight.ui.Buttons
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Choices
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.SwitchRow
import com.sqftware.gamenight.ui.measure
import com.sqftware.gamenight.ui.saying
import com.sqftware.gamenight.ui.table.marked
import com.sqftware.gamenight.ui.text
import com.sqftware.gamenight.ui.title

private val Prize.targets get() = when (this) {
    Prize.PLACES -> listOf(10, 20, 30, 50)
    Prize.WINS -> listOf(3, 5, 7, 10)
    Prize.MONEY -> listOf(200_000, 300_000, 500_000, 1_000_000)
}

/** The host picks what the night is played for, and how much of it wins. It may already be played for a [goal]. */
@Composable
fun GoalScreen(goal: Goal?, onPlay: (Goal) -> Unit, onBack: () -> Unit) {
    var prize by rememberSaveable { mutableStateOf(goal?.prize ?: Prize.PLACES) }
    var target by rememberSaveable { mutableStateOf(goal?.target) }

    BackHandler(onBack = onBack)
    KeepScreenOn()

    Page(
        footer = {
            Buttons(Modifier.fillMaxWidth(), Alignment.End) {
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                Button(onClick = { onPlay(Goal(prize, target)) }) { Text(stringResource(if (goal == null) R.string.night_start else R.string.night_change)) }
            }
        },
    ) {
        PageTitle(stringResource(R.string.night))
        Caption(stringResource(R.string.night_text))

        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.night_prize), style = MaterialTheme.typography.titleMedium)
            Choices("prize", Prize.entries, prize, title = { stringResource(it.title) }) {
                if (target != null && it != prize) target = it.targets[1]
                prize = it
            }
        }
        Caption(stringResource(prize.text))

        SwitchRow(stringResource(R.string.night_to_target), target != null, "target") { target = if (it) prize.targets[1] else null }
        target?.let { chosen ->
            Choices("target", prize.targets, chosen, title = { prize.measure.marked(it) }) { target = it }
            Caption(prize.saying(chosen))
        } ?: Caption(stringResource(R.string.night_endless))
    }
}
