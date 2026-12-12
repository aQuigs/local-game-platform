package com.sqftware.gamenight.ui.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performFirstLinkClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Remark
import com.sqftware.gamenight.show
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemarkTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<String>()

    private val browser = object : UriHandler {
        override fun openUri(uri: String) {
            opened += uri
        }
    }

    @Test
    fun aLinkInARemarkOpens() {
        compose.show {
            CompositionLocalProvider(LocalUriHandler provides browser) { Said(Remark(1, "Bea", "ルールはHttps://www.pagat.com/war/war.html。"), mine = false) }
        }

        compose.onNodeWithText("ルール", substring = true, useUnmergedTree = true).performFirstLinkClick()

        assertEquals(listOf("https://www.pagat.com/war/war.html"), opened)
    }
}
