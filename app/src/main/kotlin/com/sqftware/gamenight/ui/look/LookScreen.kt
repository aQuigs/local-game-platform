package com.sqftware.gamenight.ui.look

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.MarbleMake
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PocketMake
import com.sqftware.gamenight.table.PoolMake
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.SwitchRow
import com.sqftware.gamenight.ui.Wording
import com.sqftware.gamenight.ui.pieces.BlockFace
import com.sqftware.gamenight.ui.pieces.DieFace
import com.sqftware.gamenight.ui.pieces.DominoFace
import com.sqftware.gamenight.ui.pieces.PlayingCard
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.table.DiscSwatch
import com.sqftware.gamenight.ui.table.PocketSwatch
import com.sqftware.gamenight.ui.table.PoolSwatch
import com.sqftware.gamenight.ui.theme.BlockSet
import com.sqftware.gamenight.ui.theme.CardBack
import com.sqftware.gamenight.ui.theme.DiceSet
import com.sqftware.gamenight.ui.theme.DiscSet
import com.sqftware.gamenight.ui.theme.DominoSet
import com.sqftware.gamenight.ui.theme.FaceStyle
import com.sqftware.gamenight.ui.theme.Felt
import com.sqftware.gamenight.ui.theme.LocalTableColors
import com.sqftware.gamenight.ui.theme.Look
import com.sqftware.gamenight.ui.theme.felt
import com.sqftware.gamenight.ui.theme.title

private val Sample = listOf(Card(Rank.ACE, Suit.SPADES), Card(Rank.QUEEN, Suit.HEARTS), null)

/** The felt, card faces, card back, pieces and wording to choose from. The app wears a choice at once, so this page is itself on the [look]'s felt. */
@Composable
fun LookScreen(look: Look, wording: Wording, onChange: (Look) -> Unit, onReword: (Wording) -> Unit, onBack: () -> Unit) {
    Page(stringResource(R.string.look_title), onBack) {
        Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (card in Sample) {
                PlayingCard(card, width = 80.dp)
            }
        }

        Choices(R.string.look_felt, Felt.entries, look.felt, Felt::title, onChoose = { onChange(look.copy(felt = it)) }) { felt ->
            Box(Modifier.size(48.dp).felt(felt.cloth, felt.raised, CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        }

        Choices(R.string.look_faces, FaceStyle.entries, look.faces, FaceStyle::title, onChoose = { onChange(look.copy(faces = it)) }) { style ->
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(faceStyle = style)) {
                PlayingCard(Card(Rank.KING, Suit.HEARTS), width = 48.dp, said = null)
            }
        }

        Choices(R.string.look_back, CardBack.entries, look.back, CardBack::title, onChoose = { onChange(look.copy(back = it)) }) { back ->
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(cardBack = back)) {
                PlayingCard(card = null, width = 48.dp, said = null)
            }
        }

        Choices(R.string.look_dice, DiceSet.entries, look.dice, DiceSet::title, onChoose = { onChange(look.copy(dice = it)) }) { dice ->
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(dice = dice)) {
                DieFace(Die(5), width = 48.dp, said = null)
            }
        }

        Choices(R.string.look_dominoes, DominoSet.entries, look.dominoes, DominoSet::title, onChoose = { onChange(look.copy(dominoes = it)) }) { dominoes ->
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(dominoes = dominoes)) {
                DominoFace(Domino(3, 5), width = 36.dp, said = null)
            }
        }

        Choices(R.string.look_blocks, BlockSet.entries, look.blocks, BlockSet::title, onChoose = { onChange(look.copy(blocks = it)) }) { blocks ->
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(blocks = blocks)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (color in listOf(PieceColor.WHITE, PieceColor.BLACK)) {
                        BlockFace(Block(color), width = 36.dp)
                    }
                }
            }
        }

        Choices(R.string.look_discs, DiscSet.entries, look.discs, DiscSet::title, onChoose = { onChange(look.copy(discs = it)) }) { discs ->
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(discs = discs)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (bed in Lane.Bed.entries) Row { for (side in 0..1) DiscSwatch(bed, side, Modifier.size(48.dp, 36.dp)) }
                }
            }
        }

        Choices(R.string.look_marbles, MarbleMake.entries, look.marbles, MarbleMake::title, onChoose = { onChange(look.copy(marbles = it)) }) { marbles ->
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(marbles = marbles)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Which differ only where each game has its own
                    for ((kind, color) in listOf(PieceKind.MARBLE to Dye.BLUE, PieceKind.OPAQUE_MARBLE to Dye.WHITE)) {
                        kind.look.Face(Orb(color), width = 36.dp, Modifier, speaks = false, dimmed = false, step = 0)
                    }
                }
            }
        }

        Choices(R.string.look_pool, PoolMake.entries, look.pool, PoolMake::title, onChoose = { onChange(look.copy(pool = it)) }) { pool ->
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(pool = pool)) {
                PoolSwatch(Modifier.size(48.dp, 86.dp))
            }
        }

        Choices(R.string.look_pockets, PocketMake.entries, look.pockets, PocketMake::title, onChoose = { onChange(look.copy(pockets = it)) }) { pockets ->
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(pockets = pockets)) {
                PocketSwatch(Modifier.size(72.dp))
            }
        }

        Column {
            SwitchRow(stringResource(R.string.look_censored), wording.censored, tag = "censored") { onReword(Wording(censored = it)) }
            Caption(stringResource(R.string.look_censored_text))
        }
    }
}

@Composable
private fun <T> Choices(@StringRes heading: Int, choices: List<T>, chosen: T, title: (T) -> Int, onChoose: (T) -> Unit, swatch: @Composable (T) -> Unit) {
    val shape = RoundedCornerShape(12.dp)

    Text(stringResource(heading), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

    EvenRows(Modifier.selectableGroup()) {
        for (choice in choices) {
            Column(
                Modifier
                    .clip(shape)
                    .border(2.dp, if (choice == chosen) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
                    .selectable(choice == chosen, role = Role.RadioButton) { onChoose(choice) }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .widthIn(min = 56.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                swatch(choice)
                Text(stringResource(title(choice)), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Cells in columns across the whole width, as many as the longest word lets fit, so that those of one section mostly line up with the next. More than fit go in rows as full as each other. */
@Composable
private fun EvenRows(modifier: Modifier, content: @Composable () -> Unit) = Layout(content, modifier) { cells, room ->
    val narrowest = cells.maxOf { it.minIntrinsicWidth(Constraints.Infinity) }
    val fitting = (room.maxWidth / narrowest).coerceAtLeast(1)
    val down = (cells.size + fitting - 1) / fitting
    val across = (cells.size + down - 1) / down
    val wide = room.maxWidth / fitting

    val rows = cells.chunked(across).map { row ->
        val tall = row.maxOf { it.minIntrinsicHeight(wide) }

        row.map { it.measure(Constraints.fixed(wide, tall)) }
    }

    layout(room.maxWidth, rows.sumOf { it.first().height }) {
        rows.fold(0) { top, row ->
            row.forEachIndexed { index, cell -> cell.placeRelative(wide * index, top) }
            top + row.first().height
        }
    }
}
