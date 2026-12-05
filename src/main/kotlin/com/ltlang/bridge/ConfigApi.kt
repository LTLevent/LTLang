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

/**
 * Implements the ConfigurationAPI family: config.load(file), config.get(key),
 * config.set(key, value), etc., backed by a YAML file under the plugin's
 * data folder.
 */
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
        r.registerType(type)
    }

    private fun resolveFile(plugin: LTLangPlugin, path: String): File =
        if (File(path).isAbsolute) File(path) else File(plugin.dataFolder, path)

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

    /** The "Config" namespace object injected into every script's global scope. */
    fun namespaceValue(): WrappedObject = WrappedObject("config", ConfigHandle())
}
