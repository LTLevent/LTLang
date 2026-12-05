package com.ltlang.api

/**
 * Implemented by any plugin that wants to extend LTLang with new
 * types, properties, methods, events or global functions.
 *
 * Example:
 *
 *   class MyPluginExtension : LTLangExtension {
 *       override fun register(registry: LTLangRegistry) {
 *           val playerType = TypeHandler("player")
 *               .property("name") { _, instance -> (instance as Player).name }
 *               .method("sendMessage") { _, instance, args ->
 *                   (instance as Player).sendMessage(args[0] as String)
 *                   null
 *               }
 *           registry.registerType(playerType)
 *       }
 *   }
 *
 * Then from the hosting plugin's onEnable:
 *
 *   LTLangExtensions.install(MyPluginExtension())
 */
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
