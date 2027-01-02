package com.sqftware.gamenight

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAncestors
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.app.ActivityOptionsCompat
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.device.Preferences
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Access
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.SavedPlayerName
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Standing
import com.sqftware.gamenight.platform.Telling
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.IceView
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Results
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.FILTERS_TAG
import com.sqftware.gamenight.ui.PoppingUp
import com.sqftware.gamenight.ui.table.bidTag
import com.sqftware.gamenight.ui.table.buttonTag
import com.sqftware.gamenight.ui.table.heartTag
import com.sqftware.gamenight.ui.table.keyTag
import com.sqftware.gamenight.ui.table.lineTag
import com.sqftware.gamenight.ui.table.pieceTag
import com.sqftware.gamenight.ui.table.seatTag
import com.sqftware.gamenight.ui.table.pileTag
import com.sqftware.gamenight.ui.table.ShooterDown
import com.sqftware.gamenight.ui.table.Aloft
import com.sqftware.gamenight.ui.table.TYPED_TAG
import com.sqftware.gamenight.ui.table.iceSeen
import com.sqftware.gamenight.ui.table.pressedFor
import com.sqftware.gamenight.ui.table.pulledFor
import com.sqftware.gamenight.ui.theme.GameNightTheme
import java.io.File
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource

/** A deal of two-player War that goes to war and still ends in 68 cards. */
const val SHORT_GAME = 700L

/** A player called [name]: one they chose, unless they are still to choose and go by the phone's. */
fun playerName(name: String, isChosen: Boolean = true) = SavedPlayerName(if (isChosen) TestStore("name" to name) else TestStore(), device = name)

/** The real app's player has chosen the name [name]. */
class Named(private val name: String) : ExternalResource() {
    private val saved = Preferences(ApplicationProvider.getApplicationContext(), "player")

    override fun before() {
        saved["name"] = name
    }

    override fun after() {
        saved["name"] = null
    }
}

/** Has nothing to ask the player, until a test has it ask for something. */
class TestAccess(var allowed: Boolean = true) : Access {
    var asked = 0
        private set

    override fun missing(): String? {
        asked++

        return "undeclared".takeUnless { allowed }
    }
}

/** Refuses everything the app asks its player for, as the device does what an app never declared. */
object Refusals : ActivityResultRegistryOwner {
    override val activityResultRegistry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            dispatchResult(requestCode, false)
        }
    }
}

/** Gives the app what a player is asked for from Android 17, which is the first to know of it. */
fun allowTheLocalNetwork() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
        allow(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }
}

fun allowNotifications() = allow(Manifest.permission.POST_NOTIFICATIONS)

/** What each notice the device shows of the app says, which only a player who allowed notifications is shown. */
fun Context.notices(): List<String> = getSystemService(NotificationManager::class.java).activeNotifications
    .map { it.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString() }

private fun allow(permission: String) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()

    instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, permission)
}

/**
 * [seat]'s link to a table where each of [seats] has a deck and nobody is offered a move: one that is over if it is
 * given an [outcome]. For a screen that needs a table to show and nothing to happen at it.
 */
fun stillTable(seat: Seat, seats: List<Seat>, outcome: Outcome? = null, notice: Notice? = null, results: Results? = null): SeatLink {
    val view = TableView(seats.map { PileView(PileId("deck", it), "Deck", PileLayout.STACK, listOf(null)) }, notice)

    return object : SeatLink {
        override val seat = seat
        override val snapshots = MutableStateFlow(Snapshot(version = 0, view, moves = emptyList<Move>(), offeredSince = 0, toAct = emptySet(), outcome, results = results))

        override fun play(move: Move, seen: Int) = Unit
    }
}

/** A seat in the lobby of a table of War. */
fun lobby(vararg players: String, seat: Int = 0, guide: Guide = Guide(), standings: List<Standing> = emptyList()) =
    Place("War", players.toList(), Seat(seat), links = emptyList(), away = emptySet(), guide, standings)

/** Shows [screen] as the app does, with what pops up over it. */
fun ComposeContentTestRule.show(screen: @Composable () -> Unit) = setContent { GameNightTheme { PoppingUp(screen) } }

/** Changes what the screen is drawn from, and waits for it to be. */
fun ComposeTestRule.change(to: () -> Unit) {
    runOnUiThread(to)
    waitForIdle()
}

fun ComposeTestRule.shows(what: SemanticsMatcher) = onAllNodes(what).fetchSemanticsNodes().isNotEmpty()

