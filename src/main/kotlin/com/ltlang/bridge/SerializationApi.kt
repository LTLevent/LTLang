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
        r.registerGlobalFunction("jsonHas") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonHas() expects JSON text")
            val key = args.getOrNull(1)?.toString() ?: throw RuntimeError("jsonHas() expects a key")
            val obj = runCatching { JSONObject(text) }.getOrElse { throw RuntimeError("jsonHas() expects a JSON object") }
            obj.has(key) && !obj.isNull(key)
        }
        r.registerGlobalFunction("jsonMerge") { _, args ->
            val baseText = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonMerge() expects a base JSON object")
            val overrideText = args.getOrNull(1)?.toString() ?: throw RuntimeError("jsonMerge() expects an override JSON object")
            val base = runCatching { JSONObject(baseText) }.getOrElse { throw RuntimeError("jsonMerge() expects JSON objects") }
            val override = runCatching { JSONObject(overrideText) }.getOrElse { throw RuntimeError("jsonMerge() expects JSON objects") }
            for (key in override.keys()) base.put(key, override.get(key))
            base.toString()
        }
        r.registerGlobalFunction("yamlToJSON") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("yamlToJSON() expects YAML text")
            toJson(fromYaml(yaml().load(text)))
        }
        r.registerGlobalFunction("jsonToYAML") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonToYAML() expects JSON text")
            yaml().dump(toYamlPlain(fromJson(text)))
        }
        r.registerGlobalFunction("jsonSet") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonSet() expects JSON text")
            val key = args.getOrNull(1)?.toString() ?: throw RuntimeError("jsonSet() expects a key")
            val obj = runCatching { JSONObject(text) }.getOrElse { throw RuntimeError("jsonSet() expects a JSON object") }
            obj.put(key, toJsonElement(args.getOrNull(2)))
            obj.toString()
        }

        r.registerGlobalFunction("jsonRemove") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonRemove() expects JSON text")
            val key = args.getOrNull(1)?.toString() ?: throw RuntimeError("jsonRemove() expects a key")
            val obj = runCatching { JSONObject(text) }.getOrElse { throw RuntimeError("jsonRemove() expects a JSON object") }
            obj.remove(key)
            obj.toString()
        }

        r.registerGlobalFunction("jsonLength") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonLength() expects JSON text")
            val trimmed = text.trim()
            when {
                trimmed.startsWith("[") -> runCatching { JSONArray(trimmed).length().toLong() }
                    .getOrElse { throw RuntimeError("jsonLength() expects a JSON array or object") }
                else -> runCatching { JSONObject(trimmed).length().toLong() }
                    .getOrElse { throw RuntimeError("jsonLength() expects a JSON array or object") }
            }
        }

        r.registerGlobalFunction("jsonArrayGet") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonArrayGet() expects JSON text")
            val index = (args.getOrNull(1) as? Number)?.toInt() ?: throw RuntimeError("jsonArrayGet() expects an index")
            val arr = runCatching { JSONArray(text) }.getOrElse { throw RuntimeError("jsonArrayGet() expects a JSON array") }
            if (index < 0 || index >= arr.length()) null else fromJsonValue(arr.get(index))
        }

        r.registerGlobalFunction("jsonPath") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("jsonPath() expects JSON text")
            val path = args.getOrNull(1)?.toString() ?: throw RuntimeError("jsonPath() expects a dot-separated path")
            jsonPathGet(fromJson(text), path.split("."))
        }

        r.registerGlobalFunction("toCompactJSON") { _, args ->
            toJson(args.getOrNull(0))
        }

        r.registerGlobalFunction("mapToJSON") { _, args ->
            val map = args.getOrNull(0) as? LTMap ?: throw RuntimeError("mapToJSON() expects a map")
            toJson(map)
        }

        r.registerGlobalFunction("arrayToJSON") { _, args ->
            val array = args.getOrNull(0) as? LTArray ?: throw RuntimeError("arrayToJSON() expects an array")
            toJson(array)
        }

        r.registerGlobalFunction("isJSONArray") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: ""
            runCatching { JSONArray(text.trim()); true }.getOrDefault(false)
        }

        r.registerGlobalFunction("isJSONObject") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: ""
            runCatching { JSONObject(text.trim()); true }.getOrDefault(false)
        }
    }

    private fun jsonPathGet(value: Any?, path: List<String>): Any? {
        if (path.isEmpty() || path.first().isEmpty()) return value
        val key = path.first()
        val next = when (value) {
            is LTMap -> value.entries[key]
            is LTArray -> key.toIntOrNull()?.let { value.items.getOrNull(it) }
            else -> null
        }
        return jsonPathGet(next, path.drop(1))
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
