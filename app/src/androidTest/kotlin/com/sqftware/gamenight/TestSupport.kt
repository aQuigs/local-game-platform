package com.sqftware.gamenight

import android.Manifest
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Snapshot
import com.sqftware.gamenight.ui.access.LocalNetworkAccess
import com.sqftware.gamenight.ui.table.pileTag
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow

/** A deal of two-player War that goes to war and still ends in 44 cards turned. */
const val SHORT_GAME = 700L

/** A name kept only as long as the test, on a phone called [phone]. */
class TestPlayerName(private val phone: String) : PlayerName {
    private var chosen: String? = null

    override var name: String
        get() = chosen ?: phone
        set(value) {
            chosen = value.trim().ifEmpty { null }
        }
}

/** A device that answers for its player without asking them: yes, until a test has it refuse. */
class TestAccess(var allowed: Boolean = true) : LocalNetworkAccess {
    @Composable
    override fun asking(onRefused: () -> Unit): (then: () -> Unit) -> Unit = { then -> if (allowed) then() else onRefused() }
}

/** Keeps nothing, and tells a test what the app asked to be kept at. */
class TestPresence : Presence {
    /** What the app is being kept at now, the latest last. */
    val stays = CopyOnWriteArrayList<Stay>()

    override suspend fun <T> during(stay: Stay, atTheTable: suspend () -> T): T {
        stays += stay

        try {
            return atTheTable()
        } finally {
            stays -= stay
        }
    }
}

/** Gives the app what a player is asked for from Android 17, which is the first to know of it. */
fun allowTheLocalNetwork() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
        instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, Manifest.permission.ACCESS_LOCAL_NETWORK)
    }
}

/**
 * [seat]'s link to a table where each of [seats] has a deck and nobody is offered a move: one that is over if it is
 * given an [outcome]. For a screen that needs a table to show and nothing to happen at it.
 */
fun stillTable(seat: Seat, seats: List<Seat>, outcome: Outcome? = null): SeatLink<CardMove, TableView> {
    val view = TableView(seats.map { PileView(PileId("deck", it), "Deck", PileLayout.STACK, listOf(null)) })

    return object : SeatLink<CardMove, TableView> {
        override val seat = seat
        override val snapshots = MutableStateFlow(Snapshot(version = 0, view, moves = emptyList<CardMove>(), offeredSince = 0, toAct = emptySet(), outcome))

        override fun play(move: CardMove, seen: Int) = Unit
    }
}

fun ComposeTestRule.shows(what: SemanticsMatcher) = onAllNodes(what).fetchSemanticsNodes().isNotEmpty()

fun ComposeTestRule.shows(text: String) = shows(hasText(text))

fun ComposeTestRule.tap(text: String) = onNodeWithText(text).performClick()

/** A button of a dialog, told apart from one with the same words on the screen under it. */
fun ComposeTestRule.inDialog(text: String) = onNode(hasText(text) and hasAnyAncestor(isDialog()))

/** Touches [seat]'s deck of War once it may be touched, and says whether it was offered. */
fun ComposeTestRule.turnACard(seat: Seat): Boolean {
    val deck = hasTestTag(pileTag(War.deck(seat))) and hasClickAction()

    // A deck just offered can be touched only once it has been on screen a moment
    mainClock.advanceTimeBy(1_000)
    val offered = shows(deck)
    if (offered) {
        onNode(deck).performClick()
    }

    return offered
}
