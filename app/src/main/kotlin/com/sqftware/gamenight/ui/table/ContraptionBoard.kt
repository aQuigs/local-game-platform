package com.sqftware.gamenight.ui.table

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.view.Surface
import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.rubbed
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.ui.pieces.LocalInLesson
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.withContext

/** How high the row under what is in sight is, and how many pixels to a dp are worth drawing. */
private val RowHigh = 48.dp
private const val DENSE = 2.5f

private val Corners = RoundedCornerShape(12.dp)

/** What there is to turn to. */
private val Turnable = LoosePiece.entries.map(Step::Loose) + Step.Crank

/** A [Contraption] as it is built, set and cranked and goes off, as large as leaves the cheese beside it to be seen, over the row of its pieces and its crank. */
internal val ContraptionBoard = Whole(aspect = 1.35f, isAsWide = true) { pile, ui, touches, modifier -> Handled(pile, ui, touches, modifier) }

/** The trap as the newest snapshot has it. The row of its pieces keeps its place while they are not offered, for the trap to stay where it is. */
@Composable
private fun Handled(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val shows = pile.pieces.firstNotNullOfOrNull { it as? Contraption } ?: return
    val going = pile.pieces.firstNotNullOfOrNull { it as? ChainReaction }
    val mice = pile.pieces.filterIsInstance<Token>().map { it.picture % TokenSheet.ROOM }
    val held = touches.live { it.hold }

    val say by rememberUpdatedState { trap: Contraption -> held?.let { (seat, hold) -> touches.onMove(seat, hold.copy(held = trap)) } ?: Unit }
    val hear by rememberUpdatedState(LocalHeard.current)
    val kept by rememberUpdatedState(LocalKept.current)
    fun keep(cue: Cue, part: Float) = kept(cue, part, rubbed(part.toDouble()).toFloat())

    val due = remember { Channel<Unit>(Channel.CONFLATED) }
    val sights = remember { Channel<SolidSight>(Channel.CONFLATED) }
    val hands = remember { TrapHands({ say(it) }, { hear(it) }, ::keep) { due.trySend(Unit) } }
    val density = LocalDensity.current.density
    val resources = LocalResources.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    // From the first frame on, since a fraction of all the seconds that a phone has been on is too coarse
    val time = remember { var from = 0L; { nanos: Long -> if (from == 0L) from = nanos; (nanos - from) / 1e9f } }

    LaunchedEffect(shows, going, mice, held != null) { withFrameNanos { hands.show(shows, going, mice, offered = held != null, time(it)) } }
    LaunchedEffect(size) {
        due.trySend(Unit)
        if (size != IntSize.Zero) for (one in due) withFrameNanos { sights.trySend(hands.sight(size.toSize() / density, time(it))) }
    }
    DisposableEffect(Unit) { onDispose { for (cue in listOf(Cue.CRANK_TURNING, Cue.GUTTER_ROLLING)) keep(cue, 0f) } }

    Column(modifier) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag(pileTag(pile.id))
                .semantics { contentDescription = pile.label.shown() }
                .systemGestureExclusion()
                .onSizeChanged { size = it }
                .pointerInput(density) {
                    awaitPointerEventScope {
                        while (true) for (change in awaitPointerEvent().changes) {
                            val id = change.id.value
                            val at = change.position / density

                            if (change.changedToDown()) hands.down(id, at)
                            if (change.positionChanged()) hands.move(id, at, (change.uptimeMillis - change.previousUptimeMillis).coerceAtLeast(8) / 1000f)
                            if (change.changedToUpIgnoreConsumed()) hands.up(id)
                            change.consume()
                        }
                    }
                },
        ) {
            val fine = minOf(1f, DENSE / density)

            AndroidEmbeddedExternalSurface(Modifier.matchParentSize().clip(Corners), isOpaque = false, surfaceSize = IntSize((size.width * fine).roundToInt(), (size.height * fine).roundToInt())) {
                onSurface { surface, _, _ ->
                    surface.onChanged { _, _ -> due.trySend(Unit) }
                    due.trySend(Unit)
                    draw(sights, resources, surface)
                }
            }
        }

        if (held != null && shows.isBuilt) PieceTabs(hands.step, hands.isSet, hands::turnTo) else if (!LocalInLesson.current) Spacer(Modifier.height(RowHigh))
    }
}

/** Draws each of the [sights] of the trap, or the newest once it is slower than those come, on a thread of its own, since only one may use what it draws with. */
private suspend fun draw(sights: ReceiveChannel<SolidSight>, resources: Resources, surface: Surface) = Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { alone ->
    withContext(alone) {
        val print = BitmapFactory.decodeResource(resources, R.drawable.mousetrap, BitmapFactory.Options().apply { inScaled = false })

        SolidPicture(ContraptionPlan.drawn.solid, ContraptionPlan.shapes, print, surface).use { picture -> for (sight in sights) picture.draw(sight) }
    }
}

/** Every loose piece and the crank, which waits for all of those, with the one that is in sight marked. */
@Composable
private fun PieceTabs(step: Step, isSet: Boolean, onTurn: (Step) -> Unit) = PrimaryTabRow(Turnable.indexOf(step).coerceAtLeast(0), Modifier.height(RowHigh), containerColor = Color.Transparent) {
    for (tab in Turnable) {
        val isOpen = tab != Step.Crank || isSet

        Tab(tab == step, { onTurn(tab) }, Modifier.height(RowHigh).alpha(if (isOpen) 1f else 0.38f), isOpen, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
            Text(if (tab is Step.Loose) capitalized(tab.piece.name) else "Crank", Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, MaterialTheme.typography.titleSmall.fontSize))
        }
    }
}
