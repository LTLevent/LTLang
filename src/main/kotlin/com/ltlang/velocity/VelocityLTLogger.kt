package com.ltlang.velocity

import com.ltlang.api.LTLangLog
import org.slf4j.Logger
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class VelocityLTLogger(
    private val slf4jLogger: Logger,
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
            "ERROR" -> slf4jLogger.error(message)
            "WARN" -> slf4jLogger.warn(message)
            "DEBUG" -> slf4jLogger.debug(message)
            else -> slf4jLogger.info(message)
        }
        runCatching { logFile.appendText(line + System.lineSeparator(), Charsets.UTF_8) }
    }
}
