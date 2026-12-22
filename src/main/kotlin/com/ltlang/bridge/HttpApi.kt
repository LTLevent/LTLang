package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object HttpApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private class PendingRequest(
        var method: String,
        var url: String,
        val headers: MutableMap<String, String> = linkedMapOf(),
        var body: String? = null,
        var contentType: String = "application/json",
        var timeoutMillis: Long = 10_000
    )

    private class HttpResponseData(
        val status: Int,
        val headers: Map<String, String>,
        val body: String
    )

    fun register(plugin: LTLangPlugin) {
        registerSimpleFunctions(plugin)
        registerRequestBuilderFunctions(plugin)
        registerTypes(plugin)
    }

    private fun registerSimpleFunctions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("httpGet") { _, args -> simpleCall(plugin, "GET", args.getOrNull(0)?.toString(), null) }
        r.registerGlobalFunction("httpPost") { _, args -> simpleCall(plugin, "POST", args.getOrNull(0)?.toString(), args.getOrNull(1)) }
        r.registerGlobalFunction("httpPut") { _, args -> simpleCall(plugin, "PUT", args.getOrNull(0)?.toString(), args.getOrNull(1)) }
        r.registerGlobalFunction("httpPatch") { _, args -> simpleCall(plugin, "PATCH", args.getOrNull(0)?.toString(), args.getOrNull(1)) }
        r.registerGlobalFunction("httpDelete") { _, args -> simpleCall(plugin, "DELETE", args.getOrNull(0)?.toString(), args.getOrNull(1)) }
        r.registerGlobalFunction("httpHead") { _, args -> simpleCall(plugin, "HEAD", args.getOrNull(0)?.toString(), null) }
        r.registerGlobalFunction("httpOptions") { _, args -> simpleCall(plugin, "OPTIONS", args.getOrNull(0)?.toString(), null) }

        r.registerGlobalFunction("httpRequest") { _, args ->
            val method = args.getOrNull(0)?.toString()?.uppercase() ?: "GET"
            val url = args.getOrNull(1)?.toString() ?: throw RuntimeError("httpRequest() expects a url")
            val options = args.getOrNull(2) as? LTMap
            val body = options?.entries?.get("body")
            simpleCall(plugin, method, url, body, options)
        }

        r.registerGlobalFunction("httpGetAsync") { context, args ->
            val url = args.getOrNull(0)?.toString() ?: throw RuntimeError("httpGetAsync() expects a url")
            val callback = args.getOrNull(1)?.toString() ?: throw RuntimeError("httpGetAsync() expects a callback function name")
            runAsyncCall(plugin, context, "GET", url, null, callback)
            null
        }
        r.registerGlobalFunction("httpPostAsync") { context, args ->
            val url = args.getOrNull(0)?.toString() ?: throw RuntimeError("httpPostAsync() expects a url")
            val data = args.getOrNull(1)
            val callback = args.getOrNull(2)?.toString() ?: throw RuntimeError("httpPostAsync() expects a callback function name")
            runAsyncCall(plugin, context, "POST", url, data, callback)
            null
        }

        r.registerGlobalFunction("httpDownload") { _, args ->
            val url = args.getOrNull(0)?.toString() ?: throw RuntimeError("httpDownload() expects a url")
            val path = args.getOrNull(1)?.toString() ?: throw RuntimeError("httpDownload() expects a file path")
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { resp ->
                val target = resolveScriptFile(plugin, path)
                target.parentFile?.mkdirs()
                resp.body?.byteStream()?.use { input -> target.outputStream().use { out -> input.copyTo(out) } }
                resp.isSuccessful
            }
        }
        r.registerGlobalFunction("httpUpload") { _, args ->
            val url = args.getOrNull(0)?.toString() ?: throw RuntimeError("httpUpload() expects a url")
            val path = args.getOrNull(1)?.toString() ?: throw RuntimeError("httpUpload() expects a file path")
            val file = resolveScriptFile(plugin, path)
            if (!file.exists()) throw RuntimeError("httpUpload(): file not found: $path")
            val mediaType = "application/octet-stream".toMediaTypeOrNull()
            val request = Request.Builder().url(url).post(file.readBytes().toRequestBody(mediaType)).build()
            client.newCall(request).execute().use { resp -> wrapResponse(resp) }
        }
    }

    private fun simpleCall(
        plugin: LTLangPlugin,
        method: String,
        url: String?,
        data: Any?,
        options: LTMap? = null
    ): Any {
        if (url == null) throw RuntimeError("http${method.lowercase().replaceFirstChar { it.uppercase() }}() expects a url")
        val builder = Request.Builder().url(url)
        options?.entries?.get("headers")?.let { headers ->
            if (headers is LTMap) for ((k, v) in headers.entries) builder.addHeader(k.toString(), v.toString())
        }
        val bodyText = when (data) {
            null -> null
            is LTMap, is LTArray -> toJson(data)
            else -> data.toString()
        }
        val mediaType = (options?.entries?.get("contentType")?.toString() ?: "application/json").toMediaTypeOrNull()
        when (method) {
            "GET", "HEAD", "OPTIONS" -> builder.method(method, null)
            else -> builder.method(method, (bodyText ?: "").toRequestBody(mediaType))
        }
        return try {
            client.newCall(builder.build()).execute().use { resp -> wrapResponse(resp) }
        } catch (e: Exception) {
            throw RuntimeError("HTTP request to '$url' failed: ${e.message}")
        }
    }

    private fun runAsyncCall(plugin: LTLangPlugin, context: com.ltlang.runtime.ExecutionContext, method: String, url: String, data: Any?, callback: String) {
        org.bukkit.Bukkit.getScheduler().runTaskAsynchronously(plugin, Runnable {
            val response = runCatching { simpleCall(plugin, method, url, data) }
            GlobalFunctions.runOnMain(plugin) {
                response.onSuccess { result ->
                    context.callUserFunction(callback, listOf(result))
                    if (plugin.isScriptManagerInitialized) {
                        ProgrammaticEvents.dispatch(plugin, plugin.scriptManager, "on_http_response", mapOf("response" to result, "url" to url))
                    }
                }.onFailure { error ->
                    plugin.ltLogger.error("Async HTTP callback error: ${error.message}", error)
                    if (plugin.isScriptManagerInitialized) {
                        ProgrammaticEvents.dispatch(plugin, plugin.scriptManager, "on_http_error", mapOf("error" to (error.message ?: "unknown error"), "url" to url))
                    }
                }
            }
        })
    }

    private fun resolveScriptFile(plugin: LTLangPlugin, path: String): File {
        val file = File(path)
        return if (file.isAbsolute) file else File(plugin.dataFolder, path)
    }

    private fun registerRequestBuilderFunctions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("httpCreateRequest") { _, args ->
            val method = args.getOrNull(0)?.toString()?.uppercase() ?: "GET"
            val url = args.getOrNull(1)?.toString() ?: throw RuntimeError("httpCreateRequest() expects a url")
            WrappedObject("request", PendingRequest(method, url))
        }
        r.registerGlobalFunction("httpSetHeader") { _, args ->
            val req = asPendingRequest(args.getOrNull(0))
            val key = args.getOrNull(1)?.toString() ?: throw RuntimeError("httpSetHeader() expects a header name")
            req.headers[key] = args.getOrNull(2)?.toString() ?: ""
            args.getOrNull(0)
        }
        r.registerGlobalFunction("httpSetHeaders") { _, args ->
            val req = asPendingRequest(args.getOrNull(0))
            val headers = args.getOrNull(1) as? LTMap ?: throw RuntimeError("httpSetHeaders() expects a map")
            for ((k, v) in headers.entries) req.headers[k.toString()] = v.toString()
            args.getOrNull(0)
        }
        r.registerGlobalFunction("httpSetBody") { _, args ->
            val req = asPendingRequest(args.getOrNull(0))
            val body = args.getOrNull(1)
            req.body = when (body) { is LTMap, is LTArray -> toJson(body); else -> body?.toString() }
            args.getOrNull(0)
        }
        r.registerGlobalFunction("httpSetTimeout") { _, args ->
            val req = asPendingRequest(args.getOrNull(0))
            req.timeoutMillis = (args.getOrNull(1) as? Number)?.toLong() ?: 10_000
            args.getOrNull(0)
        }
        r.registerGlobalFunction("httpSetContentType") { _, args ->
            val req = asPendingRequest(args.getOrNull(0))
            req.contentType = args.getOrNull(1)?.toString() ?: "application/json"
            args.getOrNull(0)
        }
        r.registerGlobalFunction("httpSend") { _, args ->
            val req = asPendingRequest(args.getOrNull(0))
            val builder = Request.Builder().url(req.url)
            for ((k, v) in req.headers) builder.addHeader(k, v)
            val mediaType = req.contentType.toMediaTypeOrNull()
            when (req.method) {
                "GET", "HEAD", "OPTIONS" -> builder.method(req.method, null)
                else -> builder.method(req.method, (req.body ?: "").toRequestBody(mediaType))
            }
            val callClient = client.newBuilder()
                .connectTimeout(req.timeoutMillis, TimeUnit.MILLISECONDS)
                .readTimeout(req.timeoutMillis, TimeUnit.MILLISECONDS)
                .build()
            try {
                callClient.newCall(builder.build()).execute().use { resp -> wrapResponse(resp) }
            } catch (e: Exception) {
                throw RuntimeError("HTTP request to '${req.url}' failed: ${e.message}")
            }
        }

        r.registerGlobalFunction("httpGetStatus") { _, args -> asResponseData(args.getOrNull(0)).status.toLong() }
        r.registerGlobalFunction("httpGetBody") { _, args -> asResponseData(args.getOrNull(0)).body }
        r.registerGlobalFunction("httpGetHeaders") { _, args ->
            val map = LTMap()
            for ((k, v) in asResponseData(args.getOrNull(0)).headers) map.entries[k] = v
            map
        }
        r.registerGlobalFunction("httpGetHeader") { _, args ->
            val key = args.getOrNull(1)?.toString() ?: return@registerGlobalFunction null
            asResponseData(args.getOrNull(0)).headers[key]
        }
        r.registerGlobalFunction("httpIsSuccessful") { _, args -> asResponseData(args.getOrNull(0)).status in 200..299 }
        r.registerGlobalFunction("httpParseJSON") { _, args -> fromJson(asResponseData(args.getOrNull(0)).body) }
        r.registerGlobalFunction("httpParseText") { _, args -> asResponseData(args.getOrNull(0)).body }
        r.registerGlobalFunction("httpParseXML") { _, args -> asResponseData(args.getOrNull(0)).body }
        r.registerGlobalFunction("httpUrlEncode") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: ""
            java.net.URLEncoder.encode(text, "UTF-8")
        }
        r.registerGlobalFunction("httpUrlDecode") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: ""
            java.net.URLDecoder.decode(text, "UTF-8")
        }
        r.registerGlobalFunction("httpIsReachable") { _, args ->
            val url = args.getOrNull(0)?.toString() ?: throw RuntimeError("httpIsReachable() expects a url")
            runCatching {
                val request = Request.Builder().url(url).head().build()
                client.newCall(request).execute().use { resp -> resp.isSuccessful }
            }.getOrDefault(false)
        }
        r.registerGlobalFunction("httpBuildQuery") { _, args ->
            val map = args.getOrNull(0) as? LTMap ?: throw RuntimeError("httpBuildQuery() expects a map")
            map.entries.entries.joinToString("&") { (k, v) ->
                "${java.net.URLEncoder.encode(k.toString(), "UTF-8")}=${java.net.URLEncoder.encode(v?.toString() ?: "", "UTF-8")}"
            }
        }
        r.registerGlobalFunction("httpGetJSON") { _, args ->
            val url = args.getOrNull(0)?.toString() ?: throw RuntimeError("httpGetJSON() expects a url")
            fromJson(asResponseData(simpleCall(plugin, "GET", url, null)).body)
        }
        r.registerGlobalFunction("httpPostJSON") { _, args ->
            val url = args.getOrNull(0)?.toString() ?: throw RuntimeError("httpPostJSON() expects a url")
            fromJson(asResponseData(simpleCall(plugin, "POST", url, args.getOrNull(1))).body)
        }
    }

    private fun registerTypes(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val requestType = TypeHandler("request")
            .method("setHeader") { _, instance, args ->
                (instance as PendingRequest).headers[args.getOrNull(0)?.toString() ?: ""] = args.getOrNull(1)?.toString() ?: ""
                null
            }
            .method("setBody") { _, instance, args ->
                val req = instance as PendingRequest
                val body = args.getOrNull(0)
                req.body = when (body) { is LTMap, is LTArray -> toJson(body); else -> body?.toString() }
                null
            }
            .method("setTimeout") { _, instance, args ->
                (instance as PendingRequest).timeoutMillis = (args.getOrNull(0) as? Number)?.toLong() ?: 10_000
                null
            }
            .method("setContentType") { _, instance, args ->
                (instance as PendingRequest).contentType = args.getOrNull(0)?.toString() ?: "application/json"
                null
            }
            .method("send") { _, instance, _ ->
                val req = instance as PendingRequest
                val builder = Request.Builder().url(req.url)
                for ((k, v) in req.headers) builder.addHeader(k, v)
                val mediaType = req.contentType.toMediaTypeOrNull()
                when (req.method) {
                    "GET", "HEAD", "OPTIONS" -> builder.method(req.method, null)
                    else -> builder.method(req.method, (req.body ?: "").toRequestBody(mediaType))
                }
                client.newCall(builder.build()).execute().use { resp -> wrapResponse(resp) }
            }
        r.registerType(requestType)

        val responseType = TypeHandler("response")
            .property("status") { _, instance -> (instance as HttpResponseData).status.toLong() }
            .property("body") { _, instance -> (instance as HttpResponseData).body }
            .method("getStatus") { _, instance, _ -> (instance as HttpResponseData).status.toLong() }
            .method("getBody") { _, instance, _ -> (instance as HttpResponseData).body }
            .method("getHeaders") { _, instance, _ ->
                val map = LTMap()
                for ((k, v) in (instance as HttpResponseData).headers) map.entries[k] = v
                map
            }
            .method("getHeader") { _, instance, args -> (instance as HttpResponseData).headers[args.getOrNull(0)?.toString()] }
            .method("isSuccessful") { _, instance, _ -> (instance as HttpResponseData).status in 200..299 }
            .method("json") { _, instance, _ -> fromJson((instance as HttpResponseData).body) }
            .method("text") { _, instance, _ -> (instance as HttpResponseData).body }
        r.registerType(responseType)

        val httpNamespace = TypeHandler("httpapi")
            .method("get") { _, _, args -> simpleCall(plugin, "GET", args.getOrNull(0)?.toString(), null) }
            .method("post") { _, _, args -> simpleCall(plugin, "POST", args.getOrNull(0)?.toString(), args.getOrNull(1)) }
            .method("put") { _, _, args -> simpleCall(plugin, "PUT", args.getOrNull(0)?.toString(), args.getOrNull(1)) }
            .method("patch") { _, _, args -> simpleCall(plugin, "PATCH", args.getOrNull(0)?.toString(), args.getOrNull(1)) }
            .method("delete") { _, _, args -> simpleCall(plugin, "DELETE", args.getOrNull(0)?.toString(), args.getOrNull(1)) }
            .method("request") { _, _, args -> simpleCall(plugin, args.getOrNull(0)?.toString()?.uppercase() ?: "GET", args.getOrNull(1)?.toString(), null) }
            .method("createRequest") { _, _, args ->
                WrappedObject("request", PendingRequest(args.getOrNull(0)?.toString()?.uppercase() ?: "GET", args.getOrNull(1)?.toString() ?: ""))
            }
        r.registerType(httpNamespace)
    }

    fun namespaceValue(): WrappedObject = WrappedObject("httpapi", Unit)

    private fun asPendingRequest(value: Any?): PendingRequest = when (value) {
        is WrappedObject -> value.handle as? PendingRequest ?: throw RuntimeError("Expected a request object")
        else -> throw RuntimeError("Expected a request object")
    }

    private fun asResponseData(value: Any?): HttpResponseData = when (value) {
        is WrappedObject -> value.handle as? HttpResponseData ?: throw RuntimeError("Expected a response object")
        else -> throw RuntimeError("Expected a response object")
    }

    private fun wrapResponse(resp: Response): WrappedObject {
        val headers = linkedMapOf<String, String>()
        for (name in resp.headers.names()) resp.headers[name]?.let { headers[name] = it }
        val bodyText = resp.body?.string() ?: ""
        return WrappedObject("response", HttpResponseData(resp.code, headers, bodyText))
    }

    private fun toJson(value: Any?): String = toJsonElement(value).toString()

    private fun toJsonElement(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is LTMap -> JSONObject().apply { for ((k, v) in value.entries) put(k.toString(), toJsonElement(v)) }
        is LTArray -> JSONArray().apply { for (item in value.items) put(toJsonElement(item)) }
        is Long -> value
        is Double -> value
        is Boolean -> value
        is String -> value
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
            trimmed
        }
    }

    private fun fromJsonObject(obj: JSONObject): LTMap {
        val map = LTMap()
        for (key in obj.keys()) {
            map.entries[key] = fromJsonValue(obj.get(key))
        }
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
}
