package com.sqftware.gamenight.transport.lan

import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.rules.TemporaryFolder

/** That [script], one of the page's tests, answers each of these questions with the same numbers as the app does. */
fun TemporaryFolder.assertAlike(script: String, asked: List<Pair<String, List<List<Double>>>>) {
    val questions = newFile()

    questions.writeText(asked.joinToString("") { (question) -> "$question\n" })
    val answers = answers(questions, mapOf(script to "/$script"), script).readLines()

    assertEquals(asked.size, answers.size)
    for ((each, answer) in asked zip answers) {
        val (question, numbers) = each
        for ((app, page) in numbers zip Json.decodeFromString<List<List<Double>>>(answer)) assertArrayEquals("$question: $app is $page", app.toDoubleArray(), page.toDoubleArray(), 1e-9)
    }
}
