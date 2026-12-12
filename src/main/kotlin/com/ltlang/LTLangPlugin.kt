package com.ltlang

import com.ltlang.api.LTLangRegistry
import com.ltlang.bridge.BukkitTypes
import com.ltlang.bridge.EventBridge
import com.ltlang.bridge.ProgrammaticEvents
import com.ltlang.command.LTLangCommand
import com.ltlang.config.ConfigManager
import com.ltlang.file.ScriptFileManager
import com.ltlang.logging.LTLogger
import com.ltlang.runtime.Scheduler
import com.ltlang.runtime.ScriptManager
import org.bukkit.plugin.java.JavaPlugin

class LTLangPlugin : JavaPlugin() {
    lateinit var ltLogger: LTLogger
        private set
    lateinit var configManager: ConfigManager
        private set
    lateinit var fileManager: ScriptFileManager
        private set
    lateinit var scriptManager: ScriptManager
        private set
    val isScriptManagerInitialized: Boolean
        get() = ::scriptManager.isInitialized
    lateinit var eventBridge: EventBridge
        private set
    lateinit var scheduler: Scheduler
        private set
    val isSchedulerInitialized: Boolean
        get() = ::scheduler.isInitialized

    override fun onEnable() {
        ltLogger = LTLogger(this)
        configManager = ConfigManager(this)
        configManager.load()
        fileManager = ScriptFileManager(this)
        fileManager.initialize()
        BukkitTypes.register(this)
        scheduler = Scheduler(this)
        scriptManager = ScriptManager(this, fileManager)
        eventBridge = EventBridge(this, scriptManager)
        eventBridge.registerBuiltInEvents()
        getCommand("ltlang")?.let {
            val command = LTLangCommand(this)
            it.setExecutor(command)
            it.tabCompleter = command
        } ?: logger.severe("Command 'ltlang' is missing from plugin.yml")
        if (configManager.getBoolean("settings.load-scripts-on-start", true)) {
            val result = scriptManager.loadAll()
            logger.info("LTLang enabled: ${result.loaded} scripts loaded, ${result.failed} failed.")
        } else {
            logger.info("LTLang enabled: automatic script loading is disabled in config.yml.")
        }
        ProgrammaticEvents.dispatch(this, scriptManager, "on_server_start")
        ProgrammaticEvents.dispatch(this, scriptManager, "on_enable")
    }

    override fun onDisable() {
        if (::scriptManager.isInitialized) {
            ProgrammaticEvents.dispatch(this, scriptManager, "on_server_stop")
            scriptManager.shutdown()
        }
        if (::eventBridge.isInitialized) eventBridge.unregister()
        logger.info("LTLang disabled.")
    }
}
