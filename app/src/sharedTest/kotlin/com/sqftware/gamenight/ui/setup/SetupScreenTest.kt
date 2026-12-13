package com.sqftware.gamenight.ui.setup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.Screen
import com.sqftware.gamenight.back
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.dealornodeal.DealOrNoDeal
import com.sqftware.gamenight.games.pig.Pig
import com.sqftware.gamenight.games.speed.Speed
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.games.war.WarState
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.nameField
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Only what a setup screen reads matters here: a name, a range of players and rules to choose. It is never played. */
private object Snap : Game<WarState> by War {
    val pace = RuleOption.Pick("snap.pace", "Pace", choices = listOf(1, 2), default = 1, most = mapOf(1 to 4))
    val lives = RuleOption.Pick("snap.lives", "Lives", choices = listOf(1, 3, 5), default = 3)
    val goal = RuleOption.Pick("snap.goal", "Goal", choices = listOf(0, 200, 500), default = 0, words = mapOf(0 to "One hand"))
    val jokers = RuleOption.Switch("snap.jokers", "Jokers", default = false)

    override val name = "Snap"
    override val players = 2..5
    override val options = listOf(pace, lives, goal, jokers)

    override fun howToPlay(rules: Rules) = listOf("Be quick.")
}

@RunWith(AndroidJUnit4::class)
class SetupScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val plain = Screen.Setup(Snap, players = 2, Rules.DEFAULT)
    private val sharing = plain.copy(sharing = true)
    private val changes = mutableListOf<Screen.Setup>()
    private val told = mutableListOf<String>()
    private var invited = 0
    private val dealt = mutableListOf<Screen.Setup>()
    private var left = 0

    private fun show(setup: Screen.Setup = plain, phone: DeviceConfigurationOverride = DeviceConfigurationOverride { it() }) = compose.show {
        DeviceConfigurationOverride(phone) {
            SetupScreen(setup, onChange = { changes += it }, onInvite = { invited++ }, onDeal = { dealt += it }, onBack = {}, onTell = { told += it })
        }
    }

    @Test
    fun aGameThatCannotShareOnePhoneIsOfferedOnlyToPhonesNearby() {
        show(Screen.Setup(Speed, players = 2, Rules.DEFAULT))

        compose.onNodeWithText("Open a table").assertExists()
        compose.onNodeWithText("Share this phone").assertDoesNotExist()
    }

    @Test
    fun everyGameForOneIsPlayedAloneAndNoOther() {
        var setup by mutableStateOf(plain)
        compose.show { SetupScreen(setup, onChange = {}, onInvite = {}, onDeal = { dealt += it }, onBack = {}, onTell = {}) }

        for (game in Catalog) {
            setup = plain.copy(game = game)

            if (1 in game.players) {
                compose.onNodeWithText("Play alone").performClick()
                assertEquals(setup.copy(players = 1), dealt.last())
            } else {
                compose.onNodeWithText("Play alone").assertDoesNotExist()
            }
        }
    }

    @Test
    fun aPhoneIsSharedByTwoAtLeast() {
        show(Screen.Setup(DealOrNoDeal, players = 2, Rules.DEFAULT, sharing = true))

        compose.onNodeWithTag("players:1").assertDoesNotExist()
        compose.onNodeWithTag("players:2").assertIsSelected()
    }

    @Test
    fun aPlayerSharingThePhoneIsGivenANameOrGoesBackToTheirNumber() {
        val bea = sharing.copy(names = mapOf(Seat(1) to "Bea"))
        show(bea)

        compose.onNodeWithText("Player 1").performScrollTo().performClick()
        compose.nameField().performTextInput(" Ann ")
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Bea").performScrollTo().performClick()
        compose.nameField().performTextClearance()
        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf(sharing.copy(names = bea.names + (Seat(0) to "Ann")), sharing), changes)
    }

    @Test
    fun howToPlayFollowsTheRulesAsTheyAreChosen() {
        var setup by mutableStateOf(plain)
        compose.show { SetupScreen(setup, onChange = {}, onInvite = {}, onDeal = {}, onBack = {}, onTell = {}) }

        compose.onNodeWithText("How to play").performClick()
        compose.onNodeWithText("Be quick.").assertExists()
        compose.onNode(hasText("Jokers") and hasText("Off") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNode(hasText("Lives") and hasText("3") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNodeWithText("Close").performClick()

        setup = plain.copy(rules = Rules.DEFAULT.with(Snap.jokers, true).with(Snap.lives, 5))
        compose.onNodeWithText("How to play").performClick()
        compose.onNode(hasText("Jokers") and hasText("On") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNode(hasText("Lives") and hasText("5") and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun offersEveryTableSizeAndEveryRuleTheGameDeclares() {
        show(sharing)

        for (players in 2..5) {
            compose.onNodeWithTag("players:$players").assertExists()
        }
        compose.onNodeWithText("Pace").assertExists()
        compose.onNodeWithText("Lives").assertExists()
        compose.onNodeWithTag("snap.pace:2").assertExists()
        compose.onNodeWithTag("snap.lives:5").assertExists()
    }

    @Test
    fun theNextGameIsDealtToThoseSeatedOrWaitsForMoreAndOneForFewerSaysSo() {
        var seated by mutableIntStateOf(1)
        val played = mutableListOf<String>()
        compose.show { NextSetupScreen(Screen.Setup(War, players = 2, Rules.DEFAULT), seated, onChange = {}, onDeal = { played += "deal" }, onWait = { played += "wait" }, onBack = {}, onTell = {}) }

        compose.onNodeWithText("Deal to", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Wait for more players").performClick()

        seated = War.players.last
        compose.onNodeWithText("Wait for more players").assertDoesNotExist()
        compose.onNodeWithText("Deal to 4 players").performClick()

        // One more sits down while the rules are set
        seated++
        compose.onNodeWithText("Deal to", substring = true).assertDoesNotExist()
        compose.onNodeWithText("War takes fewer than your 5 players.").assertExists()
        assertEquals(listOf("wait", "deal"), played)
    }

    @Test
    fun showsWhatIsChosenStartingFromEachRulesDefault() {
        show(sharing.copy(players = 4, rules = Rules.DEFAULT.with(Snap.pace, 2)))

        compose.onNodeWithTag("players:4").assertIsSelected()
        compose.onNodeWithTag("players:2").assertIsNotSelected()
        compose.onNodeWithTag("snap.pace:2").assertIsSelected()
        compose.onNodeWithTag("snap.lives:3").assertIsSelected()
    }

    @Test
    fun aRuleThatIsOnOrOffIsASwitch() {
        show()

        compose.onNodeWithTag("snap.jokers").assertTextEquals("Jokers").assertIsOff().performClick()

        assertEquals(listOf(plain.copy(rules = Rules.DEFAULT.with(Snap.jokers, true))), changes)
    }

    @Test
    fun theGameCanBeStartedWithoutScrollingPastItsRules() {
        show(phone = DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 480.dp)))

        compose.onNodeWithTag("snap.jokers").assertIsNotDisplayed()
        compose.onNodeWithText("Open a table").assertIsDisplayed()
        compose.onNodeWithText("Share this phone").assertIsDisplayed()

        compose.onNodeWithTag("snap.jokers").performScrollTo().assertIsDisplayed()
    }

    private fun height(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().size.height

    private fun goalHeights() = Snap.goal.choices.map { height("snap.goal:$it") }.toSet()

    @Test
    fun choicesKeepToOneLine() {
        show(phone = DeviceConfigurationOverride.ForcedSize(DpSize(411.dp, 640.dp)))

        assertEquals(setOf(height("snap.lives:3")), goalHeights())
    }

    @Test
    fun choicesWithNoRoomForOneLineAreAllAsTall() {
        show(phone = DeviceConfigurationOverride.ForcedSize(DpSize(200.dp, 640.dp)))

        assertTrue(goalHeights().single() > height("snap.lives:3"))
    }

    @Test
    fun everyChoiceOfEveryGameIsReadWholeOnASmallPhone() {
        var setup by mutableStateOf(sharing)
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp))) {
                SetupScreen(setup, onChange = {}, onInvite = {}, onDeal = {}, onBack = {}, onTell = {})
            }
        }

        // The chosen one has a check mark beside it, so it needs the most room
        val broken = Catalog.flatMap { game ->
            listOf(game.players.first.coerceAtLeast(2), game.players.last).distinct().flatMap { players ->
                setup = Screen.Setup(game, players, Rules.DEFAULT, sharing = game.takesTurns)

                compose.onAllNodes(hasAnyAncestor(isSelectable()) and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
                    .filterNot { it.isReadWhole }
                    .map { "${game.name} for $players: ${it.layout.layoutInput.text}" }
            }
        }

        assertEquals(emptyList<String>(), broken)
    }

    /** Whether its words are within what is touched to choose it, and broken only between words. */
    private val SemanticsNode.isReadWhole: Boolean
        get() {
            val button = checkNotNull(parent)
            val left = positionInRoot.x - button.positionInRoot.x

            return left >= 0 && left + size.width <= button.size.width && (0 until layout.lineCount - 1).all { layout.layoutInput.text[layout.getLineEnd(it) - 1].isWhitespace() }
        }

    @Test
    fun aTableOfEightCanBeChosenOnTheNarrowestPhone() {
        show(Screen.Setup(Pig, players = 8, Rules.DEFAULT, sharing = true), phone = DeviceConfigurationOverride.ForcedSize(DpSize(280.dp, 640.dp)))

        compose.onNodeWithTag("players:8").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun choosingATableSizeReportsIt() {
        show(sharing)

        compose.onNodeWithTag("players:5").performClick()

        assertEquals(listOf(sharing.copy(players = 5)), changes)
    }

    @Test
    fun choosingARuleKeepsTheOtherRulesAsTheyWere() {
        val fast = Rules.DEFAULT.with(Snap.pace, 2)
        show(plain.copy(rules = fast))

        compose.onNodeWithTag("snap.lives:1").performClick()

        assertEquals(listOf(plain.copy(rules = fast.with(Snap.lives, 1))), changes)
    }

    @Test
    fun aChoiceNotEnoughForThePlayersGivesWayToOneThatIsAndTouchingItSaysWhatToChange() {
        show(sharing.copy(players = 5))

        compose.onNodeWithTag("snap.pace:2").assertIsSelected()
        compose.onNodeWithTag("snap.pace:1").assertIsNotSelected().performClick()

        assertEquals(listOf("To set Pace to 1, choose 4 or fewer players."), told)
        assertEquals(emptyList<Screen.Setup>(), changes)
    }

    @Test
    fun playersChosenToShareThisPhoneDoNotLimitATableForOthers() {
        show(plain.copy(players = 5))

        compose.onNodeWithTag("snap.pace:1").assertIsSelected()
    }

    @Test
    fun aChoiceThatGaveWayIsKeptForFewerPlayers() {
        val five = sharing.copy(players = 5)
        show(five)

        compose.onNodeWithTag("snap.lives:1").performClick()

        assertEquals(listOf(five.copy(rules = Rules.DEFAULT.with(Snap.lives, 1))), changes)
        assertEquals(1, changes.single().copy(players = 4).played[Snap.pace])
    }

    @Test
    fun dealStartsTheGameOnThisPhone() {
        show(sharing)

        compose.onNodeWithText("Deal").performClick()

        assertEquals(listOf(sharing), dealt)
        assertEquals(0, invited)
    }

    @Test
    fun goingBackFromSharingThisPhoneIsNotYetLeaving() {
        var setup by mutableStateOf(plain)
        compose.show { SetupScreen(setup, onChange = { setup = it }, onInvite = {}, onDeal = {}, onBack = { left++ }, onTell = {}) }

        compose.onNodeWithText("Share this phone").performClick()
        compose.onNodeWithText("Deal").assertExists()
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Share this phone").performClick()
        compose.back()
        compose.onNodeWithText("Deal").assertDoesNotExist()
        assertEquals(0, left)

        compose.back()
        assertEquals(1, left)
    }

    @Test
    fun invitingOpensTheGameToPhonesNearby() {
        show()

        compose.onNodeWithText("Open a table").performClick()

        assertEquals(1, invited)
        assertEquals(emptyList<Screen.Setup>(), dealt)
    }

    @Test
    fun aTableThatCouldNotBeOpenedSaysSoAndWhatToTry() {
        show(plain.copy(unopened = true))

        compose.onNodeWithText("Could not open a table. Try again", substring = true).assertExists()
    }

    @Test
    fun nothingIsSaidOfATableUntilOneFailsToOpen() {
        show()

        compose.onNodeWithText("Could not open a table.", substring = true).assertDoesNotExist()
    }
}
