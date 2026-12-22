package com.ltlang.config

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangConfigSource

class ConfigManager(private val plugin: LTLangPlugin) : LTLangConfigSource {
    fun load() {
        plugin.saveDefaultConfig()
        plugin.reloadConfig()
    }

    override fun getBoolean(path: String, default: Boolean): Boolean =
        plugin.config.getBoolean(path, default)

    override fun getString(path: String, default: String): String =
        plugin.config.getString(path, default) ?: default

    override fun getInt(path: String, default: Int): Int =
        plugin.config.getInt(path, default)

    override fun getLong(path: String, default: Long): Long =
        plugin.config.getLong(path, default)

    override fun getDouble(path: String, default: Double): Double =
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
