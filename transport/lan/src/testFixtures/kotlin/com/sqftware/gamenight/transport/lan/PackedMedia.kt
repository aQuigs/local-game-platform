package com.sqftware.gamenight.transport.lan

/** The files themselves, for any host but the app, which has them as Android resources. */
val packedMedia = Media { file -> Media::class.java.getResource("/media/$file")?.readBytes() }
