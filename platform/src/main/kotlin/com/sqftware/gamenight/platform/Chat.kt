package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** A few sentences. */
const val LONGEST_REMARK = 200

// Enough to catch up on
private const val MOST_REMARKS = 50

/** Something a player said to everyone at the table, [number]ed after what was said before it. */
@Serializable
data class Remark(val number: Int, val by: String, val text: String)

/** What everyone at a table says to each other there, whichever device hosts it: the latest [remarks], oldest first, or null until the host has told what was said before. */
class Chat(val remarks: StateFlow<List<Remark>?>, val say: (String) -> Unit)

/** Remarks typed by a player or sent by another device, made fit for a screen. */
internal fun List<Remark>.shown() = takeLast(MOST_REMARKS).map { it.copy(by = it.by.shown(), text = it.text.shown(LONGEST_REMARK)) }

internal fun List<Remark>.saying(by: String, text: String): List<Remark> =
    if (text.isBlank()) this else (this + Remark((lastOrNull()?.number ?: 0) + 1, by, text)).shown()
