package com.ltlang.runtime

import com.ltlang.LTLangPlugin
import com.ltlang.bridge.GlobalNamespaces
import com.ltlang.file.ScriptFileManager
import com.ltlang.lexer.Lexer
import com.ltlang.parser.Parser
import com.ltlang.parser.ParseException
import com.ltlang.lexer.LexException
import java.io.File

class ScriptManager(
    private val plugin: LTLangPlugin,
    private val files: ScriptFileManager
) {
    private val loaded = linkedMapOf<String, LoadedScript>()
    private val disabled = linkedSetOf<String>()

    data class LoadResult(val loaded: Int, val failed: Int)

    @Synchronized
    fun loadAll(): LoadResult {
        var success = 0
        var failed = 0
        for (file in files.listScripts()) {
            val name = files.relativeName(file)
            if (name in disabled || name in loaded) continue
            if (loadFile(file)) success++ else failed++
        }
        return LoadResult(success, failed)
    }

    @Synchronized
    fun load(name: String): Boolean {
        val file = files.resolve(name) ?: return false
        val relative = files.relativeName(file)
        disabled.remove(relative)
        if (loaded.containsKey(relative)) return true
        return loadFile(file)
    }

    private fun loadFile(file: File): Boolean {
        val name = files.relativeName(file)
        return try {
            val source = file.readText(Charsets.UTF_8).removePrefix("\uFEFF")
            val parsed = Parser(Lexer(source).tokenize()).parse()
            val interpreter = Interpreter()
            interpreter.scriptDirectory = file.parentFile
            val scope = Scope()
            GlobalNamespaces.installInto(scope)
            lateinit var context: ExecutionContext
            context = ExecutionContext(
                globalScope = scope,
                userFunctionInvoker = { fnName, fnArgs -> interpreter.callUserFunction(fnName, fnArgs, context) }
            )
            interpreter.initializeScript(parsed, context)
            val item = LoadedScript(file, parsed, interpreter, scope, interpreter.eventHandlers(parsed))
            loaded[name] = item
            if (plugin.configManager.getBoolean("settings.log-script-loads", true)) {
                plugin.ltLogger.info("Loaded script '$name' (${item.handlers.size} event handlers).")
            }
            true
        } catch (e: LexException) {
            plugin.ltLogger.error("Could not load '$name': lexer error at ${e.line}:${e.column}: ${e.message}")
            false
        } catch (e: ParseException) {
            plugin.ltLogger.error("Could not load '$name': parser error at ${e.line}:${e.column}: ${e.message}")
            false
        } catch (e: Exception) {
            plugin.ltLogger.error("Could not load '$name': ${e.message}", e)
            false
        }
    }

    @Synchronized
    fun unload(name: String): Boolean {
        val key = normalizeName(name) ?: return false
        return loaded.remove(key) != null
    }

    @Synchronized
    fun disable(name: String): Boolean {
        val file = files.resolve(name) ?: return false
        val key = files.relativeName(file)
        loaded.remove(key)
        disabled.add(key)
        return true
    }

    @Synchronized
    fun enable(name: String): Boolean {
        val file = files.resolve(name) ?: return false
        disabled.remove(files.relativeName(file))
        return loadFile(file)
    }

    @Synchronized
    fun reloadAll(): LoadResult {
        val disabledBefore = disabled.toSet()
        loaded.clear()
        disabled.clear()
        disabled.addAll(disabledBefore)
        return loadAll()
    }

    @Synchronized
    fun reload(name: String): Boolean {
        val file = files.resolve(name) ?: return false
        val key = files.relativeName(file)
        loaded.remove(key)
        disabled.remove(key)
        return loadFile(file)
    }

    @Synchronized
    fun snapshot(): List<LoadedScript> = loaded.values.toList()

    @Synchronized
    fun loadedNames(): List<String> = loaded.keys.toList()

    @Synchronized
    fun disabledNames(): List<String> = disabled.toList()

    @Synchronized
    fun shutdown() {
        loaded.clear()
    }

    private fun normalizeName(name: String): String? {
        val file = files.resolve(name) ?: return null
        return files.relativeName(file)
    }
}
