package com.ltlang.runtime

import com.ltlang.api.LTLangHost
import com.ltlang.file.ScriptFileManager
import com.ltlang.lexer.Lexer
import com.ltlang.parser.Parser
import com.ltlang.parser.ParseException
import com.ltlang.lexer.LexException
import com.ltlang.logging.ScriptErrorFormatter
import java.io.File

class ScriptManager(
    private val host: LTLangHost,
    private val files: ScriptFileManager
) {
    private val loaded = linkedMapOf<String, LoadedScript>()
    private val disabled = linkedSetOf<String>()

    data class LoadResult(val loaded: Int, val failed: Int)

    var lastError: String? = null
        private set

    var lastErrorReport: ScriptErrorFormatter.Report? = null
        private set

    @Synchronized
    fun loadAll(): LoadResult {
        var success = 0
        var failed = 0
        for (file in files.listScripts()) {
            val name = files.relativeName(file)
            if (name in disabled || name in loaded) continue
            if (loadFile(file) != null) success++ else failed++
        }
        return LoadResult(success, failed)
    }

    @Synchronized
    fun load(name: String): Boolean {
        val file = files.resolve(name) ?: run { fileNotFound(name); return false }
        val relative = files.relativeName(file)
        disabled.remove(relative)
        if (loaded.containsKey(relative)) return true
        return loadFile(file) != null
    }

    private fun fileNotFound(name: String) {
        lastError = "Script file not found"
        val report = ScriptErrorFormatter.build(name, ScriptErrorFormatter.Kind.INTERNAL, 0, 0, "Script file not found", null)
        lastErrorReport = report
    }

    private fun loadFile(file: File): LoadedScript? {
        val name = files.relativeName(file)
        lastError = null
        lastErrorReport = null
        var source = ""
        return try {
            source = file.readText(Charsets.UTF_8).removePrefix("\uFEFF")
            val parsed = Parser(Lexer(source).tokenize()).parse()
            val interpreter = Interpreter()
            interpreter.scriptDirectory = file.parentFile
            val scope = Scope()
            host.installGlobalNamespaces(scope)
            val item = LoadedScript(file, parsed, interpreter, scope, interpreter.eventHandlers(parsed))
            item.maxSteps = host.configManager.getLong("settings.max-loop-steps", 2_000_000L)
            item.maxCallDepth = host.configManager.getInt("settings.max-call-depth", 256)
            item.timeoutMillis = host.configManager.getLong("settings.script-timeout-ms", 5_000L)
            val guard = item.newGuard()
            lateinit var context: ExecutionContext
            context = ExecutionContext(
                globalScope = scope,
                userFunctionInvoker = { fnName, fnArgs -> interpreter.callUserFunction(fnName, fnArgs, context) },
                valueInvoker = { callee, callArgs -> interpreter.callValue(callee, callArgs, context) },
                guard = guard,
                script = item,
                scriptDirectory = interpreter.scriptDirectory
            )
            try {
                interpreter.initializeScript(parsed, context)
            } finally {
                item.releaseGuard(guard)
            }
            loaded[name] = item
            if (host.configManager.getBoolean("settings.log-script-loads", true)) {
                host.ltLogger.info("Loaded script '$name' (${item.handlers.size} event handlers).")
            }
            dispatchScriptLoad(item, name)
            item
        } catch (e: LexException) {
            lastError = "lexer error at ${e.line}:${e.column}: ${e.msg}"
            val report = ScriptErrorFormatter.build(name, ScriptErrorFormatter.Kind.SYNTAX, e.line, e.column, e.msg, source)
            lastErrorReport = report
            logReport(report)
            null
        } catch (e: ParseException) {
            lastError = "parser error at ${e.line}:${e.column}: ${e.msg}"
            val report = ScriptErrorFormatter.build(name, ScriptErrorFormatter.Kind.SYNTAX, e.line, e.column, e.msg, source)
            lastErrorReport = report
            logReport(report)
            null
        } catch (e: RuntimeError) {
            val withName = e.withScriptName(name)
            lastError = withName.describe()
            val report = ScriptErrorFormatter.build(name, ScriptErrorFormatter.Kind.RUNTIME, withName.line, withName.column, withName.message ?: "Unknown error", source)
            lastErrorReport = report
            logReport(report)
            null
        } catch (e: Exception) {
            lastError = e.message ?: e::class.simpleName ?: "unknown error"
            val report = ScriptErrorFormatter.build(name, ScriptErrorFormatter.Kind.INTERNAL, 0, 0, lastError ?: "unknown error", source)
            lastErrorReport = report
            logReport(report, e)
            null
        }
    }

    private fun logReport(report: ScriptErrorFormatter.Report, throwable: Throwable? = null) {
        val lines = report.plainLines()
        for ((index, line) in lines.withIndex()) {
            if (index == lines.lastIndex && throwable != null) host.ltLogger.error(line, throwable)
            else host.ltLogger.error(line)
        }
    }

    @Synchronized
    fun unload(name: String): Boolean {
        val key = normalizeName(name) ?: return false
        if (host.isSchedulerInitialized) host.cancelAllScheduledTasksFor(key)
        return loaded.remove(key) != null
    }

    @Synchronized
    fun disable(name: String): Boolean {
        val file = files.resolve(name) ?: return false
        val key = files.relativeName(file)
        if (host.isSchedulerInitialized) host.cancelAllScheduledTasksFor(key)
        loaded.remove(key)
        disabled.add(key)
        return true
    }

    @Synchronized
    fun enable(name: String): Boolean {
        val file = files.resolve(name) ?: return false
        val key = files.relativeName(file)
        val wasDisabled = disabled.remove(key)
        val result = loadFile(file)
        if (result == null && wasDisabled) disabled.add(key)
        return result != null
    }

    @Synchronized
    fun reloadAll(): LoadResult {
        val backup = loaded.toMap()
        val disabledBefore = disabled.toSet()
        if (host.isSchedulerInitialized) {
            for (key in backup.keys) host.cancelAllScheduledTasksFor(key)
        }
        loaded.clear()
        disabled.clear()
        disabled.addAll(disabledBefore)
        val result = loadAll()
        for ((key, script) in backup) {
            if (key !in loaded && key !in disabled) loaded[key] = script
        }
        return result
    }

    @Synchronized
    fun reload(name: String): Boolean {
        val file = files.resolve(name) ?: run { fileNotFound(name); return false }
        val key = files.relativeName(file)
        val previous = loaded[key]
        val wasDisabled = disabled.remove(key)
        if (host.isSchedulerInitialized) host.cancelAllScheduledTasksFor(key)
        val result = loadFile(file)
        if (result == null) {
            if (previous != null) loaded[key] = previous
            if (wasDisabled) disabled.add(key)
            return false
        }
        return true
    }

    @Synchronized
    fun snapshot(): List<LoadedScript> = loaded.values.toList()

    @Synchronized
    fun loadedNames(): List<String> = loaded.keys.toList()

    @Synchronized
    fun disabledNames(): List<String> = disabled.toList()

    @Synchronized
    fun shutdown() {
        if (host.isSchedulerInitialized) {
            for (key in loaded.keys) host.cancelAllScheduledTasksFor(key)
        }
        loaded.clear()
    }

    private fun normalizeName(name: String): String? {
        val file = files.resolve(name) ?: return null
        return files.relativeName(file)
    }

    private fun dispatchScriptLoad(item: LoadedScript, name: String) {
        val handler = item.handlers.firstOrNull { it.eventName == "on_script_load" } ?: return
        val guard = item.newGuard()
        try {
            synchronized(item.lock) {
                lateinit var context: ExecutionContext
                context = ExecutionContext(
                    globalScope = item.globalScope,
                    userFunctionInvoker = { fnName, fnArgs -> item.interpreter.callUserFunction(fnName, fnArgs, context) },
                    valueInvoker = { callee, callArgs -> item.interpreter.callValue(callee, callArgs, context) },
                    guard = guard,
                    script = item,
                    scriptDirectory = item.interpreter.scriptDirectory
                )
                item.interpreter.runEventHandler(handler, context, mapOf("name" to name, "script" to name))
            }
        } catch (e: RuntimeError) {
            host.ltLogger.error("Runtime error in '$name' event 'on_script_load': ${e.withScriptName(name).describe()}")
        } catch (e: ScriptStoppedException) {
            host.ltLogger.error("Script '$name' stopped during 'on_script_load': ${e.reason}")
        } catch (e: Exception) {
            host.ltLogger.error("Unexpected error in '$name' event 'on_script_load': ${e.message}", e)
        } finally {
            item.releaseGuard(guard)
        }
    }

    @Synchronized
    fun stopScript(name: String): Boolean {
        val file = files.resolve(name) ?: return false
        val key = files.relativeName(file)
        val item = loaded[key] ?: return false
        item.requestStop()
        return true
    }

    @Synchronized
    fun resumeScript(name: String): Boolean {
        val file = files.resolve(name) ?: return false
        val key = files.relativeName(file)
        val item = loaded[key] ?: return false
        item.resume()
        return true
    }
}
