package com.sqftware.gamenight.platform

import java.util.concurrent.TimeUnit
import org.junit.rules.Timeout

/**
 * Fails a test that is still running after two minutes, and says where it is stuck. A deadline set inside a test cannot
 * do that: it cancels coroutines, and a thread blocked on a socket does not hear it.
 */
fun hardDeadline(): Timeout = Timeout.builder().withTimeout(2, TimeUnit.MINUTES).withLookingForStuckThread(true).build()
