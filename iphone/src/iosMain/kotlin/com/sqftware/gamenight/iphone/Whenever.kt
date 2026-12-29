package com.sqftware.gamenight.iphone

import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue

/** Does [act] on the main thread each time that iOS tells of [notice], until what this answers is called. */
fun whenever(notice: String?, act: () -> Unit): () -> Unit {
    val center = NSNotificationCenter.defaultCenter
    val observer = center.addObserverForName(notice, null, NSOperationQueue.mainQueue) { _ -> act() }

    return { center.removeObserver(observer) }
}
