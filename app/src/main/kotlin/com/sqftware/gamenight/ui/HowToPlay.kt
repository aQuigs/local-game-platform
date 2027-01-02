package com.sqftware.gamenight.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.HouseRule
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.ui.phone.LetsTouchesThrough
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.table.Replay
import com.sqftware.gamenight.ui.table.StillTable
import com.sqftware.gamenight.ui.theme.Cloth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How long a tip shows, unless the player touches the screen first. */
private const val TIP_MILLIS = 5_000L

/** Of the pieces shown with what they are worth, however many. */
private val PiecesWidth = 88.dp

/** A way to read a [game]'s [guide], beside its name at the head of a page, unless the guide has nothing in it. */
@Composable
fun GuideButton(game: String, guide: Guide) {
    var reading by rememberSaveable { mutableStateOf(false) }

    if (!guide.isEmpty) {
        TextButton(onClick = { reading = true }) { Text(stringResource(R.string.how_to_play)) }
    }
    if (reading) {
        HowToPlay(game, guide, onClose = { reading = false })
    }
}

@Composable
fun Mark(described: String, sign: String, onTouch: () -> Unit, modifier: Modifier = Modifier) =
    Mark(described, onTouch, modifier) { Text(sign, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge) }

@Composable
fun Mark(described: String, @DrawableRes icon: Int, onTouch: () -> Unit, modifier: Modifier = Modifier, isLive: Boolean = true) =
    Mark(described, onTouch, modifier, isLive) { Icon(painterResource(icon), contentDescription = null, Modifier.size(16.dp)) }

/** How wide and high a [Mark] is drawn. */
internal val MarkSize = 28.dp

/** A control for a table, where there is no room for the words it is [described] by. */
@Composable
fun Mark(described: String, onTouch: () -> Unit, modifier: Modifier = Modifier, isLive: Boolean = true, content: @Composable () -> Unit) =
    Small(described, modifier) { OutlinedIconButton(onClick = onTouch, Modifier.size(MarkSize).semantics { contentDescription = described }, enabled = isLive, content = content) }

/** A [Mark] with more on it than one sign, as wide as that takes, or if it [isUpright] as high. */
@Composable
internal fun WideMark(described: String, onTouch: () -> Unit, isUpright: Boolean, content: @Composable () -> Unit) =
    Small(described) {
        Surface(onTouch, Modifier.semantics { contentDescription = described; role = Role.Button }, shape = CircleShape, color = Color.Transparent, contentColor = LocalContentColor.current, border = IconButtonDefaults.outlinedIconButtonBorder(enabled = true)) {
            Pill(isUpright, padding = 8.dp, content = content)
        }
    }

/** Drawn smaller than it can be touched, since every bit of width it takes is taken from what its player can do. */
@Composable
private fun Small(described: String, modifier: Modifier = Modifier, control: @Composable () -> Unit) =
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) { Named(described, modifier, control) }

/** [content] side by side in the height of a [Mark], or if it [isUpright] one over the other in its width. */
@Composable
internal fun Pill(isUpright: Boolean, padding: Dp, gap: Dp = 4.dp, content: @Composable () -> Unit) = if (isUpright) {
    Column(Modifier.width(MarkSize).padding(horizontal = 4.dp, vertical = padding), Arrangement.spacedBy(gap), Alignment.CenterHorizontally) { content() }
} else {
    Row(Modifier.height(MarkSize).padding(horizontal = padding), Arrangement.spacedBy(gap), Alignment.CenterVertically) { content() }
}

/** A control shown by no more than an icon, whose [name] shows over it while it is held. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun Named(name: String, modifier: Modifier = Modifier, control: @Composable () -> Unit) = Tip(name, rememberTooltipState(), modifier, isHeld = true, control)

/** [content], with [words] over it the first time this phone has shown what [key] names, once it is [ready]: for a while, or until the screen is touched. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun OnceTip(key: String, words: String, modifier: Modifier = Modifier, ready: Boolean = true, content: @Composable () -> Unit) {
    val firstTime = LocalFirstTime.current
    val touches = LocalTouches.current
    val tip = rememberTooltipState(isPersistent = true)
    var asked by remember { mutableStateOf(false) }
    // Nor under a dialog or the chat, where it would go unseen
    val seen = ready && LocalWindowInfo.current.isWindowFocused

    LaunchedEffect(seen) {
        if (!seen || asked) return@LaunchedEffect
        asked = true

        if (firstTime(key)) tip.showAWhile(touches)
    }

    Tip(words, tip, modifier, isHeld = false, content)
}

/** Shows this tip for so many [millis], or until the screen is next [touched]. */
@OptIn(ExperimentalMaterial3Api::class)
internal suspend fun TooltipState.showAWhile(touched: Flow<Unit>, millis: Long = TIP_MILLIS) {
    withTimeoutOrNull(millis) {
        val showing = launch { show() }

        touched.first()
        showing.cancel()
    }
}

