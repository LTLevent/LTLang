package com.ltlang.file

import com.ltlang.LTLangPlugin
import java.io.File

class ScriptFileManager(private val plugin: LTLangPlugin) {
    val scriptsFolder = File(plugin.dataFolder, "scripts")
    private val canonicalScriptsFolder: File
        get() = scriptsFolder.canonicalFile

    fun initialize() {
        if (!plugin.dataFolder.exists()) plugin.dataFolder.mkdirs()
        scriptsFolder.mkdirs()
        File(scriptsFolder, "chat-filter.ltl").let { example ->
            if (!example.exists()) example.writeText(DEFAULT_SCRIPT.trimIndent() + "\n", Charsets.UTF_8)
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
