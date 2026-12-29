package com.sqftware.gamenight.table

actual fun fileAt(path: String): ByteArray? = Piece::class.java.classLoader?.getResource(path)?.readBytes()
