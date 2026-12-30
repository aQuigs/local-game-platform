package com.sqftware.gamenight.ui.setup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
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
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.Screen
import com.sqftware.gamenight.back
import com.sqftware.gamenight.breaksBetweenWords
import com.sqftware.gamenight.choose
import com.sqftware.gamenight.closeOverAll
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.clue.Clue
import com.sqftware.gamenight.games.dealornodeal.DealOrNoDeal
import com.sqftware.gamenight.games.dominoes.Dominoes
import com.sqftware.gamenight.games.pig.Pig
import com.sqftware.gamenight.games.roulette.Roulette
import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.games.speed.Speed
import com.sqftware.gamenight.games.tictactoe3d.TicTacToe3D
import com.sqftware.gamenight.games.twister.Mats
import com.sqftware.gamenight.games.twister.Twister
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.games.war.WarState
import com.sqftware.gamenight.games.yahtzee.Yahtzee
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.nameField
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.sharers
import com.sqftware.gamenight.tap
import com.sqftware.gamenight.ui.SEAT_MORE_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Only what a setup screen reads matters here: a name, a range of players and rules to choose. It is never played. */
private object Snap : Game<WarState> by War {
    val pace = RuleOption.Pick("snap.pace", "Pace", choices = listOf(1, 2), default = 1, most = mapOf(1 to 4))
    val lives = RuleOption.Pick("snap.lives", "Lives", choices = listOf(1, 3, 5), default = 3, least = mapOf(5 to 3))
    val goal = RuleOption.Pick("snap.goal", "Goal", choices = listOf(0, 200, 500), default = 0, words = mapOf(0 to "One hand"))
    val jokers = RuleOption.Switch("snap.jokers", "Jokers", default = false)
    val wild = RuleOption.Switch("snap.wild", "Wild jokers", default = false, onlyWith = { it[jokers] })

    override val name = "Snap"
    override val players = 2..5
    override val usualMost = 5
    override val options = listOf(pace, lives, goal, jokers, wild)

    override fun howToPlay(rules: Rules) = paragraphs("Be quick.")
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

    private val ways = listOf("Host a game", "Pass this phone", "Just me")

    private fun show(setup: Screen.Setup = plain, phone: DeviceConfigurationOverride = DeviceConfigurationOverride { it() }) = compose.show {
        DeviceConfigurationOverride(phone) {
            SetupScreen(setup, onChange = { changes += it }, onInvite = { invited++ }, onDeal = { dealt += it }, onBack = {}, onTell = { told += it })
        }
    }

    @Test
    fun onlyTheWaysTheGameCanBePlayedAreOffered() {
        var setup by mutableStateOf(Screen.Setup(Yahtzee, players = 2, Rules.DEFAULT))
        compose.show { SetupScreen(setup, onChange = {}, onInvite = {}, onDeal = {}, onBack = {}, onTell = {}) }

        fun offered() = ways.filter { compose.shows(it) }

        assertEquals(ways, offered())

        setup = setup.copy(game = War)
        assertEquals(listOf("Host a game", "Pass this phone"), offered())

        setup = setup.copy(game = Solitaire)
        assertEquals(listOf("Host a game", "Just me"), offered())

        setup = setup.copy(game = Speed)
        assertEquals(listOf("Host a game"), offered())
    }

    @Test
    fun eachWayToPlayIsReadWholeInTwoLinesAtMostOnASmallPhoneInLargeText() {
        show(Screen.Setup(Yahtzee, players = 2, Rules.DEFAULT), phone = DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(1.3f))

        for (way in ways) {
            val words = compose.onNodeWithText(way, useUnmergedTree = true).fetchSemanticsNode().layout

            assertTrue("$way takes ${words.lineCount} lines", words.lineCount <= 2)
            assertTrue("$way is broken within a word", words.breaksBetweenWords)
        }
    }

    @Test
    fun aGameThatDealsHandsIsDealtAndAnyOtherStarted() {
        var setup by mutableStateOf(Screen.Setup(Yahtzee, players = 2, Rules.DEFAULT, sharing = true))
        compose.show { SetupScreen(setup, onChange = {}, onInvite = {}, onDeal = {}, onBack = {}, onTell = {}) }

        compose.onNodeWithText("Start").assertExists()
        compose.onNodeWithText("Deal").assertDoesNotExist()

        for (game in listOf(War, Dominoes, Solitaire, Clue)) {
            setup = setup.copy(game = game)
            compose.onNodeWithText("Deal").assertExists()
        }
    }

