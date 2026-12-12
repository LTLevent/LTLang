package com.ltlang.bridge

import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.LTSet
import com.ltlang.runtime.LTTuple
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.stringify
import com.ltlang.runtime.truthy
import java.io.File
import java.util.UUID
import java.util.regex.Pattern
import kotlin.math.*

object StandardLibrary {

    fun register() {
        registerMathApi()
        registerCollectionApi()
        registerTypeApi()
        registerStringApi()
        registerUtilityApi()
        registerFileApi()
        registerRegexApi()
        registerExtendedApi()
    }

    private fun num(v: Any?): Double = when (v) {
        is Number -> v.toDouble()
        else -> throw RuntimeError("Expected a number, got ${v?.javaClass?.simpleName ?: "null"}")
    }

    private fun longOf(v: Any?): Long = when (v) {
        is Number -> v.toLong()
        else -> throw RuntimeError("Expected an integer, got ${v?.javaClass?.simpleName ?: "null"}")
    }

    private fun wrapNum(d: Double): Any = if (d == floor(d) && !d.isInfinite() && abs(d) < 1e15) d.toLong() else d

    private fun arr(v: Any?): LTArray = v as? LTArray ?: throw RuntimeError("Expected an array")

    private fun registerMathApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("math_abs") { _, a -> wrapNum(abs(num(a.getOrNull(0)))) }
        r.registerGlobalFunction("math_ceil") { _, a -> wrapNum(ceil(num(a.getOrNull(0)))) }
        r.registerGlobalFunction("math_floor") { _, a -> wrapNum(floor(num(a.getOrNull(0)))) }
        r.registerGlobalFunction("math_round") { _, a -> wrapNum(Math.round(num(a.getOrNull(0))).toDouble()) }
        r.registerGlobalFunction("math_trunc") { _, a -> wrapNum(num(a.getOrNull(0)).toLong().toDouble()) }
        r.registerGlobalFunction("math_sqrt") { _, a -> sqrt(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_cbrt") { _, a -> cbrt(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_pow") { _, a -> num(a.getOrNull(0)).pow(num(a.getOrNull(1))) }
        r.registerGlobalFunction("math_exp") { _, a -> exp(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_log") { _, a -> ln(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_log2") { _, a -> ln(num(a.getOrNull(0))) / ln(2.0) }
        r.registerGlobalFunction("math_log10") { _, a -> log10(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_sin") { _, a -> sin(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_cos") { _, a -> cos(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_tan") { _, a -> tan(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_asin") { _, a -> asin(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_acos") { _, a -> acos(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_atan") { _, a -> atan(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_atan2") { _, a -> atan2(num(a.getOrNull(0)), num(a.getOrNull(1))) }
        r.registerGlobalFunction("math_hypot") { _, a -> hypot(num(a.getOrNull(0)), num(a.getOrNull(1))) }
        r.registerGlobalFunction("math_min") { _, a -> wrapNum(a.minOf { num(it) }) }
        r.registerGlobalFunction("math_max") { _, a -> wrapNum(a.maxOf { num(it) }) }
        r.registerGlobalFunction("math_clamp") { _, a ->
            wrapNum(num(a.getOrNull(0)).coerceIn(num(a.getOrNull(1)), num(a.getOrNull(2))))
        }
        r.registerGlobalFunction("math_sign") { _, a -> wrapNum(sign(num(a.getOrNull(0)))) }
        r.registerGlobalFunction("math_lerp") { _, a ->
            val t = num(a.getOrNull(2))
            num(a.getOrNull(0)) + (num(a.getOrNull(1)) - num(a.getOrNull(0))) * t
        }
        r.registerGlobalFunction("math_toRadians") { _, a -> Math.toRadians(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_toDegrees") { _, a -> Math.toDegrees(num(a.getOrNull(0))) }
        r.registerGlobalFunction("math_isNaN") { _, a -> num(a.getOrNull(0)).isNaN() }
        r.registerGlobalFunction("math_isInfinite") { _, a -> num(a.getOrNull(0)).isInfinite() }
        r.registerGlobalFunction("math_pi") { _, _ -> Math.PI }
        r.registerGlobalFunction("math_e") { _, _ -> Math.E }
        r.registerGlobalFunction("math_randomInt") { _, a ->
            val lo = longOf(a.getOrNull(0)); val hi = longOf(a.getOrNull(1))
            (lo..hi).random()
        }
        r.registerGlobalFunction("math_randomFloat") { _, a ->
            val lo = a.getOrNull(0)?.let { num(it) } ?: 0.0
            val hi = a.getOrNull(1)?.let { num(it) } ?: 1.0
            lo + Math.random() * (hi - lo)
        }
    }

    private fun registerCollectionApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("collection_map") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            LTArray(array.items.map { callOne(context, fn, listOf(it)) }.toMutableList())
        }
        r.registerGlobalFunction("collection_filter") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            LTArray(array.items.filter { truthy(callOne(context, fn, listOf(it))) }.toMutableList())
        }
        r.registerGlobalFunction("collection_reduce") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            var acc = a.getOrNull(2)
            var items = array.items
            var startIdx = 0
            if (acc == null && items.isNotEmpty()) { acc = items[0]; startIdx = 1 }
            for (i in startIdx until items.size) acc = callOne(context, fn, listOf(acc, items[i]))
            acc
        }
        r.registerGlobalFunction("collection_forEach") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            for (item in array.items) callOne(context, fn, listOf(item))
            null
        }
        r.registerGlobalFunction("collection_find") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            array.items.firstOrNull { truthy(callOne(context, fn, listOf(it))) }
        }
        r.registerGlobalFunction("collection_findIndex") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            array.items.indexOfFirst { truthy(callOne(context, fn, listOf(it))) }.toLong()
        }
        r.registerGlobalFunction("collection_any") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            array.items.any { truthy(callOne(context, fn, listOf(it))) }
        }
        r.registerGlobalFunction("collection_all") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            array.items.all { truthy(callOne(context, fn, listOf(it))) }
        }
        r.registerGlobalFunction("collection_sort") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            val sorted = if (fn == null) {
                array.items.sortedWith(compareBy { num(it) })
            } else {
                array.items.sortedWith { x, y -> num(callOne(context, fn, listOf(x, y))).toInt() }
            }
            LTArray(sorted.toMutableList())
        }
        r.registerGlobalFunction("collection_reverse") { _, a -> LTArray(arr(a.getOrNull(0)).items.reversed().toMutableList()) }
        r.registerGlobalFunction("collection_flatten") { _, a ->
            val result = mutableListOf<Any?>()
            for (item in arr(a.getOrNull(0)).items) {
                if (item is LTArray) result.addAll(item.items) else result.add(item)
            }
            LTArray(result)
        }
        r.registerGlobalFunction("collection_distinct") { _, a -> LTArray(arr(a.getOrNull(0)).items.distinct().toMutableList()) }
        r.registerGlobalFunction("collection_slice") { _, a ->
            val items = arr(a.getOrNull(0)).items
            val start = a.getOrNull(1)?.let { longOf(it).toInt() } ?: 0
            val end = a.getOrNull(2)?.let { longOf(it).toInt() } ?: items.size
            LTArray(items.subList(start.coerceIn(0, items.size), end.coerceIn(0, items.size)).toMutableList())
        }
        r.registerGlobalFunction("collection_concat") { _, a ->
            val result = mutableListOf<Any?>()
            for (v in a) result.addAll(arr(v).items)
            LTArray(result)
        }
        r.registerGlobalFunction("collection_sum") { _, a -> wrapNum(arr(a.getOrNull(0)).items.sumOf { num(it) }) }
        r.registerGlobalFunction("collection_min") { _, a -> wrapNum(arr(a.getOrNull(0)).items.minOf { num(it) }) }
        r.registerGlobalFunction("collection_max") { _, a -> wrapNum(arr(a.getOrNull(0)).items.maxOf { num(it) }) }
        r.registerGlobalFunction("collection_average") { _, a ->
            val items = arr(a.getOrNull(0)).items
            if (items.isEmpty()) 0.0 else items.sumOf { num(it) } / items.size
        }
        r.registerGlobalFunction("collection_toSet") { _, a -> LTSet(LinkedHashSet(arr(a.getOrNull(0)).items)) }
        r.registerGlobalFunction("collection_toTuple") { _, a -> LTTuple(arr(a.getOrNull(0)).items.toList()) }
        r.registerGlobalFunction("collection_zip") { _, a ->
            val x = arr(a.getOrNull(0)).items
            val y = arr(a.getOrNull(1)).items
            LTArray(x.indices.take(minOf(x.size, y.size)).map { LTTuple(listOf(x[it], y[it])) as Any? }.toMutableList())
        }
    }

    private fun callOne(context: com.ltlang.runtime.ExecutionContext, fn: Any?, args: List<Any?>): Any? {
        return context.callValue(fn, args)
    }

    private fun registerTypeApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("type_isNumber") { _, a -> a.getOrNull(0) is Number }
        r.registerGlobalFunction("type_isString") { _, a -> a.getOrNull(0) is String }
        r.registerGlobalFunction("type_isBoolean") { _, a -> a.getOrNull(0) is Boolean }
        r.registerGlobalFunction("type_isArray") { _, a -> a.getOrNull(0) is LTArray }
        r.registerGlobalFunction("type_isMap") { _, a -> a.getOrNull(0) is LTMap }
        r.registerGlobalFunction("type_isSet") { _, a -> a.getOrNull(0) is LTSet }
        r.registerGlobalFunction("type_isTuple") { _, a -> a.getOrNull(0) is LTTuple }
        r.registerGlobalFunction("type_isNull") { _, a -> a.getOrNull(0) == null }
        r.registerGlobalFunction("type_isFunction") { _, a ->
            val v = a.getOrNull(0)
            v is com.ltlang.runtime.LTLambda || v is com.ltlang.runtime.BoundMethod || v is String
        }
        r.registerGlobalFunction("type_cast") { _, a ->
            val value = a.getOrNull(0)
            when (a.getOrNull(1) as? String) {
                "int" -> longOf(value)
                "float" -> num(value)
                "string" -> stringify(value)
                "bool" -> truthy(value)
                else -> throw RuntimeError("Unknown type cast target")
            }
        }
    }

    private fun registerStringApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("string_format") { _, a ->
            val template = a.getOrNull(0) as? String ?: ""
            var result = template
            for (i in 1 until a.size) result = result.replaceFirst("{}", stringify(a[i]))
            result
        }
        r.registerGlobalFunction("string_repeat") { _, a -> (a.getOrNull(0) as String).repeat(longOf(a.getOrNull(1)).toInt()) }
        r.registerGlobalFunction("string_padStart") { _, a ->
            (a.getOrNull(0) as String).padStart(longOf(a.getOrNull(1)).toInt(), (a.getOrNull(2) as? String)?.firstOrNull() ?: ' ')
        }
        r.registerGlobalFunction("string_padEnd") { _, a ->
            (a.getOrNull(0) as String).padEnd(longOf(a.getOrNull(1)).toInt(), (a.getOrNull(2) as? String)?.firstOrNull() ?: ' ')
        }
        r.registerGlobalFunction("string_reverse") { _, a -> (a.getOrNull(0) as String).reversed() }
        r.registerGlobalFunction("string_capitalize") { _, a ->
            (a.getOrNull(0) as String).replaceFirstChar { it.uppercase() }
        }
        r.registerGlobalFunction("string_toCharArray") { _, a ->
            LTArray((a.getOrNull(0) as String).map { it.toString() as Any? }.toMutableList())
        }
        r.registerGlobalFunction("string_charAt") { _, a ->
            (a.getOrNull(0) as String).getOrNull(longOf(a.getOrNull(1)).toInt())?.toString()
        }
        r.registerGlobalFunction("string_indexOf") { _, a ->
            (a.getOrNull(0) as String).indexOf(a.getOrNull(1) as String).toLong()
        }
        r.registerGlobalFunction("string_lastIndexOf") { _, a ->
            (a.getOrNull(0) as String).lastIndexOf(a.getOrNull(1) as String).toLong()
        }
        r.registerGlobalFunction("string_isBlank") { _, a -> (a.getOrNull(0) as String).isBlank() }
        r.registerGlobalFunction("string_isEmpty") { _, a -> (a.getOrNull(0) as String).isEmpty() }
        r.registerGlobalFunction("string_isNumeric") { _, a -> (a.getOrNull(0) as String).toDoubleOrNull() != null }
        r.registerGlobalFunction("string_join") { _, a ->
            val sep = a.getOrNull(1) as? String ?: ""
            arr(a.getOrNull(0)).items.joinToString(sep) { stringify(it) }
        }
        r.registerGlobalFunction("string_lines") { _, a ->
            LTArray((a.getOrNull(0) as String).lines().toMutableList<Any?>())
        }
    }

    private fun registerUtilityApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("util_uuid") { _, _ -> UUID.randomUUID().toString() }
        r.registerGlobalFunction("util_timestamp") { _, _ -> System.currentTimeMillis() }
        r.registerGlobalFunction("util_nanoTime") { _, _ -> System.nanoTime() }
        r.registerGlobalFunction("util_sleep") { _, a ->
            try { Thread.sleep(longOf(a.getOrNull(0))) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
            null
        }
        r.registerGlobalFunction("util_jsonEncode") { _, a -> jsonEncode(a.getOrNull(0)) }
        r.registerGlobalFunction("util_jsonDecode") { _, a -> jsonDecode(a.getOrNull(0) as String) }
        r.registerGlobalFunction("util_deepCopy") { _, a -> deepCopy(a.getOrNull(0)) }
        r.registerGlobalFunction("util_hashCode") { _, a -> a.getOrNull(0).hashCode().toLong() }
        r.registerGlobalFunction("util_identityEquals") { _, a -> a.getOrNull(0) === a.getOrNull(1) }
    }

    private fun deepCopy(value: Any?): Any? = when (value) {
        is LTArray -> LTArray(value.items.map { deepCopy(it) }.toMutableList())
        is LTMap -> LTMap(LinkedHashMap(value.entries.mapValues { deepCopy(it.value) }))
        is LTSet -> LTSet(LinkedHashSet(value.items.map { deepCopy(it) }))
        is LTTuple -> LTTuple(value.items.map { deepCopy(it) })
        else -> value
    }

    private fun jsonEncode(value: Any?): String = when (value) {
        null -> "null"
        is Boolean -> value.toString()
        is Number -> stringify(value)
        is String -> "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
        is LTArray -> "[" + value.items.joinToString(",") { jsonEncode(it) } + "]"
        is LTTuple -> "[" + value.items.joinToString(",") { jsonEncode(it) } + "]"
        is LTSet -> "[" + value.items.joinToString(",") { jsonEncode(it) } + "]"
        is LTMap -> "{" + value.entries.entries.joinToString(",") { "${jsonEncode(stringify(it.key))}:${jsonEncode(it.value)}" } + "}"
        else -> "\"" + stringify(value) + "\""
    }

    private fun jsonDecode(text: String): Any? {
        val parser = MiniJsonParser(text)
        return parser.parseValue()
    }

    private class MiniJsonParser(private val text: String) {
        private var pos = 0

        private fun skipWs() { while (pos < text.length && text[pos].isWhitespace()) pos++ }

        fun parseValue(): Any? {
            skipWs()
            if (pos >= text.length) throw RuntimeError("Unexpected end of JSON")
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> parseNumber()
            }
        }

        private fun expect(literal: String) {
            if (!text.startsWith(literal, pos)) throw RuntimeError("Invalid JSON literal at position $pos")
            pos += literal.length
        }

        private fun parseObject(): LTMap {
            val map = LTMap()
            pos++
            skipWs()
            if (pos < text.length && text[pos] == '}') { pos++; return map }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                if (text[pos] != ':') throw RuntimeError("Expected ':' in JSON object")
                pos++
                val value = parseValue()
                map.entries[key] = value
                skipWs()
                if (pos < text.length && text[pos] == ',') { pos++; continue }
                if (pos < text.length && text[pos] == '}') { pos++; break }
                throw RuntimeError("Expected ',' or '}' in JSON object")
            }
            return map
        }

        private fun parseArray(): LTArray {
            val items = mutableListOf<Any?>()
            pos++
            skipWs()
            if (pos < text.length && text[pos] == ']') { pos++; return LTArray(items) }
            while (true) {
                items.add(parseValue())
                skipWs()
                if (pos < text.length && text[pos] == ',') { pos++; continue }
                if (pos < text.length && text[pos] == ']') { pos++; break }
                throw RuntimeError("Expected ',' or ']' in JSON array")
            }
            return LTArray(items)
        }

        private fun parseString(): String {
            if (text[pos] != '"') throw RuntimeError("Expected '\"' in JSON string")
            pos++
            val sb = StringBuilder()
            while (pos < text.length && text[pos] != '"') {
                if (text[pos] == '\\' && pos + 1 < text.length) {
                    pos++
                    when (text[pos]) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'r' -> sb.append('\r')
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'u' -> {
                            val hex = text.substring(pos + 1, pos + 5)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(text[pos])
                    }
                    pos++
                } else {
                    sb.append(text[pos])
                    pos++
                }
            }
            pos++
            return sb.toString()
        }

        private fun parseNumber(): Any {
            val start = pos
            while (pos < text.length && (text[pos].isDigit() || text[pos] in "-+.eE")) pos++
            val raw = text.substring(start, pos)
            return if (raw.contains('.') || raw.contains('e') || raw.contains('E')) raw.toDouble()
            else raw.toLongOrNull() ?: raw.toDouble()
        }
    }

    private fun registerFileApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("file_read") { context, a ->
            val file = resolveScriptFile(context, a.getOrNull(0) as String)
            if (!file.exists()) throw RuntimeError("File not found: ${file.path}")
            file.readText(Charsets.UTF_8)
        }
        r.registerGlobalFunction("file_write") { context, a ->
            val file = resolveScriptFile(context, a.getOrNull(0) as String)
            file.parentFile?.mkdirs()
            file.writeText(a.getOrNull(1) as? String ?: "", Charsets.UTF_8)
            null
        }
        r.registerGlobalFunction("file_append") { context, a ->
            val file = resolveScriptFile(context, a.getOrNull(0) as String)
            file.parentFile?.mkdirs()
            file.appendText(a.getOrNull(1) as? String ?: "", Charsets.UTF_8)
            null
        }
        r.registerGlobalFunction("file_exists") { context, a -> resolveScriptFile(context, a.getOrNull(0) as String).exists() }
        r.registerGlobalFunction("file_delete") { context, a -> resolveScriptFile(context, a.getOrNull(0) as String).delete() }
        r.registerGlobalFunction("file_isDirectory") { context, a -> resolveScriptFile(context, a.getOrNull(0) as String).isDirectory }
        r.registerGlobalFunction("file_mkdirs") { context, a -> resolveScriptFile(context, a.getOrNull(0) as String).mkdirs() }
        r.registerGlobalFunction("file_list") { context, a ->
            val file = resolveScriptFile(context, a.getOrNull(0) as String)
            LTArray((file.listFiles()?.map { it.name as Any? } ?: emptyList()).toMutableList())
        }
        r.registerGlobalFunction("file_readLines") { context, a ->
            val file = resolveScriptFile(context, a.getOrNull(0) as String)
            LTArray(file.readLines(Charsets.UTF_8).toMutableList<Any?>())
        }
    }

    private fun resolveScriptFile(context: com.ltlang.runtime.ExecutionContext, path: String): File {
        val base = context.scriptDirectory ?: throw RuntimeError("File access is not available in this context")
        val target = File(base, path).canonicalFile
        val root = base.canonicalFile
        if (!target.path.startsWith(root.path)) {
            throw RuntimeError("Access denied: path escapes the script directory")
        }
        return target
    }

    private fun registerRegexApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("regex_matches") { _, a ->
            Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String).matches()
        }
        r.registerGlobalFunction("regex_test") { _, a ->
            Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String).find()
        }
        r.registerGlobalFunction("regex_find") { _, a ->
            val matcher = Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String)
            if (matcher.find()) matcher.group() else null
        }
        r.registerGlobalFunction("regex_findAll") { _, a ->
            val matcher = Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String)
            val results = mutableListOf<Any?>()
            while (matcher.find()) results.add(matcher.group())
            LTArray(results)
        }
        r.registerGlobalFunction("regex_replace") { _, a ->
            Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String).replaceAll(a.getOrNull(2) as String)
        }
        r.registerGlobalFunction("regex_replaceFirst") { _, a ->
            Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String).replaceFirst(a.getOrNull(2) as String)
        }
        r.registerGlobalFunction("regex_split") { _, a ->
            LTArray(Pattern.compile(a.getOrNull(1) as String).split(a.getOrNull(0) as String).toMutableList<Any?>())
        }
        r.registerGlobalFunction("regex_groups") { _, a ->
            val matcher = Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String)
            if (!matcher.find()) return@registerGlobalFunction null
            val groups = mutableListOf<Any?>()
            for (i in 0..matcher.groupCount()) groups.add(matcher.group(i))
            LTArray(groups)
        }
    }

    private fun registerExtendedApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("math_factorial") { _, a ->
            val n = longOf(a.getOrNull(0))
            if (n < 0 || n > 20) throw RuntimeError("factorial() expects an integer between 0 and 20")
            (2L..n).fold(1L) { acc, value -> acc * value }
        }
        r.registerGlobalFunction("math_gcd") { _, a ->
            var x = kotlin.math.abs(longOf(a.getOrNull(0))); var y = kotlin.math.abs(longOf(a.getOrNull(1)))
            while (y != 0L) { val t = x % y; x = y; y = t }; x
        }
        r.registerGlobalFunction("math_lcm") { _, a ->
            val x = longOf(a.getOrNull(0)); val y = longOf(a.getOrNull(1))
            if (x == 0L || y == 0L) 0L else {
                var p = kotlin.math.abs(x); var q = kotlin.math.abs(y)
                while (q != 0L) { val t = p % q; p = q; q = t }
                kotlin.math.abs((x / p) * y)
            }
        }
        r.registerGlobalFunction("math_mapRange") { _, a ->
            val value = num(a.getOrNull(0)); val inMin = num(a.getOrNull(1)); val inMax = num(a.getOrNull(2)); val outMin = num(a.getOrNull(3)); val outMax = num(a.getOrNull(4))
            if (inMin == inMax) throw RuntimeError("math_mapRange() input range cannot be zero")
            outMin + (value - inMin) * (outMax - outMin) / (inMax - inMin)
        }
        r.registerGlobalFunction("math_normalize") { _, a ->
            val value = num(a.getOrNull(0)); val length = num(a.getOrNull(1))
            if (length == 0.0) throw RuntimeError("math_normalize() length cannot be zero")
            value / length
        }
        r.registerGlobalFunction("collection_range") { _, a ->
            val start = longOf(a.getOrNull(0)); val end = longOf(a.getOrNull(1)); val step = a.getOrNull(2)?.let { longOf(it) } ?: 1L
            if (step == 0L) throw RuntimeError("collection_range() step cannot be zero")
            val out = mutableListOf<Any?>(); var value = start; var count = 0
            while ((if (step > 0) value < end else value > end) && count < 100000) { out.add(value); value += step; count++ }
            if (count == 100000) throw RuntimeError("collection_range() exceeded 100000 items")
            LTArray(out)
        }
        r.registerGlobalFunction("collection_enumerate") { _, a ->
            LTArray(arr(a.getOrNull(0)).items.mapIndexed { index, value -> LTTuple(listOf(index.toLong(), value)) as Any? }.toMutableList())
        }
        r.registerGlobalFunction("collection_take") { _, a -> LTArray(arr(a.getOrNull(0)).items.take(longOf(a.getOrNull(1)).coerceAtLeast(0).toInt()).toMutableList()) }
        r.registerGlobalFunction("collection_drop") { _, a -> LTArray(arr(a.getOrNull(0)).items.drop(longOf(a.getOrNull(1)).coerceAtLeast(0).toInt()).toMutableList()) }
        r.registerGlobalFunction("collection_chunk") { _, a ->
            val size = longOf(a.getOrNull(1)).toInt(); if (size <= 0) throw RuntimeError("collection_chunk() size must be positive")
            LTArray(arr(a.getOrNull(0)).items.chunked(size).map { LTArray(it.toMutableList()) as Any? }.toMutableList())
        }
        r.registerGlobalFunction("collection_first") { _, a -> arr(a.getOrNull(0)).items.firstOrNull() }
        r.registerGlobalFunction("collection_last") { _, a -> arr(a.getOrNull(0)).items.lastOrNull() }
        r.registerGlobalFunction("collection_count") { _, a -> arr(a.getOrNull(0)).items.count { it == a.getOrNull(1) }.toLong() }
        r.registerGlobalFunction("collection_shuffle") { _, a -> LTArray(arr(a.getOrNull(0)).items.shuffled().toMutableList()) }
        r.registerGlobalFunction("type_toNumber") { _, a ->
            val value = a.getOrNull(0)
            when (value) { is Number -> value; is Boolean -> if (value) 1L else 0L; is String -> value.toDoubleOrNull()?.let { wrapNum(it) } ?: throw RuntimeError("Cannot convert '$value' to number"); else -> throw RuntimeError("Cannot convert value to number") }
        }
        r.registerGlobalFunction("type_toBoolean") { _, a -> truthy(a.getOrNull(0)) }
        r.registerGlobalFunction("type_toString") { _, a -> stringify(a.getOrNull(0)) }
        r.registerGlobalFunction("type_isIterable") { _, a -> a.getOrNull(0) is LTArray || a.getOrNull(0) is LTSet || a.getOrNull(0) is LTTuple || a.getOrNull(0) is String }
        r.registerGlobalFunction("string_count") { _, a -> (a.getOrNull(0)?.toString() ?: "").windowed((a.getOrNull(1)?.toString() ?: "").length.coerceAtLeast(1)).count { it == a.getOrNull(1)?.toString() }.toLong() }
        r.registerGlobalFunction("string_substring") { _, a ->
            val value = a.getOrNull(0)?.toString() ?: ""; val start = longOf(a.getOrNull(1)).toInt().coerceIn(0, value.length); val end = a.getOrNull(2)?.let { longOf(it).toInt().coerceIn(start, value.length) } ?: value.length
            value.substring(start, end)
        }
        r.registerGlobalFunction("utility_randomUUID") { _, _ -> UUID.randomUUID().toString() }
        r.registerGlobalFunction("utility_timestamp") { _, _ -> System.currentTimeMillis() }
        r.registerGlobalFunction("utility_formatDuration") { _, a ->
            var ms = longOf(a.getOrNull(0)).coerceAtLeast(0); val hours = ms / 3600000; ms %= 3600000; val minutes = ms / 60000; ms %= 60000; val seconds = ms / 1000
            if (hours > 0) "%dh %02dm %02ds".format(hours, minutes, seconds) else if (minutes > 0) "%dm %02ds".format(minutes, seconds) else "%ds".format(seconds)
        }
        r.registerGlobalFunction("utility_base64Encode") { _, a -> java.util.Base64.getEncoder().encodeToString((a.getOrNull(0)?.toString() ?: "").toByteArray(Charsets.UTF_8)) }
        r.registerGlobalFunction("utility_base64Decode") { _, a ->
            try { String(java.util.Base64.getDecoder().decode(a.getOrNull(0)?.toString() ?: ""), Charsets.UTF_8) } catch (_: IllegalArgumentException) { throw RuntimeError("Invalid Base64 input") }
        }
        r.registerGlobalFunction("regex_validate") { _, a -> try { Pattern.compile(a.getOrNull(0)?.toString() ?: ""); true } catch (_: Exception) { false } }
        r.registerGlobalFunction("regex_splitLimit") { _, a ->
            val input = a.getOrNull(0)?.toString() ?: ""; val pattern = a.getOrNull(1)?.toString() ?: ""; val limit = longOf(a.getOrNull(2)).toInt()
            LTArray(Pattern.compile(pattern).split(input, limit).map { it as Any? }.toMutableList())
        }
    }

}
