package com.ltlang.velocity

import com.ltlang.api.LTLangConfigSource
import java.io.File
import java.util.Properties

class VelocityConfigManager(private val dataFolder: File) : LTLangConfigSource {
    private val file = File(dataFolder, "config.properties")
    private val props = Properties()

    fun load() {
        if (!dataFolder.exists()) dataFolder.mkdirs()
        if (!file.exists()) {
            file.writeText(DEFAULT_CONFIG.trimIndent() + "\n", Charsets.UTF_8)
        }
        file.inputStream().use { props.load(it) }
    }

    fun save() {
        file.outputStream().use { props.store(it, "LTLang Velocity configuration") }
    }

    override fun getBoolean(path: String, default: Boolean): Boolean =
        props.getProperty(path)?.toBooleanStrictOrNull() ?: default

    override fun getString(path: String, default: String): String =
        props.getProperty(path) ?: default

    override fun getInt(path: String, default: Int): Int =
        props.getProperty(path)?.toIntOrNull() ?: default

    override fun getLong(path: String, default: Long): Long =
        props.getProperty(path)?.toLongOrNull() ?: default

    override fun getDouble(path: String, default: Double): Double =
        props.getProperty(path)?.toDoubleOrNull() ?: default

    fun set(path: String, value: Any?) {
        props.setProperty(path, value?.toString() ?: "")
    }

    companion object {
        private const val DEFAULT_CONFIG = """
            debug=false
            settings.max-loop-steps=2000000
            settings.max-call-depth=256
            settings.script-timeout-ms=5000
            settings.log-script-loads=true
            settings.load-scripts-on-start=true
        """
    }
}
