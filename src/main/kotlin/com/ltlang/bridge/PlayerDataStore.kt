package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.Yaml
import java.io.File
import java.util.UUID

/**
 * Persists per-player variable maps (set via setPlayerVar/savePlayerVars) to
 * disk as one YAML file per player, under <dataFolder>/playerdata/.
 */
object PlayerDataStore {

    private fun folder(plugin: LTLangPlugin): File =
        File(plugin.dataFolder, "playerdata").apply { mkdirs() }

    private fun yaml(): Yaml {
        val options = DumperOptions().apply { defaultFlowStyle = DumperOptions.FlowStyle.BLOCK }
        return Yaml(options)
    }

    fun save(plugin: LTLangPlugin, uuid: UUID, vars: Map<String, Any?>) {
        val file = File(folder(plugin), "$uuid.yml")
        val plain = vars.mapValues { toPlain(it.value) }
        runCatching { file.writeText(yaml().dump(plain), Charsets.UTF_8) }
            .onFailure { plugin.ltLogger.error("Could not save player data for $uuid: ${it.message}", it) }
    }

    fun load(plugin: LTLangPlugin, uuid: UUID): LinkedHashMap<String, Any?> {
        val file = File(folder(plugin), "$uuid.yml")
        if (!file.exists()) return LinkedHashMap()
        return runCatching {
            @Suppress("UNCHECKED_CAST")
            val raw = yaml().load<Map<String, Any?>>(file.readText(Charsets.UTF_8)) ?: emptyMap()
            val result = LinkedHashMap<String, Any?>()
            for ((k, v) in raw) result[k] = fromPlain(v)
            result
        }.getOrElse {
            plugin.ltLogger.error("Could not load player data for $uuid: ${it.message}", it)
            LinkedHashMap()
        }
    }

    private fun toPlain(value: Any?): Any? = when (value) {
        is LTArray -> value.items.map { toPlain(it) }
        is LTMap -> value.entries.entries.associate { it.key.toString() to toPlain(it.value) }
        else -> value
    }

    @Suppress("UNCHECKED_CAST")
    private fun fromPlain(value: Any?): Any? = when (value) {
        is List<*> -> LTArray(value.map { fromPlain(it) }.toMutableList())
        is Map<*, *> -> LTMap((value as Map<Any?, Any?>).entries.associateTo(linkedMapOf()) { it.key to fromPlain(it.value) })
        is Int -> value.toLong()
        else -> value
    }
}
