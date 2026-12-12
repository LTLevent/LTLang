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

    fun getInt(path: String, default: Int = 0): Int =
        plugin.config.getInt(path, default)

    fun getLong(path: String, default: Long = 0L): Long =
        plugin.config.getLong(path, default)

    fun getDouble(path: String, default: Double = 0.0): Double =
        plugin.config.getDouble(path, default)

    fun set(path: String, value: Any?) {
        plugin.config.set(path, value)
    }

    fun has(path: String): Boolean = plugin.config.contains(path)

    fun save() {
        plugin.saveConfig()
    }

    fun keys(path: String): List<String> {
        val section = if (path.isEmpty()) plugin.config else plugin.config.getConfigurationSection(path)
        return section?.getKeys(false)?.toList() ?: emptyList()
    }
}
