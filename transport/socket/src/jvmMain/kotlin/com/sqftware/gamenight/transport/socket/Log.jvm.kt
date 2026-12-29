package com.sqftware.gamenight.transport.socket

import java.util.logging.Logger

// Android puts what is logged this way in its own log, where scripts/hosted-night.sh looks for the port
actual fun log(who: String, said: String) = Logger.getLogger(who).info(said)
