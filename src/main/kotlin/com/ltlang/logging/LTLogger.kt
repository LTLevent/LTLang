package com.ltlang.logging

import com.ltlang.LTLangPlugin
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class LTLogger(private val plugin: LTLangPlugin) {
    private val logFile: File = File(plugin.dataFolder, "logs/latest.log")
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    init {
        logFile.parentFile.mkdirs()
        logFile.writeText("", Charsets.UTF_8)
    }

    @Synchronized
    fun info(message: String) = write("INFO", message)

    @Synchronized
    fun warn(message: String) = write("WARN", message)

    @Synchronized
    fun debug(message: String) {
        if (plugin.configManager.getBoolean("debug", false)) write("DEBUG", message)
    }

    @Synchronized
    fun error(message: String, throwable: Throwable? = null) {
        write("ERROR", message)
        throwable?.let { write("ERROR", "${it::class.simpleName}: ${it.message}") }
    }

    @Synchronized
    private fun write(level: String, message: String) {
        val line = "[${LocalDateTime.now().format(formatter)}] [$level] $message"
        when (level) {
            "ERROR" -> plugin.logger.severe(message)
            "WARN" -> plugin.logger.warning(message)
            else -> plugin.logger.info(message)
        }
        runCatching { logFile.appendText(line + System.lineSeparator(), Charsets.UTF_8) }
    }
}
