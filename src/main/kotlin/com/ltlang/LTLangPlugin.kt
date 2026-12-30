package com.ltlang

import com.ltlang.api.LTLangHost
import com.ltlang.api.LTLangRegistry
import com.ltlang.bridge.BukkitTypes
import com.ltlang.bridge.EventBridge
import com.ltlang.bridge.GlobalNamespaces
import com.ltlang.bridge.VillagerDispatchApi
import com.ltlang.bridge.ProgrammaticEvents
import com.ltlang.runtime.Scope
import com.ltlang.command.LTLangCommand
import com.ltlang.config.ConfigManager
import com.ltlang.file.ScriptFileManager
import com.ltlang.logging.LTLogger
import com.ltlang.runtime.Scheduler
import com.ltlang.runtime.ScriptManager
import org.bukkit.plugin.java.JavaPlugin
import java.io.File

class LTLangPlugin : JavaPlugin(), LTLangHost {
    override val rootFolder get() = dataFolder
    override lateinit var ltLogger: LTLogger
        private set
    override lateinit var configManager: ConfigManager
        private set
    lateinit var fileManager: ScriptFileManager
        private set
    override lateinit var scriptManager: ScriptManager
        private set
    override val isScriptManagerInitialized: Boolean
        get() = ::scriptManager.isInitialized
    lateinit var eventBridge: EventBridge
        private set
    lateinit var scheduler: Scheduler
        private set
    override val isSchedulerInitialized: Boolean
        get() = ::scheduler.isInitialized

    override fun cancelAllScheduledTasksFor(scriptName: String) {
        if (isSchedulerInitialized) scheduler.cancelAllForScript(scriptName)
        com.ltlang.bridge.EditEngine.cancelForScript(scriptName)
    }

    override fun installGlobalNamespaces(scope: Scope) {
        GlobalNamespaces.installInto(scope)
    }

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
        VillagerDispatchApi.shutdown()
        com.ltlang.bridge.EditEngine.shutdown()
        if (::eventBridge.isInitialized) eventBridge.unregister()
        logger.info("LTLang disabled.")
    }
}
