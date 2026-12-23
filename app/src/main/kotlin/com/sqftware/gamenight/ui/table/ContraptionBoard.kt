package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** A [com.sqftware.gamenight.table.Contraption] while it is set, cranked and goes off. */
internal val ContraptionBoard = Whole(aspect = 1.2f) { pile, _, _, modifier ->
    Box(modifier.fillMaxSize().semantics { contentDescription = pile.label })
}
