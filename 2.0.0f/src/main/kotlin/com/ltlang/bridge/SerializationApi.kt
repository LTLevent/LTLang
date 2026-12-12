package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import org.json.JSONArray
import org.json.JSONObject
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.Yaml

object SerializationApi {

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("parseJSON") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("parseJSON() expects a string")
            fromJson(text)
        }
        r.registerGlobalFunction("toJSON") { _, args -> toJson(args.getOrNull(0)) }

        r.registerGlobalFunction("parseYAML") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("parseYAML() expects a string")
            fromYaml(yaml().load(text))
        }
        r.registerGlobalFunction("toYAML") { _, args -> yaml().dump(toYamlPlain(args.getOrNull(0))) }
        r.registerGlobalFunction("isValidJSON") { _, args -> runCatching { org.json.JSONTokener(args.getOrNull(0)?.toString() ?: "").nextValue(); true }.getOrDefault(false) }
        r.registerGlobalFunction("isValidYAML") { _, args -> runCatching { yaml().load<Any?>(args.getOrNull(0)?.toString() ?: ""); true }.getOrDefault(false) }
        r.registerGlobalFunction("toPrettyJSON") { _, args ->
            val value = toJsonElement(args.getOrNull(0))
            when (value) { is JSONObject -> value.toString(2); is JSONArray -> value.toString(2); else -> value.toString() }
        }
        r.registerGlobalFunction("jsonKeys") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonKeys() expects JSON text")
            val obj = runCatching { JSONObject(text) }.getOrElse { throw RuntimeError("jsonKeys() expects a JSON object") }
            LTArray(obj.keys().asSequence().map { it as Any? }.toMutableList())
        }
        r.registerGlobalFunction("jsonGet") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonGet() expects JSON text")
            val key = args.getOrNull(1)?.toString() ?: throw RuntimeError("jsonGet() expects a key")
            val obj = runCatching { JSONObject(text) }.getOrElse { throw RuntimeError("jsonGet() expects a JSON object") }
            if (!obj.has(key) || obj.isNull(key)) null else fromJsonValue(obj.get(key))
        }
    }

    private fun yaml(): Yaml {
        val options = DumperOptions().apply { defaultFlowStyle = DumperOptions.FlowStyle.BLOCK }
        return Yaml(options)
    }

    private fun toJson(value: Any?): String = toJsonElement(value).toString()

    private fun toJsonElement(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is LTMap -> JSONObject().apply { for ((k, v) in value.entries) put(k.toString(), toJsonElement(v)) }
        is LTArray -> JSONArray().apply { for (item in value.items) put(toJsonElement(item)) }
        is Long, is Double, is Boolean, is String -> value
        else -> value.toString()
    }

    private fun fromJson(text: String): Any? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return try {
            when {
                trimmed.startsWith("{") -> fromJsonObject(JSONObject(trimmed))
                trimmed.startsWith("[") -> fromJsonArray(JSONArray(trimmed))
                else -> trimmed
            }
        } catch (e: Exception) {
            throw RuntimeError("parseJSON() could not parse input: ${e.message}")
        }
    }

    private fun fromJsonObject(obj: JSONObject): LTMap {
        val map = LTMap()
        for (key in obj.keys()) map.entries[key] = fromJsonValue(obj.get(key))
        return map
    }

    private fun fromJsonArray(arr: JSONArray): LTArray {
        val list = mutableListOf<Any?>()
        for (i in 0 until arr.length()) list.add(fromJsonValue(arr.get(i)))
        return LTArray(list)
    }

    private fun fromJsonValue(value: Any?): Any? = when (value) {
        JSONObject.NULL, null -> null
        is JSONObject -> fromJsonObject(value)
        is JSONArray -> fromJsonArray(value)
        is Int -> value.toLong()
        else -> value
    }

    @Suppress("UNCHECKED_CAST")
    private fun fromYaml(value: Any?): Any? = when (value) {
        is List<*> -> LTArray(value.map { fromYaml(it) }.toMutableList())
        is Map<*, *> -> LTMap((value as Map<Any?, Any?>).entries.associateTo(linkedMapOf()) { it.key to fromYaml(it.value) })
        is Int -> value.toLong()
        else -> value
    }

    private fun toYamlPlain(value: Any?): Any? = when (value) {
        is LTMap -> value.entries.entries.associate { it.key.toString() to toYamlPlain(it.value) }
        is LTArray -> value.items.map { toYamlPlain(it) }
        else -> value
    }
}
