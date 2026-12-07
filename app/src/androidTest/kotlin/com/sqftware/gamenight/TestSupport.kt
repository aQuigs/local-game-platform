package com.sqftware.gamenight

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Snapshot
import com.sqftware.gamenight.ui.access.LocalNetworkAccess
import com.sqftware.gamenight.ui.table.cardTag
import com.sqftware.gamenight.ui.table.pileTag
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow

/** A deal of two-player War that goes to war and still ends in 44 cards turned. */
const val SHORT_GAME = 700L

/** A name kept only as long as the test: one its player chose, unless they are still to choose and go by the phone's. */
class TestPlayerName(private val phone: String, override var isChosen: Boolean = true) : PlayerName {
    override var name: String = phone
        set(value) {
            isChosen = value.isNotBlank()
            field = value.trim().ifEmpty { phone }
        }
}

/** House rules kept only as long as the test. */
class TestHouseRules : HouseRules {
    private val kept = mutableMapOf<Game<*, *, *>, Rules>()

    override fun get(game: Game<*, *, *>): Rules = kept[game] ?: Rules.DEFAULT

    override fun set(game: Game<*, *, *>, rules: Rules) {
        kept[game] = rules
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
fun stillTable(seat: Seat, seats: List<Seat>, outcome: Outcome? = null, notice: Notice? = null): SeatLink<CardMove, TableView> {
    val view = TableView(seats.map { PileView(PileId("deck", it), "Deck", PileLayout.STACK, listOf(null)) }, notice)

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

/** The field a name is typed in, once it has the focus, which it is given only when the device has brought its dialog to the front. */
fun ComposeTestRule.nameField(): SemanticsNodeInteraction {
    val field = hasTestTag("name") and isFocused()

    waitUntil("the name to have the focus", 5_000) { shows(field) }

    return onNode(field)
}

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

/**
 * Makes [move] at the table on screen, for the seat that is shown [view] there, as its player would: by touching each
 * card it plays and then the control that plays them, or the control that takes a pile. [picked] is called once its cards
 * are picked and nothing is yet played.
 */
fun ComposeTestRule.makeByTouch(move: CardMove, view: TableView, picked: () -> Unit = {}) {
    // A control names a pile as the game does, in the lower case of the middle of a sentence
    val named = view.piles.associate { it.id to it.label.lowercase() }

    // What a seat is offered can be touched only once it has been on screen a moment
    mainClock.advanceTimeBy(1_000)

    when (move) {
        is CardMove.Flip -> onNodeWithTag(pileTag(move.from)).performClick()

        is CardMove.Take -> {
            picked()
            tap("Take ${named[move.from]}")
        }

        is CardMove.Play -> {
            move.positions.forEach { touchCard(move.from, it) }
            picked()
            tap(if (move.to.seat != null && move.to.seat == move.from.seat) "Lay ${named[move.to]}" else "Play to ${named[move.to]}")
        }
    }
}

/** Touches the card at [position] in [pile] as a player would, bringing it into view first if its row has scrolled it out. */
fun ComposeTestRule.touchCard(pile: PileId, position: Int) {
    val card = hasTestTag(cardTag(pile, position))
    val row = hasScrollAction() and hasAnyDescendant(card)

    // A long hand runs off the screen and is scrolled: once, by what brings the card in. Not with performScrollTo, which
    // scrolls again for as long as any of the card is out of sight, and so without end if a pixel of it has to stay there.
    if (shows(row)) {
        val seen = onNode(row).fetchSemanticsNode().boundsInRoot
        val touched = onNode(card).fetchSemanticsNode()
        val left = touched.positionInRoot.x
        val right = left + touched.size.width
        val by = when {
            left < seen.left -> left - seen.left
            right > seen.right -> right - seen.right
            else -> 0f
        }

        if (by != 0f) {
            onNode(row).performSemanticsAction(SemanticsActions.ScrollBy) { it(by, 0f) }
        }
    }
    // Near its left edge, which no card lying over it hides
    onNode(card).performTouchInput { click(Offset(width * 0.2f, height * 0.5f)) }
}

/**
 * Saves a picture of the screen as it is, called [name], with the build's other test output. For a run that was asked
 * for pictures, which is the only kind told where to put them.
 */
fun ComposeTestRule.shoot(name: String) {
    val arguments = InstrumentationRegistry.getArguments()
    val folder = File(checkNotNull(arguments.getString("additionalTestOutputDir")) { "nowhere to save pictures" })

    waitForIdle()
    // What was just drawn takes a moment to reach the display, which is what is pictured
    Thread.sleep(500)
    val shot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()

    folder.mkdirs()
    File(folder, "$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
