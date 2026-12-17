package com.sqftware.gamenight.device

import android.util.Log
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** What the task comes to, or null where it is cancelled or fails, which is logged under [tag] as [failed]. */
internal suspend fun <T> Task<T>.resultOrNull(tag: String, failed: String): T? = suspendCancellableCoroutine { done ->
    addOnCompleteListener { task ->
        task.exception?.let { Log.i(tag, failed, it) }

        done.resume(task.takeIf { it.isSuccessful }?.result)
    }
}
