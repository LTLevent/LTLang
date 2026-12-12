package com.ltlang.api

fun interface LTLangExtension {
    fun register(registry: LTLangRegistry)
}

object LTLangExtensions {
    private val installed = mutableListOf<LTLangExtension>()

    fun install(extension: LTLangExtension) {
        if (installed.contains(extension)) return
        installed.add(extension)
        extension.register(LTLangRegistry)
    }

    fun installedExtensions(): List<LTLangExtension> = installed.toList()
}
