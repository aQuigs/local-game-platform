package com.sqftware.gamenight.ui

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.wordsFor

/** The way back to [table]. While that is not [isLive] it is gray, and a touch only has [onTell] say so. */
@Composable
fun RejoinButton(label: String, table: OpenTable, isLive: Boolean, onRejoin: () -> Unit, onTell: (String) -> Unit, modifier: Modifier = Modifier) {
    val notLive = stringResource(R.string.rejoin_not_live, LocalResources.current.wordsFor(table).startingTable)
    val lit = ButtonDefaults.buttonColors()

    Button(
        onClick = { if (isLive) onRejoin() else onTell(notLive) },
        // Not the button's own way to be disabled, which would leave a touch unanswered
        if (isLive) modifier else modifier.semantics { disabled() },
        colors = if (isLive) lit else lit.copy(containerColor = lit.disabledContainerColor, contentColor = lit.disabledContentColor),
    ) {
        Text(label, textAlign = TextAlign.Center)
    }
}
