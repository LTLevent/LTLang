package com.ltlang.config

import com.ltlang.LTLangPlugin

class ConfigManager(private val plugin: LTLangPlugin) {
    fun load() {
        plugin.saveDefaultConfig()
        plugin.reloadConfig()
    }

    fun getBoolean(path: String, default: Boolean = false): Boolean =
        plugin.config.getBoolean(path, default)

    fun getString(path: String, default: String = ""): String =
        plugin.config.getString(path, default) ?: default
}
