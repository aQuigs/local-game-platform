package com.sqftware.gamenight.ui.table

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.ui.phone.KeepScreenOn
import com.sqftware.gamenight.ui.theme.insideRail
import kotlinx.coroutines.delay

private const val COUNT = 3

/** A race between [racers] who share a phone, which the first to touch their button wins. The count gives them time to put it down between them. */
@Composable
fun Race(racers: List<Player>, said: String?, role: Role, onWon: (Player) -> Unit) {
    val count by produceState(COUNT) {
        while (value > 0) {
            delay(1_000)
            value--
        }
    }
    var leaving by rememberSaveable { mutableStateOf(false) }

    BackHandler { leaving = true }
    KeepScreenOn()

    Column(Modifier.fillMaxSize().insideRail().padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
        if (said != null) {
            Text(said, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        }
        Text(stringResource(R.string.race_put_down), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Text(if (count > 0) "$count" else stringResource(R.string.race_go), style = MaterialTheme.typography.displayMedium)

        for (racer in racers) {
            Button(onClick = { onWon(racer) }, Modifier.fillMaxWidth().weight(1f), enabled = count == 0, shape = RoundedCornerShape(20.dp)) {
                Text(racer.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            }
        }
    }

    if (leaving) {
        Leaving(role, over = false, onStay = { leaving = false })
    }
}
