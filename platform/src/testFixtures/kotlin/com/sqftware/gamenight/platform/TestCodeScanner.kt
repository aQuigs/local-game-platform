package com.sqftware.gamenight.platform

/** Reads whatever [code] a test holds up to it. */
class TestCodeScanner : CodeScanner {
    var code: String? = null

    override suspend fun scan() = code
}
