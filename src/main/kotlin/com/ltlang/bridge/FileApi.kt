package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.RuntimeError
import java.io.File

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
        r.registerGlobalFunction("fileCopy") { _, args ->
            val source = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileCopy() expects a source path"))
            val target = resolve(plugin, args.getOrNull(1)?.toString() ?: throw RuntimeError("fileCopy() expects a destination path"))
            if (!source.isFile) throw RuntimeError("Source file does not exist")
            target.parentFile?.mkdirs()
            java.nio.file.Files.copy(source.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            true
        }
        r.registerGlobalFunction("fileMove") { _, args ->
            val source = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileMove() expects a source path"))
            val target = resolve(plugin, args.getOrNull(1)?.toString() ?: throw RuntimeError("fileMove() expects a destination path"))
            if (!source.exists()) throw RuntimeError("Source path does not exist")
            target.parentFile?.mkdirs()
            java.nio.file.Files.move(source.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            true
        }
        r.registerGlobalFunction("fileSize") { _, args ->
            val file = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileSize() expects a path"))
            if (!file.exists()) null else file.length()
        }
        r.registerGlobalFunction("fileExtension") { _, args ->
            val name = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileExtension() expects a path")).name
            name.substringAfterLast('.', "").lowercase()
        }
        r.registerGlobalFunction("fileReadLines") { _, args ->
            val file = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileReadLines() expects a path"))
            if (!file.isFile) throw RuntimeError("File not found")
            if (file.length() > 8L * 1024 * 1024) throw RuntimeError("File exceeds the 8 MiB read limit")
            LTArray(file.readLines(Charsets.UTF_8).map { it as Any? }.toMutableList())
        }
        r.registerGlobalFunction("fileWriteLines") { _, args ->
            val file = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileWriteLines() expects a path"))
            val lines = args.getOrNull(1) as? LTArray ?: throw RuntimeError("fileWriteLines() expects an array of lines")
            file.parentFile?.mkdirs()
            file.writeText(lines.items.joinToString(System.lineSeparator()) { it?.toString() ?: "" }, Charsets.UTF_8)
            true
        }
        r.registerGlobalFunction("fileRename") { _, args ->
            val file = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileRename() expects a path"))
            val newName = args.getOrNull(1)?.toString() ?: throw RuntimeError("fileRename() expects a new name")
            if (!file.exists()) throw RuntimeError("File not found: ${args.getOrNull(0)}")
            val target = File(file.parentFile, newName)
            file.renameTo(target)
        }
        r.registerGlobalFunction("fileLastModified") { _, args ->
            val file = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileLastModified() expects a path"))
            if (!file.exists()) null else file.lastModified() / 1000
        }
        r.registerGlobalFunction("fileListRecursive") { _, args ->
            val dir = resolve(plugin, args.getOrNull(0)?.toString() ?: "")
            if (!dir.isDirectory) return@registerGlobalFunction LTArray(mutableListOf())
            val base = dir.canonicalFile
            val paths = dir.walkTopDown().filter { it != base && it.isFile }
                .map { it.canonicalFile.path.removePrefix(base.path).trimStart(File.separatorChar).replace(File.separatorChar, '/') as Any? }
                .toMutableList()
            LTArray(paths)
        }
        r.registerGlobalFunction("fileDeleteDirectory") { _, args ->
            val dir = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileDeleteDirectory() expects a path"))
            if (!dir.isDirectory) throw RuntimeError("Directory not found: ${args.getOrNull(0)}")
            dir.deleteRecursively()
        }
        r.registerGlobalFunction("fileIsEmpty") { _, args ->
            val file = resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileIsEmpty() expects a path"))
            when {
                file.isDirectory -> file.listFiles()?.isEmpty() ?: true
                file.isFile -> file.length() == 0L
                else -> throw RuntimeError("Path not found: ${args.getOrNull(0)}")
            }
        }
        r.registerGlobalFunction("fileAbsolutePath") { _, args ->
            resolve(plugin, args.getOrNull(0)?.toString() ?: throw RuntimeError("fileAbsolutePath() expects a path")).absolutePath
        }
    }

    private fun resolve(plugin: LTLangPlugin, path: String): File {
        val base = plugin.dataFolder.canonicalFile
        val target = File(base, path).canonicalFile
        if (!target.path.startsWith(base.path)) {
            throw RuntimeError("Path '$path' is outside the plugin's data folder")
        }
        return target
    }
}
