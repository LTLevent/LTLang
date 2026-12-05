package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.RuntimeError
import java.io.File

/**
 * Implements the FileAPI entry of the API list: basic read/write/append/
 * exists/delete/list functions scoped to the plugin's own data folder, so
 * scripts can persist arbitrary text data without reaching outside the
 * plugin's own directory.
 */
object FileApi {

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("fileRead") { _, args ->
            val file = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileRead() expects a path"))
            if (!file.exists()) throw RuntimeError("File not found: ${args.getOrNull(0)}")
            file.readText(Charsets.UTF_8)
        }
        r.registerGlobalFunction("fileWrite") { _, args ->
            val file = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileWrite() expects a path"))
            val content = args.getOrNull(1)?.toString() ?: ""
            file.parentFile?.mkdirs()
            file.writeText(content, Charsets.UTF_8)
            null
        }
        r.registerGlobalFunction("fileAppend") { _, args ->
            val file = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileAppend() expects a path"))
            val content = args.getOrNull(1)?.toString() ?: ""
            file.parentFile?.mkdirs()
            file.appendText(content, Charsets.UTF_8)
            null
        }
        r.registerGlobalFunction("fileExists") { _, args ->
            resolve(plugin, args.getOrNull(0)?.toString() ?: return@registerGlobalFunction false).exists()
        }
        r.registerGlobalFunction("fileDelete") { _, args ->
            resolve(plugin, args.getOrNull(0)?.toString() ?: return@registerGlobalFunction false).delete()
        }
        r.registerGlobalFunction("fileList") { _, args ->
            val dir = resolve(plugin, args.getOrNull(0)?.toString() ?: "")
            LTArray((dir.listFiles()?.map { it.name as Any? } ?: emptyList()).toMutableList())
        }
        r.registerGlobalFunction("fileIsDirectory") { _, args ->
            resolve(plugin, args.getOrNull(0)?.toString() ?: return@registerGlobalFunction false).isDirectory
        }
        r.registerGlobalFunction("fileMakeDirectory") { _, args ->
            resolve(plugin, args.getOrNull(0)?.toString() ?: return@registerGlobalFunction false).mkdirs()
        }
    }

    /** Resolves a script-given path against the plugin's data folder, preventing escape via "..". */
    private fun resolve(plugin: LTLangPlugin, path: String): File {
        val base = plugin.dataFolder.canonicalFile
        val target = File(base, path).canonicalFile
        if (!target.path.startsWith(base.path)) {
            throw RuntimeError("Path '$path' is outside the plugin's data folder")
        }
        return target
    }
}
