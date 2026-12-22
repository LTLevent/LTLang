package com.ltlang.logging

object ScriptErrorFormatter {

    enum class Kind(val label: String) {
        SYNTAX("SyntaxError"),
        RUNTIME("RuntimeError"),
        INTERNAL("InternalError")
    }

    data class Report(
        val scriptName: String,
        val kind: Kind,
        val line: Int,
        val column: Int,
        val message: String,
        val sourceLine: String?
    ) {
        companion object {
            private const val LINE_PREFIX = "    "
        }

        fun plainLines(): List<String> {
            val out = mutableListOf<String>()
            out.add("[ERROR] $scriptName")
            if (sourceLine != null && line > 0) {
                out.add("$LINE_PREFIX$sourceLine")
                out.add(LINE_PREFIX + caretPadding(column) + "^")
            }
            val where = if (line > 0) " in line $line:$column" else ""
            out.add("${kind.label}$where: $message")
            return out
        }

        fun coloredLines(): List<String> {
            val gray = org.bukkit.ChatColor.GRAY
            val red = org.bukkit.ChatColor.RED
            val white = org.bukkit.ChatColor.WHITE
            val reset = org.bukkit.ChatColor.RESET
            val out = mutableListOf<String>()
            out.add("$red[ERROR] $reset$scriptName")
            if (sourceLine != null && line > 0) {
                out.add("$gray$LINE_PREFIX$sourceLine$reset")
                out.add("${red}${LINE_PREFIX}${caretPadding(column)}^${reset}")
            }
            val where = if (line > 0) " in line $line:$column" else ""
            out.add("$red${kind.label}$where: $white$message$reset")
            return out
        }

        private fun caretPadding(column: Int): String {
            val count = (column - 1).coerceAtLeast(0)
            return " ".repeat(count)
        }
    }

    fun build(
        scriptName: String,
        kind: Kind,
        line: Int,
        column: Int,
        message: String,
        source: String?
    ): Report {
        val sourceLine = if (source != null && line > 0) line(source, line) else null
        return Report(scriptName, kind, line, column, message, sourceLine)
    }

    private fun line(source: String, line: Int): String? {
        val lines = source.split("\n")
        val index = line - 1
        if (index < 0 || index >= lines.size) return null
        return lines[index].removeSuffix("\r")
    }
}
