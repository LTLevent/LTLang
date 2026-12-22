package com.ltlang.velocity

import com.google.inject.Inject
import com.ltlang.api.LTLangHost
import com.ltlang.bridge.GlobalNamespaces
import com.ltlang.file.ScriptFileManager
import com.ltlang.runtime.Scope
import com.ltlang.runtime.ScriptManager
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent
import com.velocitypowered.api.plugin.annotation.DataDirectory
import com.velocitypowered.api.proxy.ProxyServer
import org.slf4j.Logger
import java.io.File
import java.nio.file.Path

class LTLangVelocityPlugin @Inject constructor(
    private val proxy: ProxyServer,
    private val slf4jLogger: Logger,
    @DataDirectory private val dataDirectory: Path
) : LTLangHost {

    override val rootFolder: File = dataDirectory.toFile()
    override lateinit var configManager: VelocityConfigManager
        private set
    override lateinit var ltLogger: VelocityLTLogger
        private set
    override lateinit var scriptManager: ScriptManager
        private set
    override val isScriptManagerInitialized: Boolean
        get() = ::scriptManager.isInitialized
    private lateinit var fileManager: ScriptFileManager
    private lateinit var scheduler: VelocityScheduler
    override val isSchedulerInitialized: Boolean
        get() = ::scheduler.isInitialized

    override fun cancelAllScheduledTasksFor(scriptName: String) {
        if (isSchedulerInitialized) scheduler.cancelAllForScript(scriptName)
    }

    override fun installGlobalNamespaces(scope: Scope) {
        GlobalNamespaces.installPlatformless(scope)
    }

    @Subscribe
    fun onProxyInitialize(event: ProxyInitializeEvent) {
        rootFolder.mkdirs()
        configManager = VelocityConfigManager(rootFolder)
        configManager.load()
        ltLogger = VelocityLTLogger(slf4jLogger, rootFolder) { configManager.getBoolean("debug", false) }
        fileManager = ScriptFileManager(this)
        fileManager.initialize()
        VelocityTypes.register(proxy)
        scheduler = VelocityScheduler(proxy, this) { scriptName, callback, result ->
            onTaskFinished(scriptName, callback, result)
        }
        scriptManager = ScriptManager(this, fileManager)
        proxy.eventManager.register(this, VelocityEventBridge(proxy, scriptManager, ltLogger))
        if (configManager.getBoolean("settings.load-scripts-on-start", true)) {
            val result = scriptManager.loadAll()
            ltLogger.info("LTLang enabled: ${result.loaded} scripts loaded, ${result.failed} failed.")
        } else {
            ltLogger.info("LTLang enabled: automatic script loading is disabled in config.properties.")
        }
    }

    @Subscribe
    fun onProxyShutdown(event: ProxyShutdownEvent) {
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
