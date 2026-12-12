package com.ltlang.bridge

import com.ltlang.runtime.Scope

/**
 * Defines namespace-style globals (HTTP.get(...), Database.query(...), ...)
 * directly into a freshly created script scope, so that property/method
 * access on these names resolves through the normal type-handler path
 * instead of the plain global-function call path.
 *
 * Call this once per script right after the script's global Scope is
 * created, before the script body runs.
 */
object GlobalNamespaces {
    fun installInto(scope: Scope) {
        scope.define("HTTP", HttpApi.namespaceValue())
        scope.define("Database", DatabaseApi.namespaceValue())
        scope.define("Config", ConfigApi.namespaceValue())
        scope.define("Economy", EconomyApi.namespaceValue())
        scope.define("Potion", EffectsApi.potionNamespace())
        scope.define("Particle", EffectsApi.particleNamespace())
        scope.define("Sound", EffectsApi.soundNamespace())
        scope.define("Hash", HashApi.namespaceValue())
    }
}