/** [words] over [content] as [tip] says, or while it [isHeld]. A touch goes through them to what is under them. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun Tip(words: String, tip: TooltipState, modifier: Modifier, isHeld: Boolean, content: @Composable () -> Unit) {
    // A box of its own, since the tooltip's keeps a modifier off its outermost layout, where an alignment in what it is in would be lost, and points at all of it
    Box(modifier, propagateMinConstraints = true) {
        TooltipBox(TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above), { PlainTooltip { LetsTouchesThrough(); Text(words) } }, tip, enableUserInput = isHeld, content = content)
    }
}

/** Over the whole screen, which its [content] closes by [onClose], as the way back at the head of it. */
@Composable
fun OverAll(onClose: () -> Unit, content: @Composable () -> Unit) = Dialog(onDismissRequest = onClose, DialogProperties(usePlatformDefaultWidth = false)) {
    Cloth(content)
}

/** Where How to play gets the example of its table that it opens with, or null where there is none. */
val LocalExample = staticCompositionLocalOf<suspend () -> Example?> { { null } }

/** How [game] is played at this table, over the whole screen. */
@Composable
fun HowToPlay(game: String, guide: Guide, onClose: () -> Unit) {
    val wording = LocalWording.current
    val deal = LocalExample.current
    val dealt by produceState<Pair<String, Example>?>(null, deal, guide) { value = deal()?.let { game to it } }
    // Not of the game before this one, while a slow line brings the next
    val example = dealt?.takeIf { it.first == game }?.second
    var watching by rememberSaveable { mutableStateOf(false) }

    OverAll(onClose) {
        // Not once the host has changed to a game without steps
        val watched = example?.takeIf { watching && it.steps.isNotEmpty() }
        if (watched != null) {
            BackHandler { watching = false }
            return@OverAll Replay(watched, byUsualRules = watched.rules != guide.rules) { watching = false }
        }

        Page(wording.of(game), onClose) {
            example?.let { StillTable(it) { watching = true } }

            // In words alone until its pictures come, or from a host whose app has none
            val lessons = example?.lessons.orEmpty().ifEmpty { guide.howToPlay.map { Lesson(it) } }

            // What to look up comes after what it is all for, but before the rest
            lessons.firstOrNull()?.let { LessonOf(it, example?.players.orEmpty()) }
            for (worth in guide.worths) {
                WorthRow(worth)
            }
            for (lesson in lessons.drop(1)) {
                LessonOf(lesson, example?.players.orEmpty())
            }

            if (guide.rules.isNotEmpty()) {
                Text(stringResource(R.string.how_to_play_rules), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
            for (rule in guide.rules) {
                RuleRow(rule)
            }
        }
    }
}

/** What [guide]'s game is all for. */
@Composable
internal fun Goal(guide: Guide) {
    guide.goal?.let { Text(LocalWording.current.of(it), style = MaterialTheme.typography.bodyLarge) }
}

@Composable
private fun WorthRow(worth: Worth) {
    val wording = LocalWording.current

    if (worth.pieces.isEmpty()) return LabelRow(wording.of(worth.name), wording.of(worth.worth))

    Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Row(Modifier.width(PiecesWidth), Arrangement.Center) {
            for (piece in worth.pieces) {
                worth.kind.look.Face(piece, PiecesWidth / maxOf(worth.pieces.size, 2), Modifier, speaks = false, dimmed = false, step = 0)
            }
        }
        Column {
            Text(wording.of(worth.name), style = MaterialTheme.typography.bodyLarge)
            Text(wording.of(worth.worth), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun RuleRow(rule: HouseRule) = LabelRow(LocalWording.current.of(rule.label), rule.choice())

/** What was chosen of it. */
@Composable
internal fun HouseRule.choice(): String = when (this) {
    is HouseRule.Switch -> stringResource(if (on) R.string.how_to_play_on else R.string.how_to_play_off)
    is HouseRule.Pick -> LocalWording.current.of(choice)
}

@Composable
private fun LabelRow(label: String, value: String) {
    // Read out as one thing, so that a value is heard with what it is of
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    }
}
