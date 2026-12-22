package com.ltlang.bungee

import com.ltlang.api.LTLangHost
import com.ltlang.bridge.GlobalNamespaces
import com.ltlang.file.ScriptFileManager
import com.ltlang.runtime.Scope
import com.ltlang.runtime.ScriptManager
import net.md_5.bungee.api.plugin.Plugin
import java.io.File

class LTLangBungeePlugin : Plugin(), LTLangHost {
    override val rootFolder get() = dataFolder

    override lateinit var configManager: BungeeConfigManager
        private set
    override lateinit var ltLogger: BungeeLTLogger
        private set
    override lateinit var scriptManager: ScriptManager
        private set
    override val isScriptManagerInitialized: Boolean
        get() = ::scriptManager.isInitialized
    private lateinit var fileManager: ScriptFileManager
    private lateinit var scheduler: BungeeScheduler
    override val isSchedulerInitialized: Boolean
        get() = ::scheduler.isInitialized

    override fun cancelAllScheduledTasksFor(scriptName: String) {
        if (isSchedulerInitialized) scheduler.cancelAllForScript(scriptName)
    }

    override fun installGlobalNamespaces(scope: Scope) {
        GlobalNamespaces.installPlatformless(scope)
    }

    override fun onEnable() {
        dataFolder.mkdirs()
        configManager = BungeeConfigManager(dataFolder)
        configManager.load()
        ltLogger = BungeeLTLogger(logger, dataFolder) { configManager.getBoolean("debug", false) }
        fileManager = ScriptFileManager(this)
        fileManager.initialize()
        BungeeTypes.register(proxy)
        scheduler = BungeeScheduler(proxy, this) { scriptName, callback, result ->
            onTaskFinished(scriptName, callback, result)
        }
        scriptManager = ScriptManager(this, fileManager)
        proxy.pluginManager.registerListener(this, BungeeEventBridge(scriptManager, ltLogger))
        if (configManager.getBoolean("settings.load-scripts-on-start", true)) {
            val result = scriptManager.loadAll()
            ltLogger.info("LTLang enabled: ${result.loaded} scripts loaded, ${result.failed} failed.")
        } else {
            ltLogger.info("LTLang enabled: automatic script loading is disabled in config.properties.")
        }
    }

    override fun onDisable() {
        if (::scriptManager.isInitialized) {
            scriptManager.shutdown()
        }
        if (::ltLogger.isInitialized) ltLogger.info("LTLang disabled.")
    }

    private fun onTaskFinished(scriptName: String, callback: String, result: Result<Any?>) {
        if (result.isFailure) {
            ltLogger.error("Scheduled task '$callback' in '$scriptName' failed: ${result.exceptionOrNull()?.message}")
        }
    }
}
