package com.sqftware.gamenight.ui.setup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Only what a setup screen reads matters here: a name, a range of players and rules to choose. It is never played. */
private object Snap : Game<Unit, Unit, Unit> {
    val pace = RuleOption("snap.pace", "Pace", choices = listOf("Slow", "Fast"), default = "Slow")
    val lives = RuleOption("snap.lives", "Lives", choices = listOf(1, 3, 5), default = 3)
    val jokers = RuleOption("snap.jokers", "Jokers", choices = listOf(false, true), default = false)

    override val name = "Snap"
    override val players = 2..5
    override val options = listOf(pace, lives, jokers)

    override fun howToPlay(rules: Rules) = listOf("Be quick.")

    override fun start(players: Int, rules: Rules, seed: Long) = Unit

    override fun legalMoves(state: Unit, seat: Seat) = emptyList<Unit>()

    override fun play(state: Unit, seat: Seat, move: Unit) = Unit

    override fun view(state: Unit, seat: Seat) = Unit

    override fun outcome(state: Unit): Outcome? = null
}

@RunWith(AndroidJUnit4::class)
class SetupScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val playerCounts = mutableListOf<Int>()
    private val ruleSets = mutableListOf<Rules>()
    private var invited = 0
    private var dealt = 0

    private fun show(
        players: Int = 2,
        rules: Rules = Rules.DEFAULT,
        unopened: Boolean = false,
        sharesOnePhone: Boolean = true,
        phone: DeviceConfigurationOverride = DeviceConfigurationOverride { it() },
    ) {
        compose.setContent {
            GameNightTheme {
                DeviceConfigurationOverride(phone) {
                    SetupScreen(
                        Snap,
                        players,
                        rules,
                        unopened,
                        sharesOnePhone,
                        onPlayers = { playerCounts += it },
                        onRules = { ruleSets += it },
                        onInvite = { invited++ },
                        onDeal = { dealt++ },
                        onBack = {},
                    )
                }
            }
        }
    }

    @Test
    fun aGameThatCannotShareOnePhoneIsOfferedOnlyToPhonesNearby() {
        show(sharesOnePhone = false)

        compose.onNodeWithText("Open a table").assertExists()
        compose.onNodeWithText("Everyone shares this phone.").assertDoesNotExist()
        compose.onNodeWithText("Deal").assertDoesNotExist()
    }

    @Test
    fun howToPlayFollowsTheRulesAsTheyAreChosen() {
        var rules by mutableStateOf(Rules.DEFAULT)
        compose.setContent {
            GameNightTheme {
                SetupScreen(Snap, 2, rules, unopened = false, sharesOnePhone = true, onPlayers = {}, onRules = {}, onInvite = {}, onDeal = {}, onBack = {})
            }
        }

        compose.onNodeWithText("How to play").performClick()
        compose.onNodeWithText("Be quick.").assertExists()
        compose.onNode(hasText("Jokers") and hasText("Off") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNode(hasText("Lives") and hasText("3") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNodeWithText("Close").performClick()

        rules = rules.with(Snap.jokers, true).with(Snap.lives, 5)
        compose.onNodeWithText("How to play").performClick()
        compose.onNode(hasText("Jokers") and hasText("On") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNode(hasText("Lives") and hasText("5") and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun offersEveryTableSizeAndEveryRuleTheGameDeclares() {
        show()

        for (players in 2..5) {
            compose.onNodeWithTag("players:$players").assertExists()
        }
        compose.onNodeWithText("Pace").assertExists()
        compose.onNodeWithText("Lives").assertExists()
        compose.onNodeWithTag("snap.pace:Fast").assertExists()
        compose.onNodeWithTag("snap.lives:5").assertExists()
    }

    @Test
    fun showsWhatIsChosenStartingFromEachRulesDefault() {
        show(players = 4, rules = Rules.DEFAULT.with(Snap.pace, "Fast"))

        compose.onNodeWithTag("players:4").assertIsSelected()
        compose.onNodeWithTag("players:2").assertIsNotSelected()
        compose.onNodeWithTag("snap.pace:Fast").assertIsSelected()
        compose.onNodeWithTag("snap.lives:3").assertIsSelected()
    }

    @Test
    fun aRuleThatIsOnOrOffIsASwitch() {
        show()

        compose.onNodeWithTag("snap.jokers").assertTextEquals("Jokers").assertIsOff().performClick()

        assertEquals(listOf(Rules.DEFAULT.with(Snap.jokers, true)), ruleSets)
    }

    @Test
    fun theGameCanBeStartedWithoutScrollingPastItsRules() {
        show(phone = DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 560.dp)))

        compose.onNodeWithTag("snap.jokers").assertIsNotDisplayed()
        compose.onNodeWithText("Open a table").assertIsDisplayed()
        compose.onNodeWithText("Deal").assertIsDisplayed()

        compose.onNodeWithTag("snap.jokers").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun choosingATableSizeReportsIt() {
        show()

        compose.onNodeWithTag("players:5").performClick()

        assertEquals(listOf(5), playerCounts)
    }

    @Test
    fun choosingARuleKeepsTheOtherRulesAsTheyWere() {
        val fast = Rules.DEFAULT.with(Snap.pace, "Fast")
        show(rules = fast)

        compose.onNodeWithTag("snap.lives:1").performClick()

        assertEquals(listOf(fast.with(Snap.lives, 1)), ruleSets)
    }

    @Test
    fun dealStartsTheGameOnThisPhone() {
        show()

        compose.onNodeWithText("Deal").performClick()

        assertEquals(1, dealt)
        assertEquals(0, invited)
    }

    @Test
    fun invitingOpensTheGameToPhonesNearby() {
        show()

        compose.onNodeWithText("Open a table").performClick()

        assertEquals(1, invited)
        assertEquals(0, dealt)
    }

    @Test
    fun aTableThatCouldNotBeOpenedSaysSoAndWhatToTry() {
        show(unopened = true)

        compose.onNodeWithText("Could not open a table.", substring = true).assertExists()
        compose.onNodeWithText("Wi-Fi", substring = true).assertExists()
    }

    @Test
    fun nothingIsSaidOfATableUntilOneFailsToOpen() {
        show()

        compose.onNodeWithText("Could not open a table.", substring = true).assertDoesNotExist()
    }
}
