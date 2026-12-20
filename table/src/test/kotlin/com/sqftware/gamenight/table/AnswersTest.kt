package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

class AnswersTest {
    @Test
    fun whatMeansTheAnswerIsRight() {
        val right = mapOf(
            "WHAT IS THE EIFFEL TOWER" to "Eiffel Tower",
            "EIFEL TOWER" to "Eiffel Tower",
            "BEYONCE" to "Beyoncé",
            "SALT AND PEPPER" to "Salt & pepper",
            "ICECREAM" to "Ice cream",
            "WHOS ABRAHAM LINCLON" to "Abraham Lincoln",
            "THE WHO" to "The Who",
            "A" to "A",
            "1969" to "1969",
            "MASH" to "M*A*S*H",
            "USA" to "U.S.A.",
            "AI" to "A.I.",
            "JACK IN THE BOX" to "Jack-in-the-box",
            "SPYDERMAN" to "Spiderman",
            "AHA" to "a-ha",
        )

        assertEquals(emptyMap<String, String>(), right.filterNot { (typed, answer) -> isAnswer(typed, listOf(answer)) })
    }

    @Test
    fun whatMeansAnythingElseIsWrong() {
        val wrong = mapOf(
            "1968" to "1969",
            "IRAN" to "Iraq",
            "APOLLO 12" to "Apollo 11",
            "MARS" to "Venus",
            "" to "Venus",
            "THE" to "The Who",
            "SOUTH KOREA" to "North Korea",
            "NORTH CAROLINA" to "South Carolina",
            "HORSE" to "House",
            "VITAMIN D" to "Vitamin C",
            "VITAMIN" to "Vitamin A",
            "HENRY IV" to "Henry VI",
            "WORLD WAR I" to "World War II",
            "SUPER BOWL LXXXIV" to "Super Bowl LXXXVI",
            "ABRAHAM" to "Abraham Lincoln",
        )

        assertEquals(emptyMap<String, String>(), wrong.filter { (typed, answer) -> isAnswer(typed, listOf(answer)) })
    }

    @Test
    fun whatIsTypedIsTheAnswerThatItSaysBeforeOneThatItIsASlipFrom() {
        val answers = listOf(listOf("Apiary", "Bee yard"), listOf("Aviary"))

        assertEquals(listOf("Apiary", "Aviary", "Apiary", null), listOf("the apairy", "AVIARY", "BEEYARD", "BARN").map { answerOf(it, answers)?.first() })
    }

    @Test
    fun anyOfSeveralAnswersWillDo() = assertEquals(listOf(true, true, false), listOf("SODA", "POP", "JUICE").map { isAnswer(it, listOf("Soda", "Pop")) })
}
