package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File

object ConfigApi {

    private class ConfigHandle(var file: File? = null, var yaml: YamlConfiguration = YamlConfiguration())

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("config") { _, _ -> WrappedObject("config", ConfigHandle()) }

        val type = TypeHandler("config")
            .method("load") { _, instance, args ->
                val handle = instance as ConfigHandle
                val path = args.getOrNull(0)?.toString() ?: "config.yml"
                val file = resolveFile(plugin, path)
                handle.file = file
                handle.yaml = if (file.exists()) YamlConfiguration.loadConfiguration(file) else YamlConfiguration()
                null
            }
            .method("save") { _, instance, args ->
                val handle = instance as ConfigHandle
                val path = args.getOrNull(0)?.toString()
                val file = if (path != null) resolveFile(plugin, path) else handle.file
                    ?: throw RuntimeError("config.save() needs a file path; call config.load(file) first or pass one")
                file.parentFile?.mkdirs()
                handle.yaml.save(file)
                null
            }
            .method("reload") { _, instance, args ->
                val handle = instance as ConfigHandle
                val path = args.getOrNull(0)?.toString()
                val file = if (path != null) resolveFile(plugin, path) else handle.file
                    ?: throw RuntimeError("config.reload() needs a file path; call config.load(file) first or pass one")
                handle.file = file
                handle.yaml = if (file.exists()) YamlConfiguration.loadConfiguration(file) else YamlConfiguration()
                null
            }
            .method("get") { _, instance, args ->
                val handle = instance as ConfigHandle
                val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("config.get() expects a key")
                fromYaml(handle.yaml.get(key))
            }
            .method("set") { _, instance, args ->
                val handle = instance as ConfigHandle
                val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("config.set() expects a key")
                handle.yaml.set(key, toYaml(args.getOrNull(1)))
                null
            }
            .method("has") { _, instance, args ->
                val handle = instance as ConfigHandle
                handle.yaml.contains(args.getOrNull(0)?.toString() ?: "")
            }
            .method("remove") { _, instance, args ->
                val handle = instance as ConfigHandle
                handle.yaml.set(args.getOrNull(0)?.toString() ?: "", null)
                null
            }
            .method("getKeys") { _, instance, args ->
                val handle = instance as ConfigHandle
                val deep = (args.getOrNull(0) as? Boolean) ?: false
                LTArray(handle.yaml.getKeys(deep).toMutableList<Any?>())
            }
            .method("getString") { _, instance, args ->
                val handle = instance as ConfigHandle
                handle.yaml.getString(args.getOrNull(0)?.toString() ?: throw RuntimeError("config.getString() expects a path"), args.getOrNull(1)?.toString())
            }
            .method("getInt") { _, instance, args ->
                val handle = instance as ConfigHandle
                handle.yaml.getInt(args.getOrNull(0)?.toString() ?: throw RuntimeError("config.getInt() expects a path"), (args.getOrNull(1) as? Number)?.toInt() ?: 0).toLong()
            }
            .method("getBoolean") { _, instance, args ->
                val handle = instance as ConfigHandle
                handle.yaml.getBoolean(args.getOrNull(0)?.toString() ?: throw RuntimeError("config.getBoolean() expects a path"), (args.getOrNull(1) as? Boolean) ?: false)
            }
            .method("getDouble") { _, instance, args ->
                val handle = instance as ConfigHandle
                handle.yaml.getDouble(args.getOrNull(0)?.toString() ?: throw RuntimeError("config.getDouble() expects a path"), (args.getOrNull(1) as? Number)?.toDouble() ?: 0.0)
            }
            .method("getStringList") { _, instance, args ->
                val handle = instance as ConfigHandle
                LTArray(handle.yaml.getStringList(args.getOrNull(0)?.toString() ?: throw RuntimeError("config.getStringList() expects a path")).map { it as Any? }.toMutableList())
            }
            .method("getLong") { _, instance, args ->
                val handle = instance as ConfigHandle
                handle.yaml.getLong(args.getOrNull(0)?.toString() ?: throw RuntimeError("config.getLong() expects a path"), (args.getOrNull(1) as? Number)?.toLong() ?: 0L)
            }
            .method("isSet") { _, instance, args ->
                val handle = instance as ConfigHandle
                handle.yaml.isSet(args.getOrNull(0)?.toString() ?: throw RuntimeError("config.isSet() expects a path"))
            }
            .method("getSection") { _, instance, args ->
                val handle = instance as ConfigHandle
                val path = args.getOrNull(0)?.toString() ?: throw RuntimeError("config.getSection() expects a path")
                fromYaml(handle.yaml.getConfigurationSection(path))
            }
            .method("isConfigurationSection") { _, instance, args ->
                val handle = instance as ConfigHandle
                handle.yaml.isConfigurationSection(args.getOrNull(0)?.toString() ?: throw RuntimeError("config.isConfigurationSection() expects a path"))
            }
            .method("exists") { _, instance, _ ->
                (instance as ConfigHandle).file?.exists() ?: false
            }
            .method("getFileName") { _, instance, _ ->
                (instance as ConfigHandle).file?.name
            }
        r.registerType(type)
    }

    private fun resolveFile(plugin: LTLangPlugin, path: String): File {
        val root = plugin.dataFolder.canonicalFile
        val target = File(root, path).canonicalFile
        if (target.path != root.path && !target.path.startsWith(root.path + File.separator)) {
            throw RuntimeError("Config path '$path' is outside the plugin data directory")
        }
        return target
    }

    @Suppress("UNCHECKED_CAST")
    private fun fromYaml(value: Any?): Any? = when (value) {
        null -> null
        is org.bukkit.configuration.ConfigurationSection -> {
            val map = LTMap()
            for (key in value.getKeys(false)) map.entries[key] = fromYaml(value.get(key))
            map
        }
        is List<*> -> LTArray(value.map { fromYaml(it) }.toMutableList())
        is Int -> value.toLong()
        else -> value
    }

    private fun toYaml(value: Any?): Any? = when (value) {
        is LTMap -> value.entries.entries.associate { it.key.toString() to toYaml(it.value) }
        is LTArray -> value.items.map { toYaml(it) }
        else -> value
    }

    fun namespaceValue(): WrappedObject = WrappedObject("config", ConfigHandle())
}
