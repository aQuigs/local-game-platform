package com.sqftware.gamenight.transport.socket

import platform.Foundation.NSLog

actual fun log(who: String, said: String) = NSLog("%s", "$who: $said")
