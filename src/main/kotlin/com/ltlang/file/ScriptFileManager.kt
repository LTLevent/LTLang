package com.ltlang.file

import com.ltlang.LTLangPlugin
import java.io.File

class ScriptFileManager(private val plugin: LTLangPlugin) {
    val scriptsFolder = File(plugin.dataFolder, "scripts")

    fun initialize() {
        if (!plugin.dataFolder.exists()) plugin.dataFolder.mkdirs()
        scriptsFolder.mkdirs()
        File(scriptsFolder, "chat-filter.ltl").let { example ->
            if (!example.exists()) example.writeText(DEFAULT_SCRIPT.trimIndent() + "\n", Charsets.UTF_8)
        }
    }

    fun listScripts(): List<File> = scriptsFolder.walkTopDown()
        .filter { it.isFile && it.extension.equals("ltl", true) }
        .sortedBy { relativeName(it) }
        .toList()

    fun resolve(name: String): File? {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) return null
        val fileName = if (normalized.endsWith(".ltl", true)) normalized else "$normalized.ltl"
        val file = File(scriptsFolder, fileName).canonicalFile
        val base = scriptsFolder.canonicalFile.toPath()
        return if (file.toPath().startsWith(base) && file.isFile && file.extension.equals("ltl", true)) file else null
    }

    fun relativeName(file: File): String = scriptsFolder.toPath().relativize(file.toPath()).toString().replace('\\', '/')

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