fun ComposeTestRule.shows(text: String) = shows(hasText(text))

/** Waits for what pops up and reads [text] to go by itself, as it does [after] so long. */
fun ComposeTestRule.awaitGone(text: String, after: Long = 5_000) {
    mainClock.advanceTimeBy(after)
    waitUntil("\"$text\" to go", 5_000) { !shows(text) }
}

private val isOpenTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and isSelected()

/**
 * Touches what reads [text], or is described so where it shows no more than an icon, scrolled to first where it is on a page that scrolls. A tab
 * already open is passed over, since a game may be named as its tab is.
 */
fun ComposeTestRule.tap(text: String) = onNode((hasText(text) or hasContentDescription(text)) and !isOpenTab).run {
    if (shows((hasText(text) or hasContentDescription(text)) and hasAnyAncestor(hasScrollAction()))) {
        scrollIntoView()
    }
    performClick()
}

/** Touches each of the [choices] in what the Filters button opens, and closes it. */
fun ComposeTestRule.filterBy(vararg choices: String) {
    tap("Filters")
    choices.forEach { onNode(hasText(it) and hasAnyAncestor(hasTestTag(FILTERS_TAG))).performClick() }
    onNode((hasText("Show ", substring = true) or hasText("No games match.")) and hasClickAction() and hasAnyAncestor(hasTestTag(FILTERS_TAG))).performClick()
    waitForIdle()
}

/** Takes off what narrows a list of games by [words], told apart from a game that says the same. */
fun ComposeTestRule.takeOff(words: String) = onNode(hasText(words) and hasContentDescription("Take off")).performClick()

/** Scrolls the page it is on as well as what is nearest around it, which is all that `performScrollTo` does: for a game on the list, what swipes between categories. */
fun SemanticsNodeInteraction.scrollIntoView(): SemanticsNodeInteraction = performScrollTo().apply {
    val pages = onAncestors().filter(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

    if (pages.fetchSemanticsNodes().isNotEmpty()) {
        val view = pages[0].fetchSemanticsNode().boundsInRoot
        val node = fetchSemanticsNode()
        val top = node.positionInRoot.y
        val bottom = top + node.size.height
        // Under the tabs that stay in view at the top of a list of games
        val clear = view.top + with(node.layoutInfo.density) { 64.dp.toPx() }

        pages[0].performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, if (top < clear) top - clear else (bottom - view.bottom).coerceAtLeast(0f)) }
    }
}

/** Opens the page called [title] from the menu of the table on screen. */
fun ComposeTestRule.openAtTable(title: String) {
    onNodeWithContentDescription("Menu").performClick()
    onNodeWithText(title).performClick()
}

/** Closes what is over the whole screen by the way back at its head, told apart from that of the page under it. */
fun ComposeTestRule.closeOverAll() = onNode(hasContentDescription("Back") and hasAnyAncestor(isDialog())).performClick()

/** Deals the game being set up to players sharing this phone. */
fun ComposeTestRule.dealHere() {
    tap("Pass this phone")
    tap("Deal")
}

/** Chooses [choice] for the house rule [key] from its menu. */
fun ComposeTestRule.choose(key: String, choice: Int) {
    onNodeWithTag(key).scrollIntoView().performClick()
    onNodeWithTag("$key:$choice").performClick()
}

/** A button of a dialog, told apart from one with the same words on the screen under it. */
fun ComposeTestRule.inDialog(text: String) = onNode(hasText(text) and hasAnyAncestor(isDialog()))

/** The field a name is typed in, once it has the focus, which it is given only when the device has brought its dialog to the front. */
fun ComposeTestRule.nameField(): SemanticsNodeInteraction {
    val field = hasTestTag("name") and isFocused()

    waitUntil("the name to have the focus", 5_000) { shows(field) }

    return onNode(field)
}

/** Presses back on a screen that has settled, which Espresso waits for by itself only on a device. */
fun ComposeTestRule.back() {
    waitForIdle()
    Espresso.pressBack()
}

/** Lets the moment pass in which what is newly on screen cannot be touched. */
fun ComposeTestRule.settle() {
    waitForIdle()
    mainClock.advanceTimeBy(1_000)
}

/** Touches [seat]'s deck of War, or the button that collects what a seat here has won, once it may be touched, and says whether either was offered. */
fun ComposeTestRule.turnACard(seat: Seat): Boolean {
    val deck = hasTestTag(pileTag(War.deck(seat))) and hasClickAction()

    settle()
    val offered = listOf(deck, hasText("Collect")).firstOrNull { shows(it) }
    if (offered != null) {
        onNode(offered).performClick()
    }

    return offered != null
}

