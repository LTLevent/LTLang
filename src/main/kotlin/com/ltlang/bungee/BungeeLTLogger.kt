package com.ltlang.bungee

import com.ltlang.api.LTLangLog
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.logging.Logger

class BungeeLTLogger(
    private val javaLogger: Logger,
    dataFolder: File,
    private val debugEnabled: () -> Boolean
) : LTLangLog {
    private val logFile = File(dataFolder, "logs/latest.log")
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    init {
        logFile.parentFile.mkdirs()
        logFile.writeText("", Charsets.UTF_8)
    }

    @Synchronized
    override fun info(message: String) = write("INFO", message)

    @Synchronized
    override fun warn(message: String) = write("WARN", message)

    @Synchronized
    override fun debug(message: String) {
        if (debugEnabled()) write("DEBUG", message)
    }

    @Synchronized
    override fun error(message: String, throwable: Throwable?) {
        write("ERROR", message)
        throwable?.let { write("ERROR", "${it::class.simpleName}: ${it.message}") }
    }

    @Synchronized
    private fun write(level: String, message: String) {
        val line = "[${LocalDateTime.now().format(formatter)}] [$level] $message"
        when (level) {
            "ERROR" -> javaLogger.severe(message)
            "WARN" -> javaLogger.warning(message)
            else -> javaLogger.info(message)
        }
        runCatching { logFile.appendText(line + System.lineSeparator(), Charsets.UTF_8) }
    }
}
