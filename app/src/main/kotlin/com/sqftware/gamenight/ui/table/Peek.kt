package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import kotlinx.coroutines.delay

internal val PeekSize = 48.dp

/** With none of the faces in a pile of one of [theirs] that its own player, who is about to be handed this screen, may not see. */
fun TableView.keptFrom(theirs: Map<Seat, TableView>): TableView = copy(
    piles = piles.map { pile ->
        val own = theirs[pile.id.seat] ?: return@map pile

        pile.showing(pile.pieces.mapIndexed { position, card -> card?.seenAlsoAs(own[PiecePlace(pile.id, position)]) })
    },
)

/** What everyone may see: the faces that [others] are shown too, no secrets, and a notebook that is blank. */
fun TableView.seenAlsoBy(others: List<TableView>): TableView =
    copy(
        piles = piles.map { it.seenAlsoBy(others) },
        facts = if (others.isEmpty() && !hasSecrets) facts else facts.filterNot { it.isSecret },
        notebook = if (others.isEmpty()) notebook else notebook?.run { copy(lines = lines.map { it.copy(marks = emptyList()) }) },
    )

private fun PileView.seenAlsoBy(others: List<TableView>): PileView {
    // Whether there is anything in a hole may be a secret too, but what another sees there may be theirs
    if (place is PilePlace.Cell && pieces.isEmpty()) return others.firstNotNullOfOrNull { other -> other.piles.find { it.id == id && null in it.pieces } } ?: this

    val seen = pieces.mapIndexed { position, piece -> others.fold(piece) { seen, other -> seen?.seenAlsoAs(other[PiecePlace(id, position)]) } }

    // How many are alike would tell which they are, as would what only its own player is told of one, or of them all
    return showing(seen).copy(counts = if (seen == pieces) counts else emptyList(), heading = heading.takeIf { others.all { other -> other.pile(id)?.heading == it } }.orEmpty(), tags = tags.filter { (position, tag) -> others.all { it.pile(id)?.tags?.get(position) == tag } })
}

/** With its pieces as they are [seen], and no mark on one that now lies face down, which would tell of it. */
private fun PileView.showing(seen: List<Piece?>): PileView {
    val hidden = pieces.indices.filter { pieces[it] != null && seen[it] == null }.toSet()

    return copy(pieces = seen, faded = faded - hidden, glow = glow - hidden)
}

/** A look at cards that lie face down, since others see this screen: it lasts while its button is held, or from one tap on it to the next. */
class Peek(val isOpen: Boolean, val presses: MutableInteractionSource, val toggle: () -> Unit, val end: () -> Unit)

/**
 * The look it takes to see what this screen [hides] from the others, if anything, such as the [secrets] there are. It ends once nothing is
 * hidden, or other piles are: by then everyone looks on, and nobody has asked to see what is there.
 */
@Composable
fun rememberPeek(hides: Boolean, secrets: List<PileId>): Peek? = key(hides, secrets) {
    val presses = remember { MutableInteractionSource() }
    val pressed by presses.collectIsPressedAsState()
    var kept by remember { mutableStateOf(false) }

    // Nor is it to be seen among the recent apps, or by whoever next picks up the phone
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { kept = false }

    Peek(isOpen = kept || pressed, presses, toggle = { kept = !kept }, end = { kept = false }).takeIf { hides }
}

@Composable
fun PeekButton(peek: Peek, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    // A tap meant to hide the last player's hand must not show the next one's
    val settled by produceState(initialValue = false) {
        delay(SETTLE_MILLIS)
        value = true
    }

    Box(
        modifier
            .size(PeekSize)
            .clip(CircleShape)
            .background(if (peek.isOpen) colors.secondaryContainer else colors.primary)
            .combinedClickable(peek.presses, ripple(), enabled = settled, role = Role.Button, onLongClick = peek.end, onClick = peek.toggle),
        Alignment.Center,
    ) {
        Icon(
            painterResource(if (peek.isOpen) R.drawable.ic_hide else R.drawable.ic_show),
            stringResource(if (peek.isOpen) R.string.table_hide else R.string.table_show),
            tint = if (peek.isOpen) colors.onSecondaryContainer else colors.onPrimary,
        )
    }
}