/** Where a point of the ice is seen that is so far [down], in thousandths of a block as its tray has it, in widths of the board from its corner. */
internal fun iceSeenAt(x: Int, y: Int, down: Int = 0): Offset = iceSeen(Aloft(x.toFloat(), y.toFloat(), -down.toFloat()) * (1f / IceTray.BLOCK)) / IceView.WIDE

/** More ways than any piece can be turned to lie. */
private const val MOST_WAYS = 12

/**
 * Makes [move] at the table on screen as its player would: by touching each card it plays, or the pile it lifts, and then
 * the button that makes it, or where there is none the pile it goes to. [picked] is called once its cards are picked and
 * nothing is yet played.
 */
fun ComposeTestRule.makeByTouch(move: Move, picked: () -> Unit = {}) {
    val button = hasTestTag(buttonTag(move))

    fun press(otherwise: () -> Unit) {
        picked()
        if (shows(button)) onNode(button).performClick() else otherwise()
    }

    settle()

    when (move) {
        is Move.Flip -> touchPile(move.from)

        is Move.Take -> press {
            touchPile(move.from)
            // One that was not lifted has gone already, and a second touch would be a second move
            if (shows(hasTestTag(pileTag(move.from)) and hasStateDescription("Picked"))) touchPile(move.to)
        }

        is Move.Play -> {
            // One that its player may turn is touched until it lies so
            if (move.turn == null) move.positions.forEach { touchPiece(move.from, it) } else repeat(MOST_WAYS) { if (!shows(button)) touchPiece(move.from, move.positions.single()) }
            press { touchPile(move.to) }
        }

        is Move.Arrange -> error("Made as one of its plays")

        is Move.Swap -> {
            touchPiece(move.from, move.position)
            picked()
            touchPiece(move.with, move.other)
        }

        is Move.Roll -> {
            fun die(position: Int) = hasTestTag(pieceTag(move.pile, position))

            // Those kept from the last roll are picked already
            generateSequence(0) { it + 1 }.takeWhile { shows(die(it)) }
                .filter { shows(die(it) and hasStateDescription("Picked")) != it in move.kept }
                .forEach { touchPiece(move.pile, it) }
            press {}
        }

        is Move.Score -> {
            onNodeWithTag(lineTag(move.line)).performClick()
            press {}
        }

        is Move.Point -> onNodeWithTag(seatTag(move.seat)).performClick()

        is Move.PointAt -> {
            touchPiece(move.pile, move.position)
            if (move.word != null) press {}
        }

        // Which may be so already
        is Move.Like -> heartTag(move.pile, move.position).let { heart -> if (shows(hasTestTag(heart) and isOn()) != move.isLiked) onNodeWithTag(heart).performClick() }

        // Using the feature makes it, which no screen test does
        is Move.Use -> error("$move is made by using its feature")

        is Move.Touch -> error("$move is made by fingers held on a mat")

        // From where a shooter is seen as its player aims, straight ahead whatever way the move has
        is Move.Shoot -> onNodeWithTag(pileTag(move.pile)).performTouchInput {
            val from = Offset(centerX, height * ShooterDown)

            swipe(from, from - Offset(0f, move.fast * (width / 1000f) * 0.1f), durationMillis = 100)
        }

        // From where a ball is at the start of a turn
        is Move.Flick -> onNodeWithTag(pileTag(move.pile)).performTouchInput {
            val from = Offset(centerX, height * 0.85f)

            swipe(from, from + Offset(move.aside.toFloat(), -move.ahead.toFloat()) * (width / 10_000f), durationMillis = 100)
        }

        // To where the mallet is to land, from whichever side has more room
        is Move.Strike -> onNodeWithTag(pileTag(move.pile)).performTouchInput {
            val to = iceSeenAt(move.x, move.y) * width.toFloat()
            val far = move.fast * (width / 1000f) * 0.05f

            swipe(to - Offset(0f, if (to.y > centerY) far else -far), to, durationMillis = 50)
        }

        // Hard as for TalkBack, since a finger presses hard only on its seat's own button, which the move does not tell
        is Move.Press -> if (move.isHard) onNodeWithTag(pileTag(move.pile)).performSemanticsAction(SemanticsActions.OnClick) else touchPile(move.pile)
        // Pressed and held until it is sent, as on a phone that cannot tell how it is held
        is Move.Tilt -> onNodeWithTag(pileTag(move.pile)).run {
            performTouchInput { down(pressedFor(move, visibleSize.toSize())) }
            mainClock.advanceTimeBy(200)
            performTouchInput { up() }
        }

        // Pressed for a few ticks of what is held there, which its screen moves by itself, then lifted: as one gesture, since a screen that holds is never idle
        is Move.Hold -> onNodeWithTag(pileTag(move.pile)).performTouchInput {
            down(center)
            advanceEventTime(200)
            up()
        }

        // From the ball on the near lever, down and around as far as the pull goes
        is Move.Pull -> onNodeWithTag(pileTag(move.pile)).performTouchInput {
            val (from, to) = pulledFor(move, width.toFloat())

            down(from)
            moveTo(to)
            up()
        }

        // As TalkBack has it: into a corner first, since it does not tell a finger where that is
        is Move.Lay -> checkNotNull(move.laid).run {
            act(move.pile, shape.name)
            if (lie >= 4) tap("Flip")
            repeat(lie % 4) { tap("Turn") }
            for ((way, times) in listOf("Left" to 20, "Up" to 20, "Right" to x, "Down" to y)) repeat(times) { act(move.pile, way) }
            onNode(button).performClick()
        }

        // On the line as it is, with what is there rubbed out first
        is Move.Fill -> {
            val line = hasTestTag(lineTag(move.pile, move.line))
            onNode(line).performClick()

            type(move.text, over = move.most, field = hasAnyAncestor(line))
            mainClock.advanceTimeBy(Telling.EVERY.inWholeMilliseconds)
        }

        is Move.Say -> {
            // A bid is chosen first: by what it is of, which starts a turn at the fewest that can be bid of it, and then by more
            move.bid?.let { bid ->
                if (shows(hasTestTag(bidTag(bid)))) onNodeWithTag(bidTag(bid)).performClick()
                while (!shows(button)) onNodeWithContentDescription("More").assertIsEnabled().performClick()
            }
            move.word.singleOrNull()?.let { onNodeWithTag(keyTag(it)).performClick() } ?: onNode(button).performClick()
        }

        is Move.Write -> {
            type(move.text, over = move.most)
            onNodeWithTag(buttonTag(move.copy(text = ""))).performClick()
        }
    }
}

