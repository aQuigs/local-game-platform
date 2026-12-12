package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class LinksTest {
    private fun linksIn(text: String) = text.webLinks().map { text.substring(it.at) to it.to }

    private fun assertLinks(text: String, vararg addresses: String) = assertEquals(addresses.map { it to it }, linksIn(text))

    @Test
    fun anAddressIsFoundAnywhereInARemark() {
        assertLinks("https://a.com/b?c=d&e=f#g", "https://a.com/b?c=d&e=f#g")
        assertLinks("Rules at http://a.com and https://b.org/c/ too", "http://a.com", "https://b.org/c/")
    }

    @Test
    fun theSentenceAroundItIsNoPartOfIt() {
        assertLinks("Seen https://a.com/b.html?", "https://a.com/b.html")
        assertLinks("It's here (https://a.com/b), or \"https://b.org\"...", "https://a.com/b", "https://b.org")
        assertLinks("“https://a.com” is https://b.org’s… ルールはhttps://c.net/d。", "https://a.com", "https://b.org", "https://c.net/d")
        assertLinks("https://en.wikipedia.org/wiki/War_(card_game).", "https://en.wikipedia.org/wiki/War_(card_game)")
    }

    @Test
    fun itOpensHoweverItWasTyped() =
        assertEquals(listOf("Www.a.com" to "https://Www.a.com", "Https://b.org/C" to "https://b.org/C"), linksIn("Www.a.com or Https://b.org/C"))

    @Test
    fun nothingElseIsALink() = assertLinks("Good game.Again? 3.5 https:// www. javascript:alert(1) intent://a.com file:///a Awww...so close")
}
