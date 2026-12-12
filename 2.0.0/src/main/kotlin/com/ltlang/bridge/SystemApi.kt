package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTFuture
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import org.bukkit.Bukkit
import org.bukkit.permissions.PermissionAttachment
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.sql.Connection
import java.sql.DriverManager
import java.util.concurrent.ConcurrentHashMap

object SystemApi {

    private val permissionAttachments = ConcurrentHashMap<String, PermissionAttachment>()
    private val dbConnections = ConcurrentHashMap<String, Connection>()

    fun register(plugin: LTLangPlugin) {
        registerNetworkApi(plugin)
        registerDatabaseApi(plugin)
        registerModuleApi(plugin)
        registerSystemApi(plugin)
        registerConfigApi(plugin)
        registerLoggingApi(plugin)
        registerPermissionApi(plugin)
        registerSchedulerApi(plugin)
    }

    private fun r() = LTLangRegistry

    private fun player(value: Any?) = GlobalFunctions.resolvePlayer(value)
        ?: throw RuntimeError("Expected a player")

    
    private fun registerNetworkApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("network_get") { context, a ->
            val url = a.getOrNull(0) as? String ?: throw RuntimeError("network_get() expects a URL")
            val future = LTFuture()
            Bukkit.getScheduler().runTaskAsynchronously(plugin, Runnable {
                try {
                    val result = httpRequest(url, "GET", null, emptyMap())
                    future.complete(result)
                } catch (e: Exception) {
                    future.completeExceptionally(RuntimeError("network_get() failed: ${e.message}"))
                }
            })
            future
        }
        r().registerGlobalFunction("network_post") { _, a ->
            val url = a.getOrNull(0) as? String ?: throw RuntimeError("network_post() expects a URL")
            val body = a.getOrNull(1)?.toString() ?: ""
            val headers = (a.getOrNull(2) as? LTMap)?.entries?.mapKeys { it.key.toString() }?.mapValues { it.value.toString() } ?: emptyMap()
            val future = LTFuture()
            Bukkit.getScheduler().runTaskAsynchronously(plugin, Runnable {
                try {
                    val result = httpRequest(url, "POST", body, headers)
                    future.complete(result)
                } catch (e: Exception) {
                    future.completeExceptionally(RuntimeError("network_post() failed: ${e.message}"))
                }
            })
            future
        }
        r().registerGlobalFunction("network_isReachable") { _, a ->
            val host = a.getOrNull(0) as? String ?: throw RuntimeError("network_isReachable() expects a host")
            runCatching { java.net.InetAddress.getByName(host).isReachable(2000) }.getOrDefault(false)
        }
    }

    private fun httpRequest(urlString: String, method: String, body: String?, headers: Map<String, String>): LTMap {
        val connection = URI(urlString).toURL().openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        for ((key, value) in headers) connection.setRequestProperty(key, value)
        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        val result = LTMap()
        result.entries["status"] = status.toLong()
        result.entries["body"] = text
        return result
    }

    
    private fun registerDatabaseApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("db_connect") { context, a ->
            val id = a.getOrNull(0) as? String ?: throw RuntimeError("db_connect() expects a connection id")
            val fileName = a.getOrNull(1) as? String ?: "$id.db"
            val base = context.scriptDirectory ?: plugin.dataFolder
            val dbFile = File(base, fileName)
            dbFile.parentFile?.mkdirs()
            val conn = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
            dbConnections[id] = conn
            true
        }
        r().registerGlobalFunction("db_execute") { _, a ->
            val id = a.getOrNull(0) as? String ?: throw RuntimeError("db_execute() expects a connection id")
            val sql = a.getOrNull(1) as? String ?: throw RuntimeError("db_execute() expects SQL text")
            val params = (a.getOrNull(2) as? LTArray)?.items ?: emptyList()
            val conn = dbConnections[id] ?: throw RuntimeError("No open database connection '$id'; call db_connect() first")
            conn.prepareStatement(sql).use { stmt ->
                for ((i, p) in params.withIndex()) stmt.setObject(i + 1, p)
                stmt.executeUpdate().toLong()
            }
        }
        r().registerGlobalFunction("db_query") { _, a ->
            val id = a.getOrNull(0) as? String ?: throw RuntimeError("db_query() expects a connection id")
            val sql = a.getOrNull(1) as? String ?: throw RuntimeError("db_query() expects SQL text")
            val params = (a.getOrNull(2) as? LTArray)?.items ?: emptyList()
            val conn = dbConnections[id] ?: throw RuntimeError("No open database connection '$id'; call db_connect() first")
            val rows = mutableListOf<Any?>()
            conn.prepareStatement(sql).use { stmt ->
                for ((i, p) in params.withIndex()) stmt.setObject(i + 1, p)
                stmt.executeQuery().use { rs ->
                    val meta = rs.metaData
                    val columnCount = meta.columnCount
                    while (rs.next()) {
                        val row = LTMap()
                        for (col in 1..columnCount) {
                            row.entries[meta.getColumnLabel(col)] = rs.getObject(col)
                        }
                        rows.add(row)
                    }
                }
            }
            LTArray(rows)
        }
        r().registerGlobalFunction("db_close") { _, a ->
            val id = a.getOrNull(0) as? String ?: throw RuntimeError("db_close() expects a connection id")
            dbConnections.remove(id)?.close()
            null
        }
    }

    
    private fun registerModuleApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("module_load") { _, a ->
            val name = a.getOrNull(0) as? String ?: throw RuntimeError("module_load() expects a script name")
            if (!plugin.isScriptManagerInitialized) throw RuntimeError("Script manager is not ready")
            plugin.scriptManager.load(name)
        }
        r().registerGlobalFunction("module_unload") { _, a ->
            val name = a.getOrNull(0) as? String ?: throw RuntimeError("module_unload() expects a script name")
            if (!plugin.isScriptManagerInitialized) throw RuntimeError("Script manager is not ready")
            plugin.scriptManager.unload(name)
        }
        r().registerGlobalFunction("module_reload") { _, a ->
            val name = a.getOrNull(0) as? String ?: throw RuntimeError("module_reload() expects a script name")
            if (!plugin.isScriptManagerInitialized) throw RuntimeError("Script manager is not ready")
            plugin.scriptManager.reload(name)
        }
        r().registerGlobalFunction("module_list") { _, _ ->
            if (!plugin.isScriptManagerInitialized) return@registerGlobalFunction LTArray()
            LTArray(plugin.scriptManager.loadedNames().map { it as Any? }.toMutableList())
        }
        r().registerGlobalFunction("module_isLoaded") { _, a ->
            val name = a.getOrNull(0) as? String ?: return@registerGlobalFunction false
            if (!plugin.isScriptManagerInitialized) return@registerGlobalFunction false
            plugin.scriptManager.loadedNames().contains(name)
        }
    }

    
    private fun registerSystemApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("system_tps") { _, _ ->
            runCatching { Bukkit.getTPS()[0] }.getOrDefault(20.0)
        }
        r().registerGlobalFunction("system_onlineCount") { _, _ -> Bukkit.getOnlinePlayers().size.toLong() }
        r().registerGlobalFunction("system_maxPlayers") { _, _ -> Bukkit.getMaxPlayers().toLong() }
        r().registerGlobalFunction("system_serverVersion") { _, _ -> Bukkit.getVersion() }
        r().registerGlobalFunction("system_bukkitVersion") { _, _ -> Bukkit.getBukkitVersion() }
        r().registerGlobalFunction("system_freeMemory") { _, _ -> Runtime.getRuntime().freeMemory() }
        r().registerGlobalFunction("system_totalMemory") { _, _ -> Runtime.getRuntime().totalMemory() }
        r().registerGlobalFunction("system_maxMemory") { _, _ -> Runtime.getRuntime().maxMemory() }
        r().registerGlobalFunction("system_availableProcessors") { _, _ -> Runtime.getRuntime().availableProcessors().toLong() }
        r().registerGlobalFunction("system_pluginVersion") { _, _ -> plugin.description.version }
        r().registerGlobalFunction("system_isPrimaryThread") { _, _ -> Bukkit.isPrimaryThread() }
    }

    
    private fun registerConfigApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("config_get") { _, a ->
            val path = a.getOrNull(0) as? String ?: throw RuntimeError("config_get() expects a path")
            val value = plugin.config.get(path)
            convertConfigValue(value)
        }
        r().registerGlobalFunction("config_set") { _, a ->
            val path = a.getOrNull(0) as? String ?: throw RuntimeError("config_set() expects a path")
            plugin.configManager.set(path, a.getOrNull(1))
            null
        }
        r().registerGlobalFunction("config_has") { _, a ->
            val path = a.getOrNull(0) as? String ?: return@registerGlobalFunction false
            plugin.configManager.has(path)
        }
        r().registerGlobalFunction("config_save") { _, _ -> plugin.configManager.save(); null }
        r().registerGlobalFunction("config_reload") { _, _ -> plugin.reloadConfig(); null }
        r().registerGlobalFunction("config_keys") { _, a ->
            val path = a.getOrNull(0) as? String ?: ""
            LTArray(plugin.configManager.keys(path).map { it as Any? }.toMutableList())
        }
    }

    private fun convertConfigValue(value: Any?): Any? = when (value) {
        is org.bukkit.configuration.ConfigurationSection -> {
            val map = LTMap()
            for (key in value.getKeys(false)) map.entries[key] = convertConfigValue(value.get(key))
            map
        }
        is List<*> -> LTArray(value.map { convertConfigValue(it) }.toMutableList())
        else -> value
    }

    
    private fun registerLoggingApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("log_info") { _, a -> plugin.ltLogger.info(a.getOrNull(0)?.toString() ?: ""); null }
        r().registerGlobalFunction("log_warn") { _, a -> plugin.ltLogger.warn(a.getOrNull(0)?.toString() ?: ""); null }
        r().registerGlobalFunction("log_error") { _, a -> plugin.ltLogger.error(a.getOrNull(0)?.toString() ?: ""); null }
        r().registerGlobalFunction("log_debug") { _, a -> plugin.ltLogger.debug(a.getOrNull(0)?.toString() ?: ""); null }
    }

    
    private fun registerPermissionApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("permission_has") { _, a ->
            val p = player(a.getOrNull(0))
            val node = a.getOrNull(1)?.toString() ?: throw RuntimeError("permission_has() expects a permission node")
            p.hasPermission(node)
        }
        r().registerGlobalFunction("permission_grant") { _, a ->
            val p = player(a.getOrNull(0))
            val node = a.getOrNull(1)?.toString() ?: throw RuntimeError("permission_grant() expects a permission node")
            val attachment = permissionAttachments.getOrPut(p.uniqueId.toString()) { p.addAttachment(plugin) }
            attachment.setPermission(node, true)
            null
        }
        r().registerGlobalFunction("permission_revoke") { _, a ->
            val p = player(a.getOrNull(0))
            val node = a.getOrNull(1)?.toString() ?: throw RuntimeError("permission_revoke() expects a permission node")
            val attachment = permissionAttachments.getOrPut(p.uniqueId.toString()) { p.addAttachment(plugin) }
            attachment.unsetPermission(node)
            null
        }
        r().registerGlobalFunction("permission_isOp") { _, a -> player(a.getOrNull(0)).isOp }
        r().registerGlobalFunction("permission_setOp") { _, a ->
            val p = player(a.getOrNull(0))
            GlobalFunctions.runOnMain(plugin) { p.isOp = (a.getOrNull(1) as? Boolean) ?: false }
            null
        }
        r().registerGlobalFunction("permission_clearAttachments") { _, a ->
            val p = player(a.getOrNull(0))
            permissionAttachments.remove(p.uniqueId.toString())?.remove()
            null
        }
    }

    
    private fun registerSchedulerApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("scheduler_runAt") { context, a ->
            val callback = a.getOrNull(0) as? String ?: throw RuntimeError("scheduler_runAt() expects a function name")
            val delayTicks = (a.getOrNull(1) as? Number)?.toLong() ?: 0L
            val script = context.script ?: throw RuntimeError("scheduler_runAt() requires a running script context")
            plugin.scheduler.runOnce(script, context, callback, delayTicks).id
        }
        r().registerGlobalFunction("scheduler_cancelAll") { context, _ ->
            val script = context.script ?: throw RuntimeError("scheduler_cancelAll() requires a running script context")
            plugin.scheduler.cancelAllForScript(script.name)
            null
        }
        r().registerGlobalFunction("scheduler_listTasks") { context, _ ->
            val script = context.script ?: throw RuntimeError("scheduler_listTasks() requires a running script context")
            LTArray(plugin.scheduler.listTasks(script.name).map { task ->
                val info = LTMap()
                info.entries["id"] = task.id
                info.entries["callback"] = task.callbackName
                info.entries["status"] = task.status.name
                info.entries["kind"] = task.kind.name
                info as Any?
            }.toMutableList())
        }
    }
}