/** Types [text] in the [field] that the device's own keyboard types in, or where there is none on the table's keys, [over] up to so many letters. */
fun ComposeTestRule.type(text: String, over: Int = 0, field: SemanticsMatcher = hasTestTag(TYPED_TAG)) {
    val typed = field and hasSetTextAction()
    if (shows(typed)) return onNode(typed).performTextReplacement(text)

    repeat(over) { onNodeWithTag(keyTag(Offer.BACK)).performClick() }
    text.forEach { onNodeWithTag(keyTag(it)).performClick() }
}

/** Has [pile] do what it offers TalkBack by that name. */
fun ComposeTestRule.act(pile: PileId, action: String) {
    val actions = onNodeWithTag(pileTag(pile)).fetchSemanticsNode().config[SemanticsActions.CustomActions]

    runOnUiThread { actions.first { it.label == action }.action() }
    waitForIdle()
}

/** Touches [pile] near its top, which no pile lying over it hides, or where it is only touched by its pieces, the first of those. */
fun ComposeTestRule.touchPile(pile: PileId) {
    val first = hasTestTag(pieceTag(pile, 0)) and hasClickAction()

    if (!shows(hasTestTag(pileTag(pile)) and hasClickAction()) && shows(first)) {
        onNode(first).performClick()
    } else {
        onNodeWithTag(pileTag(pile)).performTouchInput { click(Offset(centerX, height * 0.1f)) }
    }
}

/** A device whose keyboard takes up [high] pixels. */
fun keyboard(high: Int): DeviceConfigurationOverride =
    DeviceConfigurationOverride.WindowInsets(WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, high)).build())

/** What a device's keyboard types with in the field that has the focus. */
fun ComposeTestRule.inputConnection(info: EditorInfo = EditorInfo()): InputConnection {
    val root = onNode(isFocused()).fetchSemanticsNode().root as ViewRootForTest

    return runOnIdle { checkNotNull(root.view.onCreateInputConnection(info)) }
}

fun ComposeTestRule.boundsOf(tag: String): Rect = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

