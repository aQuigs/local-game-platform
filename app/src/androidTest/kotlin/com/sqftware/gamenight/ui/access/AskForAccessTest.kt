package com.sqftware.gamenight.ui.access

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.TestAccess
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.tap
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Answered by Android itself, which refuses unasked what an app never declared. The screen tests answer for it. */
@RunWith(AndroidJUnit4::class)
class AskForAccessTest {
    @get:Rule
    val compose = createComposeRule()

    private val refused = TestAccess(allowed = false)
    private val done = mutableListOf<String>()

    @Test
    fun whatAndroidRefusesIsDoneOnlyWhereItCanBeDoneWithout() {
        compose.show {
            val needing = refused.required()
            val wanting = refused.optional()

            Column {
                Button(onClick = { wanting { done += "wanting" } }) { Text("Wanting") }
                Button(onClick = { needing { done += "needing" } }) { Text("Needing") }
            }
        }

        compose.tap("Wanting")
        compose.waitUntil("a refusal", 5_000) { done.isNotEmpty() }
        compose.tap("Needing")
        compose.waitUntil("to be told of a refusal", 5_000) { compose.shows("Allow nearby devices") }

        assertEquals(listOf("wanting"), done)
    }
}
