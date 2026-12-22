package com.ltlang.api

import com.ltlang.runtime.Scope
import com.ltlang.runtime.ScriptManager
import java.io.File

interface LTLangConfigSource {
    fun getBoolean(path: String, default: Boolean = false): Boolean
    fun getString(path: String, default: String = ""): String
    fun getInt(path: String, default: Int = 0): Int
    fun getLong(path: String, default: Long = 0L): Long
    fun getDouble(path: String, default: Double = 0.0): Double
}

interface LTLangLog {
    fun info(message: String)
    fun warn(message: String)
    fun debug(message: String)
    fun error(message: String, throwable: Throwable? = null)
}

interface LTLangHost {
    val rootFolder: File
    val configManager: LTLangConfigSource
    val ltLogger: LTLangLog
    val scriptManager: ScriptManager
    val isScriptManagerInitialized: Boolean
    val isSchedulerInitialized: Boolean
    fun cancelAllScheduledTasksFor(scriptName: String)
    fun installGlobalNamespaces(scope: Scope)
}