fun ComposeTestRule.drag(start: Offset, end: Offset) {
    // One by one, for the table to be drawn between them
    onRoot().performTouchInput { down(start) }
    onRoot().performTouchInput { moveTo((start + end) / 2f) }
    onRoot().performTouchInput { moveTo(end) }
    onRoot().performTouchInput { up() }
    waitForIdle()
}

/** Touches the card at [position] in [pile] as a player would, scrolling it out of where a long hand packs its cards first. */
fun ComposeTestRule.touchPiece(pile: PileId, position: Int) {
    val card = hasTestTag(pieceTag(pile, position))
    val hand = hasScrollAction() and hasAnyDescendant(card)

    if (shows(hand)) {
        fun scrolled() = onNode(hand).fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange].value()

        // A packed card is drawn nearer than it lies, so it takes several scrolls to reach. One at an end never gets to the middle
        do {
            val before = scrolled()
            val off = onNode(card).fetchSemanticsNode().run { positionInRoot.x + size.width / 2 } - onNode(hand).fetchSemanticsNode().boundsInRoot.center.x

            onNode(hand).performSemanticsAction(SemanticsActions.ScrollBy) { it(off, 0f) }
            waitForIdle()
        } while (abs(scrolled() - before) > 1)
    }
    // Near its left edge, which no card lying over it hides
    onNode(card).performTouchInput { click(Offset(width * 0.2f, height * 0.5f)) }
}

/**
 * Makes one [move] after another until [over]. It fails once nothing has moved for [stall], and at a game that
 * goes on and on.
 */
fun ComposeTestRule.playUntil(over: () -> Boolean = { shows("Game over") }, stall: Duration = 10.seconds, move: () -> Boolean) {
    val started = TimeSource.Monotonic.markNow()
    var moved = started

    while (!over()) {
        if (move()) {
            moved = TimeSource.Monotonic.markNow()
        } else {
            Thread.sleep(20)
            // The result shows only once the last play has been on screen a moment
            mainClock.advanceTimeBy(20)
        }

        assertTrue("nothing has moved for $stall, yet the game goes on", moved.elapsedNow() < stall)
        assertTrue("still playing after $LONGEST_GAME", started.elapsedNow() < LONGEST_GAME)
    }
}

private val LONGEST_GAME = 4.minutes

/** Whether a picture is being taken of the screen. */
var isPictured = false
    private set

/** What is [drawn], which is the whole screen unless told otherwise. */
fun ComposeTestRule.pixels(drawn: SemanticsNodeInteraction = onRoot()): PixelMap {
    val window = drawn.fetchSemanticsNode().root as ViewRootForTest

    isPictured = true
    // Drawn afresh, since Robolectric draws nothing that is not pictured
    runOnUiThread { window.view.invalidate() }

    return drawn.captureToImage().toPixelMap().also { isPictured = false }
}

/** Whether this run was asked for pictures. */
val shotsAskedFor get() = InstrumentationRegistry.getArguments().getString("shots") == "true"

/** How long the keyboard takes to slide up. */
const val KEYBOARD = 2_000L

/** Waits for the keyboard to have slid away: a page moves as it does, out from under a tap. */
fun ComposeTestRule.awaitNoKeyboard() {
    val device = InstrumentationRegistry.getInstrumentation().uiAutomation

    // Android lists its windows only to those who ask for this
    device.serviceInfo?.let { device.serviceInfo = it.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS } }
    waitUntil("the keyboard to be gone", 5_000) { device.windows.none { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD } }
}

/**
 * Saves a picture of the screen as it is, called [name], with the build's other test output, if pictures were asked for.
 * What was just drawn takes a [moment] to reach the display, which is what is pictured unless the picture is to be [taken] otherwise.
 */
fun ComposeTestRule.shoot(name: String, moment: Long = 500, taken: () -> Bitmap = { InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() }) {
    if (!shotsAskedFor) return

    val folder = File(checkNotNull(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")) { "nowhere to save pictures" })

    waitForIdle()
    Thread.sleep(moment)
    val shot = taken()

    folder.mkdirs()
    File(folder, "$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

val SemanticsNode.layout: TextLayoutResult get() = mutableListOf<TextLayoutResult>().also { config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.single()

/** Whether each line but the last ends where a word does, so that no word is broken across two. */
val TextLayoutResult.breaksBetweenWords: Boolean get() = (0 until lineCount - 1).all { layoutInput.text[getLineEnd(it) - 1].isWhitespace() }