    @Test
    fun everyGameForOneIsPlayedAloneAndNoOther() {
        var setup by mutableStateOf(plain)
        compose.show { SetupScreen(setup, onChange = {}, onInvite = {}, onDeal = { dealt += it }, onBack = {}, onTell = {}) }

        for (game in Catalog) {
            setup = plain.copy(game = game)

            if (1 in game.players) {
                compose.onNodeWithText("Just me").performClick()
                assertEquals(setup.copy(players = 1), dealt.last())
            } else {
                compose.onNodeWithText("Just me").assertDoesNotExist()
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
        compose.closeOverAll()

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
        compose.onNodeWithTag("snap.lives").performClick()
        for (lives in Snap.lives.choices) {
            compose.onNodeWithTag("snap.lives:$lives").assertExists()
        }
    }

    @Test
    fun showsWhatIsChosenStartingFromEachRulesDefault() {
        show(sharing.copy(players = 4, rules = Rules.DEFAULT.with(Snap.pace, 2)))

        compose.onNodeWithTag("players:4").assertIsSelected()
        compose.onNodeWithTag("players:2").assertIsNotSelected()
        compose.onNodeWithTag("snap.pace").assertTextEquals("2")
        compose.onNodeWithTag("snap.lives").assertTextEquals("3")
        compose.onNodeWithTag("snap.goal").assertTextEquals("One hand")
    }

    @Test
    fun aRuleThatMattersOnlyWithAnothersChoiceIsGrayedOutWithoutIt() {
        var setup by mutableStateOf(plain)
        compose.show { SetupScreen(setup, onChange = { setup = it }, onInvite = {}, onDeal = {}, onBack = {}, onTell = {}) }
        compose.onNodeWithTag("snap.wild").performScrollTo().assertIsNotEnabled()

        compose.onNodeWithTag("snap.jokers").performScrollTo().performClick()

        compose.onNodeWithTag("snap.wild").assertIsEnabled().assertIsOff()
    }

    @Test
    fun aRuleThatIsOnOrOffIsASwitch() {
        show()

        compose.onNodeWithTag("snap.jokers").assertTextEquals("Jokers").assertIsOff().performClick()

        assertEquals(listOf(plain.copy(rules = Rules.DEFAULT.with(Snap.jokers, true))), changes)
    }

    @Test
    fun theGameCanBeStartedWithoutScrollingPastItsRules() {
        show(phone = DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 360.dp)))

        compose.onNodeWithTag("snap.jokers").assertIsNotDisplayed()
        compose.onNodeWithText("Host a game").assertIsDisplayed()
        compose.onNodeWithText("Pass this phone").assertIsDisplayed()

        compose.onNodeWithTag("snap.jokers").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun moreShareThePhoneThanAGameIsMeantForOnceTheyAreAllowed() {
        val sharing = Screen.Setup(Pig, players = 2, Rules.DEFAULT, sharing = true)
        show(sharing)

        compose.onNodeWithTag("players:${Pig.usualMost}").assertExists()
        compose.onNodeWithTag("players:${Pig.usualMost + 1}").assertDoesNotExist()
        compose.onNodeWithTag(SEAT_MORE_TAG).performScrollTo().assertIsOff().performClick()
        assertEquals(listOf(sharing.copy(seatsMore = true)), changes)
    }

    @Test
    fun everyChoiceOfEveryGameIsReadWholeOnASmallPhone() {
        var setup by mutableStateOf(sharing)
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp))) {
                SetupScreen(setup, onChange = {}, onInvite = {}, onDeal = {}, onBack = {}, onTell = {})
            }
        }

        // The chosen one has a check mark beside it, so it needs the most room. Of a house rule, only the chosen one shows until its menu opens
        val broken = Catalog.flatMap { game ->
            val keys = game.options.filterIsInstance<RuleOption.Pick>().map { it.key }
            val menus = SemanticsMatcher("a house rule's menu") { it.config.getOrNull(SemanticsProperties.TestTag) in keys }

            val counts = if (game.takesTurns) game.sharers() else game.players.toList()

            listOf(counts.first().coerceAtLeast(2), counts.last()).distinct().flatMap { players ->
                setup = Screen.Setup(game, players, Rules.DEFAULT, sharing = game.takesTurns)

                compose.onAllNodes(hasAnyAncestor(isSelectable() or menus) and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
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

            return left >= 0 && left + size.width <= button.size.width && layout.breaksBetweenWords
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
    fun aRuleOfSeveralChoicesIsChosenFromItsMenuKeepingTheOtherRulesAsTheyWere() {
        val fast = Rules.DEFAULT.with(Snap.pace, 2)
        show(plain.copy(rules = fast))

        compose.choose("snap.lives", 1)

        assertEquals(listOf(plain.copy(rules = fast.with(Snap.lives, 1))), changes)
    }

    @Test
    fun aChoiceNotForSoManyPlayersGivesWayToOneThatIsAndTouchingItSaysWhatToChange() {
        show(sharing.copy(players = 5))

        compose.onNodeWithTag("snap.pace").assertTextEquals("2")
        compose.choose("snap.pace", 1)

        assertEquals(listOf("To set Pace to 1, play with 4 or fewer players."), told)
        assertEquals(emptyList<Screen.Setup>(), changes)
    }

    @Test
    fun aSwitchThatCannotBeOffForSoManyPlayersIsOnAndTouchingItSaysWhatToChange() {
        show(Screen.Setup(TicTacToe3D, players = 4, Rules.DEFAULT, sharing = true))

        compose.onNodeWithTag(TicTacToe3D.fourthOption.key).assertIsOn().performClick()

        assertEquals(listOf("To set 4D to Off, play with 3 or fewer players."), told)
        assertEquals(emptyList<Screen.Setup>(), changes)
    }

    @Test
    fun aSmallestBetTooBigForTheBuyInSaysWhatItNeeds() {
        show(Screen.Setup(Roulette, players = 2, Rules.DEFAULT))

        compose.choose("roulette.least", 5_000)

        assertEquals(listOf("To set Smallest bet to $5,000, set Buy-in to $50,000 or more."), told)
        assertEquals(emptyList<Screen.Setup>(), changes)
    }

    @Test
    fun aChoiceForMorePlayersSaysSoToo() {
        show(sharing)

        compose.choose("snap.lives", 5)

        assertEquals(listOf("To set Lives to 5, play with 3 or more players."), told)
        assertEquals(emptyList<Screen.Setup>(), changes)
    }

    @Test
    fun aGameWithAPhoneForEachPlayerIsNotForThisPhoneAlone() {
        val mine = Rules.DEFAULT.with(Twister.mats, Mats.EACH.ordinal)
        val here = Screen.Setup(Twister, players = 2, mine, sharing = true)
        show(here)

        compose.onNodeWithTag("players:2").assertIsDisplayed()
        compose.onNodeWithTag("players:3").assertDoesNotExist()
        compose.onNodeWithTag("twister.mat").assertTextEquals("On one phone")
        compose.choose("twister.mat", Mats.SHARED.ordinal)

        assertEquals(listOf("To set Mat to Shared on every phone, host a game, with a phone for each player."), told)
        assertEquals(emptyList<Screen.Setup>(), changes)
        assertEquals("kept for a table", mine, here.rules)
    }

    @Test
    fun playersChosenToShareThisPhoneDoNotLimitATableForOthers() {
        show(plain.copy(players = 5))

        compose.onNodeWithTag("snap.pace").assertTextEquals("1")
    }

    @Test
    fun aChoiceThatGaveWayIsKeptForFewerPlayers() {
        val five = sharing.copy(players = 5)
        show(five)

        compose.choose("snap.lives", 1)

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

        compose.onNodeWithText("Pass this phone").performClick()
        compose.onNodeWithText("Deal").assertExists()
        compose.tap("Back")
        compose.onNodeWithText("Pass this phone").performClick()
        compose.back()
        compose.onNodeWithText("Deal").assertDoesNotExist()
        assertEquals(0, left)

        compose.back()
        assertEquals(1, left)
    }

    @Test
    fun invitingOpensTheGameToPhonesNearby() {
        show()

        compose.onNodeWithText("Host a game").performClick()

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
