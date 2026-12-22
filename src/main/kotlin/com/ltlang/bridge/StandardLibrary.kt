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

    private fun long(v: Any?): Long = when (v) {
        is Number -> v.toLong()
        else -> throw RuntimeError("Expected an integer, got ${v?.javaClass?.simpleName ?: "null"}")
    }

    private fun wrapNum(d: Double): Any = if (d == floor(d) && !d.isInfinite() && abs(d) < 1e15) d.toLong() else d

    private fun arr(v: Any?): LTArray = v as? LTArray ?: throw RuntimeError("Expected an array")

    private fun registerMathApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("ceil") { _, a -> wrapNum(ceil(num(a.getOrNull(0)))) }
        r.registerGlobalFunction("floor") { _, a -> wrapNum(floor(num(a.getOrNull(0)))) }
        r.registerGlobalFunction("trunc") { _, a -> wrapNum(num(a.getOrNull(0)).toLong().toDouble()) }
        r.registerGlobalFunction("sqrt") { _, a -> sqrt(num(a.getOrNull(0))) }
        r.registerGlobalFunction("cbrt") { _, a -> cbrt(num(a.getOrNull(0))) }
        r.registerGlobalFunction("pow") { _, a -> num(a.getOrNull(0)).pow(num(a.getOrNull(1))) }
        r.registerGlobalFunction("exp") { _, a -> exp(num(a.getOrNull(0))) }
        r.registerGlobalFunction("ln") { _, a -> ln(num(a.getOrNull(0))) }
        r.registerGlobalFunction("log2") { _, a -> ln(num(a.getOrNull(0))) / ln(2.0) }
        r.registerGlobalFunction("log10") { _, a -> log10(num(a.getOrNull(0))) }
        r.registerGlobalFunction("sin") { _, a -> sin(num(a.getOrNull(0))) }
        r.registerGlobalFunction("cos") { _, a -> cos(num(a.getOrNull(0))) }
        r.registerGlobalFunction("tan") { _, a -> tan(num(a.getOrNull(0))) }
        r.registerGlobalFunction("asin") { _, a -> asin(num(a.getOrNull(0))) }
        r.registerGlobalFunction("acos") { _, a -> acos(num(a.getOrNull(0))) }
        r.registerGlobalFunction("atan") { _, a -> atan(num(a.getOrNull(0))) }
        r.registerGlobalFunction("atan2") { _, a -> atan2(num(a.getOrNull(0)), num(a.getOrNull(1))) }
        r.registerGlobalFunction("hypot") { _, a -> hypot(num(a.getOrNull(0)), num(a.getOrNull(1))) }
        r.registerGlobalFunction("minOf") { _, a -> wrapNum(a.minOf { num(it) }) }
        r.registerGlobalFunction("maxOf") { _, a -> wrapNum(a.maxOf { num(it) }) }
        r.registerGlobalFunction("sign") { _, a -> wrapNum(sign(num(a.getOrNull(0)))) }
        r.registerGlobalFunction("lerp") { _, a ->
            val t = num(a.getOrNull(2))
            num(a.getOrNull(0)) + (num(a.getOrNull(1)) - num(a.getOrNull(0))) * t
        }
        r.registerGlobalFunction("toRadians") { _, a -> Math.toRadians(num(a.getOrNull(0))) }
        r.registerGlobalFunction("toDegrees") { _, a -> Math.toDegrees(num(a.getOrNull(0))) }
        r.registerGlobalFunction("isNaN") { _, a -> num(a.getOrNull(0)).isNaN() }
        r.registerGlobalFunction("isInfinite") { _, a -> num(a.getOrNull(0)).isInfinite() }
        r.registerGlobalFunction("pi") { _, _ -> Math.PI }
        r.registerGlobalFunction("e") { _, _ -> Math.E }
        r.registerGlobalFunction("randomInt") { _, a ->
            val lo = long(a.getOrNull(0)); val hi = long(a.getOrNull(1))
            (lo..hi).random()
        }
        r.registerGlobalFunction("randomFloat") { _, a ->
            val lo = a.getOrNull(0)?.let { num(it) } ?: 0.0
            val hi = a.getOrNull(1)?.let { num(it) } ?: 1.0
            lo + Math.random() * (hi - lo)
        }
    }

    private fun registerCollectionApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("map") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            LTArray(array.items.map { callOne(context, fn, listOf(it)) }.toMutableList())
        }
        r.registerGlobalFunction("filter") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            LTArray(array.items.filter { truthy(callOne(context, fn, listOf(it))) }.toMutableList())
        }
        r.registerGlobalFunction("reduce") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            var acc = a.getOrNull(2)
            var items = array.items
            var startIdx = 0
            if (acc == null && items.isNotEmpty()) { acc = items[0]; startIdx = 1 }
            for (i in startIdx until items.size) acc = callOne(context, fn, listOf(acc, items[i]))
            acc
        }
        r.registerGlobalFunction("forEach") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            for (item in array.items) callOne(context, fn, listOf(item))
            null
        }
        r.registerGlobalFunction("findIn") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            array.items.firstOrNull { truthy(callOne(context, fn, listOf(it))) }
        }
        r.registerGlobalFunction("findIndex") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            array.items.indexOfFirst { truthy(callOne(context, fn, listOf(it))) }.toLong()
        }
        r.registerGlobalFunction("any") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            array.items.any { truthy(callOne(context, fn, listOf(it))) }
        }
        r.registerGlobalFunction("all") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            array.items.all { truthy(callOne(context, fn, listOf(it))) }
        }
        r.registerGlobalFunction("sort") { context, a ->
            val array = arr(a.getOrNull(0))
            val fn = a.getOrNull(1)
            val sorted = if (fn == null) {
                array.items.sortedWith(compareBy { num(it) })
            } else {
                array.items.sortedWith { x, y -> num(callOne(context, fn, listOf(x, y))).toInt() }
            }
            LTArray(sorted.toMutableList())
        }
        r.registerGlobalFunction("reverseArray") { _, a -> LTArray(arr(a.getOrNull(0)).items.reversed().toMutableList()) }
        r.registerGlobalFunction("flatten") { _, a ->
            val result = mutableListOf<Any?>()
            for (item in arr(a.getOrNull(0)).items) {
                if (item is LTArray) result.addAll(item.items) else result.add(item)
            }
            LTArray(result)
        }
        r.registerGlobalFunction("distinct") { _, a -> LTArray(arr(a.getOrNull(0)).items.distinct().toMutableList()) }
        r.registerGlobalFunction("slice") { _, a ->
            val items = arr(a.getOrNull(0)).items
            val start = a.getOrNull(1)?.let { long(it).toInt() } ?: 0
            val end = a.getOrNull(2)?.let { long(it).toInt() } ?: items.size
            LTArray(items.subList(start.coerceIn(0, items.size), end.coerceIn(0, items.size)).toMutableList())
        }
        r.registerGlobalFunction("concat") { _, a ->
            val result = mutableListOf<Any?>()
            for (v in a) result.addAll(arr(v).items)
            LTArray(result)
        }
        r.registerGlobalFunction("sum") { _, a -> wrapNum(arr(a.getOrNull(0)).items.sumOf { num(it) }) }
        r.registerGlobalFunction("arrayMin") { _, a -> wrapNum(arr(a.getOrNull(0)).items.minOf { num(it) }) }
        r.registerGlobalFunction("arrayMax") { _, a -> wrapNum(arr(a.getOrNull(0)).items.maxOf { num(it) }) }
        r.registerGlobalFunction("average") { _, a ->
            val items = arr(a.getOrNull(0)).items
            if (items.isEmpty()) 0.0 else items.sumOf { num(it) } / items.size
        }
        r.registerGlobalFunction("toSet") { _, a -> LTSet(LinkedHashSet(arr(a.getOrNull(0)).items)) }
        r.registerGlobalFunction("toTuple") { _, a -> LTTuple(arr(a.getOrNull(0)).items.toList()) }
        r.registerGlobalFunction("zip") { _, a ->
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
        r.registerGlobalFunction("isNumber") { _, a -> a.getOrNull(0) is Number }
        r.registerGlobalFunction("isString") { _, a -> a.getOrNull(0) is String }
        r.registerGlobalFunction("isBoolean") { _, a -> a.getOrNull(0) is Boolean }
        r.registerGlobalFunction("isArray") { _, a -> a.getOrNull(0) is LTArray }
        r.registerGlobalFunction("isMap") { _, a -> a.getOrNull(0) is LTMap }
        r.registerGlobalFunction("isSet") { _, a -> a.getOrNull(0) is LTSet }
        r.registerGlobalFunction("isTuple") { _, a -> a.getOrNull(0) is LTTuple }
        r.registerGlobalFunction("isNull") { _, a -> a.getOrNull(0) == null }
        r.registerGlobalFunction("isFunction") { _, a ->
            val v = a.getOrNull(0)
            v is com.ltlang.runtime.LTLambda || v is com.ltlang.runtime.BoundMethod || v is String
        }
        r.registerGlobalFunction("cast") { _, a ->
            val value = a.getOrNull(0)
            when (a.getOrNull(1) as? String) {
                "int" -> long(value)
                "float" -> num(value)
                "string" -> stringify(value)
                "bool" -> truthy(value)
                else -> throw RuntimeError("Unknown type cast target")
            }
        }
    }

    private fun registerStringApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("toLowerCase") { _, a -> (a.getOrNull(0) as String).lowercase() }
        r.registerGlobalFunction("toUpperCase") { _, a -> (a.getOrNull(0) as String).uppercase() }
        r.registerGlobalFunction("trim") { _, a -> (a.getOrNull(0) as String).trim() }
        r.registerGlobalFunction("contains") { _, a -> (a.getOrNull(0) as String).contains(a.getOrNull(1) as String) }
        r.registerGlobalFunction("startsWith") { _, a -> (a.getOrNull(0) as String).startsWith(a.getOrNull(1) as String) }
        r.registerGlobalFunction("endsWith") { _, a -> (a.getOrNull(0) as String).endsWith(a.getOrNull(1) as String) }
        r.registerGlobalFunction("format") { _, a ->
            val template = a.getOrNull(0) as? String ?: ""
            var result = template
            for (i in 1 until a.size) result = result.replaceFirst("{}", stringify(a[i]))
            result
        }
        r.registerGlobalFunction("repeatString") { _, a -> (a.getOrNull(0) as String).repeat(long(a.getOrNull(1)).toInt()) }
        r.registerGlobalFunction("padStart") { _, a ->
            (a.getOrNull(0) as String).padStart(long(a.getOrNull(1)).toInt(), (a.getOrNull(2) as? String)?.firstOrNull() ?: ' ')
        }
        r.registerGlobalFunction("padEnd") { _, a ->
            (a.getOrNull(0) as String).padEnd(long(a.getOrNull(1)).toInt(), (a.getOrNull(2) as? String)?.firstOrNull() ?: ' ')
        }
        r.registerGlobalFunction("reverseString") { _, a -> (a.getOrNull(0) as String).reversed() }
        r.registerGlobalFunction("capitalize") { _, a ->
            (a.getOrNull(0) as String).replaceFirstChar { it.uppercase() }
        }
        r.registerGlobalFunction("toCharArray") { _, a ->
            LTArray((a.getOrNull(0) as String).map { it.toString() as Any? }.toMutableList())
        }
        r.registerGlobalFunction("charAt") { _, a ->
            (a.getOrNull(0) as String).getOrNull(long(a.getOrNull(1)).toInt())?.toString()
        }
        r.registerGlobalFunction("indexOf") { _, a ->
            (a.getOrNull(0) as String).indexOf(a.getOrNull(1) as String).toLong()
        }
        r.registerGlobalFunction("lastIndexOf") { _, a ->
            (a.getOrNull(0) as String).lastIndexOf(a.getOrNull(1) as String).toLong()
        }
        r.registerGlobalFunction("isBlank") { _, a -> (a.getOrNull(0) as String).isBlank() }
        r.registerGlobalFunction("isEmpty") { _, a -> (a.getOrNull(0) as String).isEmpty() }
        r.registerGlobalFunction("isNumeric") { _, a -> (a.getOrNull(0) as String).toDoubleOrNull() != null }
        r.registerGlobalFunction("join") { _, a ->
            val sep = a.getOrNull(1) as? String ?: ""
            arr(a.getOrNull(0)).items.joinToString(sep) { stringify(it) }
        }
        r.registerGlobalFunction("lines") { _, a ->
            LTArray((a.getOrNull(0) as String).lines().toMutableList<Any?>())
        }
    }

    private fun registerUtilityApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("timestamp") { _, _ -> System.currentTimeMillis() }
        r.registerGlobalFunction("nanoTime") { _, _ -> System.nanoTime() }
        r.registerGlobalFunction("sleep") { _, a ->
            try { Thread.sleep(long(a.getOrNull(0))) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
            null
        }
        r.registerGlobalFunction("jsonEncode") { _, a -> jsonEncode(a.getOrNull(0)) }
        r.registerGlobalFunction("jsonDecode") { _, a -> jsonDecode(a.getOrNull(0) as String) }
        r.registerGlobalFunction("deepCopy") { _, a -> deepCopy(a.getOrNull(0)) }
        r.registerGlobalFunction("hashCode") { _, a -> a.getOrNull(0).hashCode().toLong() }
        r.registerGlobalFunction("identityEquals") { _, a -> a.getOrNull(0) === a.getOrNull(1) }
        r.registerGlobalFunction("formatDurationMs") { _, a ->
            var ms = long(a.getOrNull(0)).coerceAtLeast(0); val hours = ms / 3600000; ms %= 3600000; val minutes = ms / 60000; ms %= 60000; val seconds = ms / 1000
            if (hours > 0) "%dh %02dm %02ds".format(hours, minutes, seconds) else if (minutes > 0) "%dm %02ds".format(minutes, seconds) else "%ds".format(seconds)
        }
        r.registerGlobalFunction("base64Encode") { _, a -> java.util.Base64.getEncoder().encodeToString((a.getOrNull(0)?.toString() ?: "").toByteArray(Charsets.UTF_8)) }
        r.registerGlobalFunction("base64Decode") { _, a ->
            try { String(java.util.Base64.getDecoder().decode(a.getOrNull(0)?.toString() ?: ""), Charsets.UTF_8) } catch (_: IllegalArgumentException) { throw RuntimeError("Invalid Base64 input") }
        }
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
        r.registerGlobalFunction("read") { context, a ->
            val file = resolveScriptFile(context, a.getOrNull(0) as String)
            if (!file.exists()) throw RuntimeError("File not found: ${file.path}")
            file.readText(Charsets.UTF_8)
        }
        r.registerGlobalFunction("write") { context, a ->
            val file = resolveScriptFile(context, a.getOrNull(0) as String)
            file.parentFile?.mkdirs()
            file.writeText(a.getOrNull(1) as? String ?: "", Charsets.UTF_8)
            null
        }
        r.registerGlobalFunction("append") { context, a ->
            val file = resolveScriptFile(context, a.getOrNull(0) as String)
            file.parentFile?.mkdirs()
            file.appendText(a.getOrNull(1) as? String ?: "", Charsets.UTF_8)
            null
        }
        r.registerGlobalFunction("exists") { context, a -> resolveScriptFile(context, a.getOrNull(0) as String).exists() }
        r.registerGlobalFunction("delete") { context, a -> resolveScriptFile(context, a.getOrNull(0) as String).delete() }
        r.registerGlobalFunction("isDirectory") { context, a -> resolveScriptFile(context, a.getOrNull(0) as String).isDirectory }
        r.registerGlobalFunction("mkdirs") { context, a -> resolveScriptFile(context, a.getOrNull(0) as String).mkdirs() }
        r.registerGlobalFunction("listFiles") { context, a ->
            val file = resolveScriptFile(context, a.getOrNull(0) as String)
            LTArray((file.listFiles()?.map { it.name as Any? } ?: emptyList()).toMutableList())
        }
        r.registerGlobalFunction("readLines") { context, a ->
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
        r.registerGlobalFunction("matches") { _, a ->
            Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String).matches()
        }
        r.registerGlobalFunction("test") { _, a ->
            Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String).find()
        }
        r.registerGlobalFunction("regexFind") { _, a ->
            val matcher = Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String)
            if (matcher.find()) matcher.group() else null
        }
        r.registerGlobalFunction("findAll") { _, a ->
            val matcher = Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String)
            val results = mutableListOf<Any?>()
            while (matcher.find()) results.add(matcher.group())
            LTArray(results)
        }
        r.registerGlobalFunction("replace") { _, a ->
            Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String).replaceAll(a.getOrNull(2) as String)
        }
        r.registerGlobalFunction("replaceFirst") { _, a ->
            Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String).replaceFirst(a.getOrNull(2) as String)
        }
        r.registerGlobalFunction("split") { _, a ->
            LTArray(Pattern.compile(a.getOrNull(1) as String).split(a.getOrNull(0) as String).toMutableList<Any?>())
        }
        r.registerGlobalFunction("groups") { _, a ->
            val matcher = Pattern.compile(a.getOrNull(1) as String).matcher(a.getOrNull(0) as String)
            if (!matcher.find()) return@registerGlobalFunction null
            val groups = mutableListOf<Any?>()
            for (i in 0..matcher.groupCount()) groups.add(matcher.group(i))
            LTArray(groups)
        }
    }

    private fun registerExtendedApi() {
        val r = LTLangRegistry
        r.registerGlobalFunction("factorial") { _, a ->
            val n = long(a.getOrNull(0))
            if (n < 0 || n > 20) throw RuntimeError("factorial() expects an integer between 0 and 20")
            (2L..n).fold(1L) { acc, value -> acc * value }
        }
        r.registerGlobalFunction("gcd") { _, a ->
            var x = kotlin.math.abs(long(a.getOrNull(0))); var y = kotlin.math.abs(long(a.getOrNull(1)))
            while (y != 0L) { val t = x % y; x = y; y = t }; x
        }
        r.registerGlobalFunction("lcm") { _, a ->
            val x = long(a.getOrNull(0)); val y = long(a.getOrNull(1))
            if (x == 0L || y == 0L) 0L else {
                var p = kotlin.math.abs(x); var q = kotlin.math.abs(y)
                while (q != 0L) { val t = p % q; p = q; q = t }
                kotlin.math.abs((x / p) * y)
            }
        }
        r.registerGlobalFunction("mapRange") { _, a ->
            val value = num(a.getOrNull(0)); val inMin = num(a.getOrNull(1)); val inMax = num(a.getOrNull(2)); val outMin = num(a.getOrNull(3)); val outMax = num(a.getOrNull(4))
            if (inMin == inMax) throw RuntimeError("math_mapRange() input range cannot be zero")
            outMin + (value - inMin) * (outMax - outMin) / (inMax - inMin)
        }
        r.registerGlobalFunction("normalize") { _, a ->
            val value = num(a.getOrNull(0)); val length = num(a.getOrNull(1))
            if (length == 0.0) throw RuntimeError("math_normalize() length cannot be zero")
            value / length
        }
        r.registerGlobalFunction("rangeStep") { _, a ->
            val start = long(a.getOrNull(0)); val end = long(a.getOrNull(1)); val step = a.getOrNull(2)?.let { long(it) } ?: 1L
            if (step == 0L) throw RuntimeError("collection_range() step cannot be zero")
            val out = mutableListOf<Any?>(); var value = start; var count = 0
            while ((if (step > 0) value < end else value > end) && count < 100000) { out.add(value); value += step; count++ }
            if (count == 100000) throw RuntimeError("collection_range() exceeded 100000 items")
            LTArray(out)
        }
        r.registerGlobalFunction("enumerate") { _, a ->
            LTArray(arr(a.getOrNull(0)).items.mapIndexed { index, value -> LTTuple(listOf(index.toLong(), value)) as Any? }.toMutableList())
        }
        r.registerGlobalFunction("take") { _, a -> LTArray(arr(a.getOrNull(0)).items.take(long(a.getOrNull(1)).coerceAtLeast(0).toInt()).toMutableList()) }
        r.registerGlobalFunction("drop") { _, a -> LTArray(arr(a.getOrNull(0)).items.drop(long(a.getOrNull(1)).coerceAtLeast(0).toInt()).toMutableList()) }
        r.registerGlobalFunction("chunk") { _, a ->
            val size = long(a.getOrNull(1)).toInt(); if (size <= 0) throw RuntimeError("collection_chunk() size must be positive")
            LTArray(arr(a.getOrNull(0)).items.chunked(size).map { LTArray(it.toMutableList()) as Any? }.toMutableList())
        }
        r.registerGlobalFunction("first") { _, a -> arr(a.getOrNull(0)).items.firstOrNull() }
        r.registerGlobalFunction("last") { _, a -> arr(a.getOrNull(0)).items.lastOrNull() }
        r.registerGlobalFunction("countOf") { _, a -> arr(a.getOrNull(0)).items.count { it == a.getOrNull(1) }.toLong() }
        r.registerGlobalFunction("shuffle") { _, a -> LTArray(arr(a.getOrNull(0)).items.shuffled().toMutableList()) }
        r.registerGlobalFunction("toNumber") { _, a ->
            val value = a.getOrNull(0)
            when (value) { is Number -> value; is Boolean -> if (value) 1L else 0L; is String -> value.toDoubleOrNull()?.let { wrapNum(it) } ?: throw RuntimeError("Cannot convert '$value' to number"); else -> throw RuntimeError("Cannot convert value to number") }
        }
        r.registerGlobalFunction("toBoolean") { _, a -> truthy(a.getOrNull(0)) }
        r.registerGlobalFunction("toString") { _, a -> stringify(a.getOrNull(0)) }
        r.registerGlobalFunction("isIterable") { _, a -> a.getOrNull(0) is LTArray || a.getOrNull(0) is LTSet || a.getOrNull(0) is LTTuple || a.getOrNull(0) is String }
        r.registerGlobalFunction("countOccurrences") { _, a -> (a.getOrNull(0)?.toString() ?: "").windowed((a.getOrNull(1)?.toString() ?: "").length.coerceAtLeast(1)).count { it == a.getOrNull(1)?.toString() }.toLong() }
        r.registerGlobalFunction("substring") { _, a ->
            val value = a.getOrNull(0)?.toString() ?: ""; val start = long(a.getOrNull(1)).toInt().coerceIn(0, value.length); val end = a.getOrNull(2)?.let { long(it).toInt().coerceIn(start, value.length) } ?: value.length
            value.substring(start, end)
        }
        r.registerGlobalFunction("validate") { _, a -> try { Pattern.compile(a.getOrNull(0)?.toString() ?: ""); true } catch (_: Exception) { false } }
        r.registerGlobalFunction("splitLimit") { _, a ->
            val input = a.getOrNull(0)?.toString() ?: ""; val pattern = a.getOrNull(1)?.toString() ?: ""; val limit = long(a.getOrNull(2)).toInt()
            LTArray(Pattern.compile(pattern).split(input, limit).map { it as Any? }.toMutableList())
        }
    }

}
