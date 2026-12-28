package com.sqftware.gamenight.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

internal actual val forFiles: CoroutineDispatcher get() = Dispatchers.IO
