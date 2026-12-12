package com.ltlang.bridge

import com.ltlang.runtime.Scope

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
