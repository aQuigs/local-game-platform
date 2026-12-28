package com.sqftware.gamenight.platform

import kotlinx.coroutines.CoroutineDispatcher

/** Where files are read and written, which may take a while. */
internal expect val forFiles: CoroutineDispatcher
