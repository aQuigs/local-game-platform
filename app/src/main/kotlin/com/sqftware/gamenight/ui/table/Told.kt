package com.sqftware.gamenight.ui.table

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.OverAll
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

private const val MOST_TOLD = 30

/** What the latest game has said on this phone, the last of it first, for whoever looked away. It outlasts the game's line. */
class Told {
    var notices: List<Notice> by mutableStateOf(emptyList())
        private set

    private var latest = emptyList<SeatLink>()

    // Kept as long as they are, since a line that is back or a screen that is rebuilt goes on with the same game
    private var before: Notice? = null

    /** Follows the latest of [games], each the links to its seats played here and empty between games. */
    suspend fun follow(games: Flow<List<SeatLink>>) = games.distinctUntilChanged().collectLatest { links ->
        if (links.isNotEmpty() && links != latest) {
            latest = links
            notices = emptyList()
            before = null
        }

        combine(links.map { it.snapshots }) { now -> now.map { it.view } }.collect { views ->
            // What only one of several seats is told is not for the others, as that a word it thought up is in no list
            if (views.all { it.notice == views[0].notice }) {
                notices = notices.hearing(before, views[0])
                before = views[0].notice
            }
        }
    }
}

/**
 * What has been said once [now] is shown after a view that said [before], the last of it first. While moves are hidden, what is said of
 * no seat is left out: it is mostly why a try was refused. What it stood in front of is not said again once it has gone. The browser's
 * page works out the same in `told.js`.
 */
internal fun List<Notice>.hearing(before: Notice?, now: TableView): List<Notice> {
    val said = now.notice
    val isBack = before != null && said == firstOrNull()

    return if (said == null || said == before || isBack || now.hidesMoves && said.seat == null) this else (listOf(said) + dropWhile { it.isPassing }).take(MOST_TOLD)
}

/** Whether this is [before] but for what is said, as a try that was refused leaves it, which is no move. Only where moves are hidden can one be. The page's `isRefused` has it the same. */
internal fun TableView.isRefused(before: TableView?): Boolean = hidesMoves && copy(notice = before?.notice) == before

/** Whether the host answers with this a move its seat made on [tried], and does not only tell it of someone else's. The page's `answers` has it the same. */
internal fun Snapshot.answers(tried: Snapshot): Boolean = version > tried.version && offeredSince == version

/** The pile a try of it is made at: where it goes, or else what it moves. The page's `triedAt` has it the same. */
internal val Move.triedAt: PileId? get() = when (this) {
    is Move.Play -> to
    is Move.Take -> to
    is Move.Flip -> to
    is Move.Swap -> with
    is Move.Roll -> pile
    is Move.Flick -> pile
    is Move.Shoot -> pile
    else -> null
}

/** All that was [told], over the whole screen. */
@Composable
fun WhatHappened(told: List<Notice>, players: List<Player>, onClose: () -> Unit) = OverAll(onClose) { close ->
    Page(footer = { close() }) {
        PageTitle(stringResource(R.string.table_told))

        for (notice in told) {
            Text(notice.about(players.firstOrNull { it.seat == notice.seat }?.name, LocalWording.current), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
