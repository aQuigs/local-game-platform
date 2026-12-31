package com.sqftware.gamenight

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class ExplorerTest {
    @get:Rule
    val compose = createComposeRule()

    /** What is wrong in the [content], or what leads from there. */
    private fun faultsIn(content: @Composable () -> Unit): List<String> {
        val explorer = Explorer(compose) { "Home" }
        var start by mutableIntStateOf(0)

        compose.show { key(start) { content() } }
        explorer.explore(start = { compose.runOnUiThread { start++ } })

        return explorer.faults.values.flatten()
    }

    /** What is wrong in a menu of [choices], which opens from among [others] that are all alike to look at, and of which there are more with every touch of the first. */
    private fun faultsIn(choices: List<String>, others: Int = 0) = faultsIn {
        var isPicking by remember { mutableStateOf(false) }
        var isOpen by remember { mutableStateOf(false) }
        var many by remember { mutableIntStateOf(others) }

        Column {
            TextButton(onClick = { isPicking = true }) { Text("Filters") }
            if (isPicking) Column {
                repeat(many) { Text("Friend $it") }
                if (many > 0) TextButton(onClick = { many += others }) { Text("Show more") }
                repeat(others) { TextButton(onClick = {}) { Text("Rule $it of the usual") } }
                TextButton(onClick = { isOpen = true }) { Text("House rules") }
                DropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
                    for (choice in choices) DropdownMenuItem({ Text(choice) }, onClick = { isOpen = false })
                }
            }
        }
    }

    @Test
    fun aFewShortChoicesAreFine() = assertEquals(emptyList<String>(), faultsIn(List(12) { "Rule $it" }))

    @Test
    fun aChoiceThatTakesAParagraphIsFoundWhereverItIs() {
        val wall = List(20) { "Whoever goes out by rule $it goes again" }.joinToString()

        assertEquals(listOf(wall), faultsIn(listOf("Any", wall)).map { it.substringAfter(": ") })
    }

    @Test
    fun whatIsWrongIsFoundAmongACrowdThatGrows() = assertEquals(listOf("is 10 screens long"), faultsIn(List(200) { "Rule $it" }, others = 8))

    @Test
    fun whatShowsOnlyAfterOneTouchIsFoundThoughAnotherTakesItAway() {
        val faults = faultsIn {
            var game by remember { mutableStateOf<String?>(null) }
            var isRuled by remember { mutableStateOf(false) }

            Column {
                TextButton(onClick = { game = "Golf" }) { Text("Game") }
                if (game != null) TextButton(onClick = { game = null }) { Text("Clear") }
                if (game != null) TextButton(onClick = { isRuled = true }) { Text("House rules") }
                if (game != null && isRuled) Text(List(50) { "Rule $it" }.joinToString("\n"))
            }
        }

        assertEquals(listOf("says this in 50 lines"), faults.map { it.substringBefore(':') })
    }

    @Test
    fun aMenuWithoutEndIsFound() = assertEquals(listOf("is 10 screens long"), faultsIn(List(200) { "Rule $it" }))
}
