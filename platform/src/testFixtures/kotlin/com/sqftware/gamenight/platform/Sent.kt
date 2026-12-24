package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Snapshot

/** As a guest is sent it, to ask the page about. */
fun Snapshot.asSent(): String = showing(match = 1).written()
