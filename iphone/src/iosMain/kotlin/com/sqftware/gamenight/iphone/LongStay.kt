package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.transport.socket.log
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.BackgroundTasks.BGContinuedProcessingTask
import platform.BackgroundTasks.BGContinuedProcessingTaskRequest
import platform.BackgroundTasks.BGContinuedProcessingTaskRequestSubmissionStrategy
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSClassFromString
import platform.Foundation.NSError
import platform.darwin.dispatch_get_main_queue

/** As in Info.plist, without which iOS stops the app for asking. */
private const val TABLE = "com.sqftware.gamenight.table"
private const val GAME = "Game Night"

/** How long a night of games is at most, for a bar that fills as it goes on: iOS ends work that does not show how far it has come. */
private val NIGHT = 6.hours

/**
 * What iOS has since version 26 for work that goes on once its app is out of sight, network and all, for as long as the phone can spare it. It tells the player of
 * it, who can end it there. For the main thread alone.
 */
@OptIn(ExperimentalForeignApi::class)
internal class LongStay(private val scope: CoroutineScope) {
    private val scheduler = BGTaskScheduler.sharedScheduler
    private var task: BGContinuedProcessingTask? = null
    private var isWanted = false

    // Once in the life of the app, or iOS stops it
    private val isRegistered by lazy {
        NSClassFromString("BGContinuedProcessingTaskRequest") != null &&
            scheduler.registerForTaskWithIdentifier(TABLE, dispatch_get_main_queue()) { begun -> goOn(begun as BGContinuedProcessingTask) }
    }

    /** Asks for it in these [words], which iOS grants only to an app that is in sight. */
    fun begin(words: String) {
        isWanted = true
        task?.let { return it.updateTitle(words, subtitle = GAME) }
        if (!isRegistered) return

        val request = BGContinuedProcessingTaskRequest(TABLE, title = words, subtitle = GAME).apply {
            strategy = BGContinuedProcessingTaskRequestSubmissionStrategy.BGContinuedProcessingTaskRequestSubmissionStrategyFail
        }
        // It waits for an answer
        scope.launch(Dispatchers.Default) { submit(request) }
    }

    private fun submit(request: BGContinuedProcessingTaskRequest) = memScoped {
        val why = alloc<ObjCObjectVar<NSError?>>()

        if (!scheduler.submitTaskRequest(request, why.ptr)) log("LongStay", "Not granted: ${why.value?.localizedDescription}")
    }

    private fun goOn(begun: BGContinuedProcessingTask) {
        finish(isWhole = true)
        if (!isWanted) return begun.setTaskCompletedWithSuccess(true)

        task = begun
        begun.expirationHandler = { scope.launch { finish(isWhole = false) } }
        begun.progress.totalUnitCount = NIGHT.inWholeSeconds
        scope.launch {
            for (second in 1..<NIGHT.inWholeSeconds) {
                if (task !== begun) break
                begun.progress.completedUnitCount = second
                delay(1.seconds)
            }
        }
    }

    fun end() {
        isWanted = false
        finish(isWhole = true)
    }

    private fun finish(isWhole: Boolean) {
        task?.setTaskCompletedWithSuccess(isWhole)
        task = null
    }
}
