package com.ltlang.file

import com.ltlang.api.LTLangHost
import java.io.File

class ScriptFileManager(private val host: LTLangHost) {
    val scriptsFolder = File(host.rootFolder, "scripts")
    private val dataFolder = host.rootFolder
    private val canonicalScriptsFolder: File
        get() = scriptsFolder.canonicalFile

    fun initialize() {
        if (!dataFolder.exists()) dataFolder.mkdirs()
        scriptsFolder.mkdirs()
        createChatFilterIfFirstRun()
    }

    private fun createChatFilterIfFirstRun() {
        val marker = File(dataFolder, ".chat-filter-created")
        if (marker.exists()) return
        val chatFilter = File(scriptsFolder, "chat-filter.ltl")
        try {
            if (!chatFilter.exists()) {
                chatFilter.writeText(DEFAULT_SCRIPT.trimIndent() + "\n", Charsets.UTF_8)
            }
            marker.writeText("created", Charsets.UTF_8)
        } catch (e: Exception) {
            host.ltLogger.error("Failed to create default chat-filter.ltl or its marker file: ${e.message}", e)
        }
    }

    fun listScripts(): List<File> = canonicalScriptsFolder.walkTopDown()
        .filter { it.isFile && it.extension.equals("ltl", true) }
        .sortedBy { relativeName(it) }
        .toList()

    fun resolve(name: String): File? {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) return null
        val fileName = if (normalized.endsWith(".ltl", true)) normalized else "$normalized.ltl"
        val base = canonicalScriptsFolder
        val file = File(base, fileName).canonicalFile
        return if (file.toPath().startsWith(base.toPath()) && file.isFile && file.extension.equals("ltl", true)) file else null
    }

    fun relativeName(file: File): String {
        val base = canonicalScriptsFolder.toPath()
        val target = file.canonicalFile.toPath()
        return base.relativize(target).toString().replace('\\', '/')
    }

    companion object {
        private const val DEFAULT_SCRIPT = """
            var bannedWords = ["spam", "scam", "cheat"]

            function containsBannedWord(text):
                for word in bannedWords:
                    if text.toLowerCase().contains(word):
                        return true
                return false

            event on_message(message, player):
                if containsBannedWord(message.content):
                    event.cancel
                    player.sendMessage("Your message was blocked.")
                else:
                    broadcast(player.name + ": " + message.content)
        """
    }
}
