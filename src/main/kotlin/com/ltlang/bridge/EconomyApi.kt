package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.RuntimeError
import net.milkbowl.vault.economy.Economy
import org.bukkit.OfflinePlayer

/**
 * Implements EconomyAPI/VaultAPI by fetching Vault's Economy service from
 * Bukkit's ServicesManager. Vault (and a compatible economy plugin such as
 * EssentialsX) must be installed on the server; if not, every function here
 * throws a RuntimeError explaining that instead of silently doing nothing.
 */
object EconomyApi {

    private var cached: Economy? = null

    private fun economy(plugin: LTLangPlugin): Economy {
        cached?.let { return it }
        val provider = plugin.server.servicesManager.getRegistration(Economy::class.java)
            ?: throw RuntimeError("EconomyAPI requires Vault and an economy plugin to be installed")
        cached = provider.provider
        return provider.provider
    }

    private fun offlinePlayerOf(value: Any?): OfflinePlayer {
        GlobalFunctions.resolvePlayer(value)?.let { return it }
        val name = value?.toString() ?: throw RuntimeError("Expected a player or player name")
        @Suppress("DEPRECATION")
        return org.bukkit.Bukkit.getOfflinePlayer(name)
    }

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("economyapi")
            .method("getBalance") { _, _, args -> economy(plugin).getBalance(offlinePlayerOf(args.getOrNull(0))) }
            .method("hasBalance") { _, _, args ->
                val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: 0.0
                economy(plugin).has(offlinePlayerOf(args.getOrNull(0)), amount)
            }
            .method("deposit") { _, _, args ->
                val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("deposit() expects an amount")
                val response = economy(plugin).depositPlayer(offlinePlayerOf(args.getOrNull(0)), amount)
                response.transactionSuccess()
            }
            .method("withdraw") { _, _, args ->
                val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("withdraw() expects an amount")
                val response = economy(plugin).withdrawPlayer(offlinePlayerOf(args.getOrNull(0)), amount)
                response.transactionSuccess()
            }
            .method("formatBalance") { _, _, args ->
                val amount = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0
                economy(plugin).format(amount)
            }
            .method("getCurrencyName") { _, _, args ->
                val amount = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0
                economy(plugin).currencyNamePlural()
            }
        r.registerType(type)

        r.registerGlobalFunction("getBalance") { _, args -> economy(plugin).getBalance(offlinePlayerOf(args.getOrNull(0))) }
        r.registerGlobalFunction("hasBalance") { _, args ->
            val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: 0.0
            economy(plugin).has(offlinePlayerOf(args.getOrNull(0)), amount)
        }
        r.registerGlobalFunction("depositBalance") { _, args ->
            val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("depositBalance() expects an amount")
            economy(plugin).depositPlayer(offlinePlayerOf(args.getOrNull(0)), amount).transactionSuccess()
        }
        r.registerGlobalFunction("withdrawBalance") { _, args ->
            val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("withdrawBalance() expects an amount")
            economy(plugin).withdrawPlayer(offlinePlayerOf(args.getOrNull(0)), amount).transactionSuccess()
        }
    }

    /** The "Economy" / "Vault" namespace object injected into every script's global scope. */
    fun namespaceValue(): WrappedObject = WrappedObject("economyapi", Unit)
}
