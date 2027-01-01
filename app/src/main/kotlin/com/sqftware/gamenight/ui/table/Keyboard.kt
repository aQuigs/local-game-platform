package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Draft
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.ui.SizedText

/** With digits on top, and any other sign after the L, where there is room for one. Signs alone have larger keys, for which the last row has room for a key as wide as two. */
private fun rows(signs: String, hasLetters: Boolean): List<String> {
    val (digits, others) = signs.partition(Char::isDigit)

    return if (hasLetters) listOf(digits, "QWERTYUIOP", "ASDFGHJKL$others", "ZXCVBNM").filter { it.isNotEmpty() } else signs.chunked(SIGNS_ACROSS)
}

private const val SIGNS_ACROSS = 6

private val KeyHeight = 42.dp
private val KeyGap = 4.dp

/** Any narrower, a key is hard to hit: ten to a row, 24dp each, with what is between and around them. */
internal val LeastKeys = 24.dp * 10 + KeyGap * 13

const val TYPED_TAG = "typed"

fun keyTag(key: Char) = "key:$key"

/**
 * Keys to call a letter or one of the [signs], or to type with. They are the table's own and not the device's, which would suggest words to whoever is to
 * find them, and learn those that are secret. What is typed on a form shows there, a line at a time. Where that [isOver] a board, they lie on it, [width] wide, for it to stay as large as it is, and only while there is a use for them.
 */
@Composable
fun Keyboard(offer: Offer, signs: String, onKey: (Char) -> Unit, width: Dp, isOver: Boolean) {
    val typed = offer.typed
    val fill = offer.fill
    if (isOver && typed == null && offer.keys.isEmpty()) return

    val hasLetters = typed?.letters != false
    val rows = rows(signs + if (fill == null) "" else "${Draft.NEXT}", hasLetters)
    val over = if (isOver) Modifier.height(0.dp).wrapContentSize(Alignment.BottomEnd, unbounded = true).width(width).background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp)).padding(KeyGap * 2) else Modifier

    Column(over.fillMaxWidth(), Arrangement.spacedBy(KeyGap), Alignment.CenterHorizontally) {
        if (fill == null && (!isOver || typed != null)) TypedLine(typed)
        for (row in rows) {
            // For its keys to be as wide as those over them
            val isEdited = row == rows.last() && (typed != null || fill != null)

            Row(Modifier.fillMaxWidth(if (isEdited || !hasLetters) 1f else row.length / 10f), Arrangement.spacedBy(KeyGap)) {
                if (isEdited && hasLetters) Key(' ', "␣", stringResource(R.string.key_space), fill != null || typed?.spaced == true, onKey, 1.5f)
                for (key in row) {
                    val words = when (key) {
                        Move.Write.BAT -> stringResource(R.string.key_bat)
                        Draft.NEXT -> stringResource(R.string.key_next)
                        else -> "$key"
                    }

                    Key(key, if (key == Draft.NEXT) "⏎" else "$key", words, typed != null || fill != null || offer.keys[key]?.let(offer::isLive) == true, onKey)
                }
                if (isEdited) Key(Offer.BACK, "⌫", stringResource(R.string.key_back), isLive = true, onKey, if (hasLetters) 1.5f else 2f)
            }
        }
    }
}

@Composable
private fun RowScope.Key(key: Char, label: String, words: String, isLive: Boolean, onKey: (Char) -> Unit, width: Float = 1f) {
    Box(
        Modifier
            .weight(width)
            .height(KeyHeight)
            .alpha(if (isLive) 1f else 0.3f)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(isLive, role = Role.Button) { onKey(key) }
            .testTag(keyTag(key))
            .semantics { contentDescription = words },
        Alignment.Center,
    ) {
        if (key == Move.Write.BAT) {
            Penned(key, LocalContentColor.current, Modifier.size(20.dp, 28.dp))
        } else {
            Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

/** What is typed so far, in room that is kept for it. */
@Composable
fun TypedLine(typed: Move.Write?) = Box(Modifier.height(36.dp), Alignment.Center) {
    if (typed == null) return@Box

    SizedText(
        Move.Write.readable(typed.line),
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).testTag(TYPED_TAG).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.15.em,
        lineHeight = 1.2.em,
        textAlign = TextAlign.Center,
        // A whole saying is larger over two
        maxLines = 2,
        autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 22.sp),
    )
}
