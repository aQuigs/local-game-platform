package com.sqftware.gamenight.ui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length

// So many or more are one choice, since every game for more takes six as well
private const val MANY = 6

val Difficulty.title get() = when (this) {
    Difficulty.EASY -> R.string.difficulty_easy
    Difficulty.MODERATE -> R.string.difficulty_moderate
    Difficulty.HARD -> R.string.difficulty_hard
}

val Length.title get() = when (this) {
    Length.SHORT -> R.string.length_short
    Length.MEDIUM -> R.string.length_medium
    Length.LONG -> R.string.length_long
}

const val FILTERS_TAG = "filters"

/** Beside a search bar, and as tall. Opens what a list of games can be narrowed by, and is lit while its [filter] is on, which leaves so [many]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterButton(filter: GameFilter, many: Int, onFilter: (GameFilter) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }

    Named(stringResource(R.string.filters)) {
        OutlinedIconButton(
            onClick = { isOpen = true },
            Modifier.size(SearchBarDefaults.InputFieldHeight),
            colors = if (filter.isOn) IconButtonDefaults.filledIconButtonColors() else IconButtonDefaults.outlinedIconButtonColors(),
            border = IconButtonDefaults.outlinedIconButtonBorder(true).takeUnless { filter.isOn },
        ) {
            Icon(painterResource(R.drawable.ic_filter), stringResource(R.string.filters))
        }
    }

    if (isOpen) FilterSheet(filter, many, onFilter, onClose = { isOpen = false })
}

@Composable
private fun FilterSheet(filter: GameFilter, many: Int, onFilter: (GameFilter) -> Unit, onClose: () -> Unit) {
    Sheet(onClose, Modifier.testTag(FILTERS_TAG).verticalScroll(rememberScrollState())) { close ->
        val playing = setOfNotNull(filter.playing?.coerceAtMost(MANY))

        Picks(R.string.setup_players, (1..MANY).toList(), playing, { if (it == MANY) stringResource(R.string.home_or_more, it) else "$it" }) { onFilter(filter.copy(playing = it.takeIf { it !in playing })) }
        Picks(R.string.difficulty, Difficulty.entries, filter.difficulties, { stringResource(it.title) }) { onFilter(filter.copy(difficulties = filter.difficulties.toggling(it))) }
        Picks(R.string.length, Length.entries, filter.lengths, { stringResource(it.title) }) { onFilter(filter.copy(lengths = filter.lengths.toggling(it))) }
        filter.sharing?.let { SwitchRow(stringResource(R.string.pass_and_play), it, "sharing") { isOn -> onFilter(filter.copy(sharing = isOn)) } }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { onFilter(filter.cleared) }, enabled = filter.isOn) { Text(stringResource(R.string.filters_clear)) }
            Button(onClick = close, Modifier.weight(1f)) {
                Text(if (many == 0) stringResource(R.string.search_none) else pluralStringResource(R.plurals.filters_show, many, many), textAlign = TextAlign.Center)
            }
        }
    }
}

private fun <T> Set<T>.toggling(one: T) = if (one in this) this - one else this + one

/** A chip for each of [all], under what they are [called], with those [picked] lit. [onPick] is told of the one touched. */
@Composable
private fun <T> Picks(called: Int, all: List<T>, picked: Set<T>, title: @Composable (T) -> String, onPick: (T) -> Unit) {
    Column {
        Heading(stringResource(called))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (each in all) {
                FilterChip(each in picked, onClick = { onPick(each) }, label = { Text(title(each)) })
            }
        }
    }
}

/** What the [filter] narrows a list by, each to be taken off by a touch, or nothing would tell why a game is not in it. */
@Composable
fun FiltersOn(filter: GameFilter, onFilter: (GameFilter) -> Unit) {
    if (!filter.isOn) return

    val scroll = rememberScrollState()

    Row(Modifier.fadingEdges(scroll, Orientation.Horizontal).horizontalScroll(scroll), Arrangement.spacedBy(8.dp)) {
        filter.playing?.let { On(if (it == MANY) stringResource(R.string.filter_many, it) else playersOf(it..it)) { onFilter(filter.copy(playing = null)) } }
        if (filter.difficulties.isNotEmpty()) On(filter.difficulties.sorted().map { stringResource(it.title) }.joinToString()) { onFilter(filter.copy(difficulties = emptySet())) }
        if (filter.lengths.isNotEmpty()) On(filter.lengths.sorted().map { stringResource(it.title) }.joinToString()) { onFilter(filter.copy(lengths = emptySet())) }
        if (filter.sharing == true) On(stringResource(R.string.pass_and_play)) { onFilter(filter.copy(sharing = false)) }
    }
}

@Composable
private fun On(words: String, onOff: () -> Unit) =
    InputChip(selected = true, onClick = onOff, label = { Text(words) }, trailingIcon = { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.filter_off), Modifier.size(InputChipDefaults.IconSize)) })
