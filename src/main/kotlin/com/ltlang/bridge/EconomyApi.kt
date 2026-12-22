package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.RuntimeError
import net.milkbowl.vault.economy.Economy
import org.bukkit.OfflinePlayer

object EconomyApi {

    private var cached: Economy? = null

    private fun economy(plugin: LTLangPlugin): Economy {
        cached?.let { return it }
        val provider = plugin.server.servicesManager.getRegistration(Economy::class.java)
            ?: throw RuntimeError("EconomyAPI requires Vault and an economy plugin to be installed")
        cached = provider.provider
        return provider.provider
    }

    private fun offlinePlayer(value: Any?): OfflinePlayer {
        GlobalFunctions.resolvePlayer(value)?.let { return it }
        val name = value?.toString() ?: throw RuntimeError("Expected a player or player name")
        @Suppress("DEPRECATION")
        return org.bukkit.Bukkit.getOfflinePlayer(name)
    }

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("economyapi")
            .method("getBalance") { _, _, args -> economy(plugin).getBalance(offlinePlayer(args.getOrNull(0))) }
            .method("hasBalance") { _, _, args ->
                val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: 0.0
                economy(plugin).has(offlinePlayer(args.getOrNull(0)), amount)
            }
            .method("deposit") { _, _, args ->
                val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("deposit() expects an amount")
                val response = economy(plugin).depositPlayer(offlinePlayer(args.getOrNull(0)), amount)
                response.transactionSuccess()
            }
            .method("withdraw") { _, _, args ->
                val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("withdraw() expects an amount")
                val response = economy(plugin).withdrawPlayer(offlinePlayer(args.getOrNull(0)), amount)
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
            .method("getCurrencyNameSingular") { _, _, _ -> economy(plugin).currencyNameSingular() }
            .method("transfer") { _, _, args ->
                val from = offlinePlayer(args.getOrNull(0))
                val to = offlinePlayer(args.getOrNull(1))
                val amount = (args.getOrNull(2) as? Number)?.toDouble() ?: throw RuntimeError("transfer() expects an amount")
                val eco = economy(plugin)
                if (!eco.has(from, amount)) return@method false
                val withdrawn = eco.withdrawPlayer(from, amount).transactionSuccess()
                if (!withdrawn) return@method false
                val deposited = eco.depositPlayer(to, amount).transactionSuccess()
                if (!deposited) eco.depositPlayer(from, amount)
                deposited
            }
            .method("setBalance") { _, _, args ->
                val target = offlinePlayer(args.getOrNull(0))
                val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("setBalance() expects an amount")
                val eco = economy(plugin)
                val current = eco.getBalance(target)
                val diff = amount - current
                if (diff > 0) eco.depositPlayer(target, diff).transactionSuccess()
                else if (diff < 0) eco.withdrawPlayer(target, -diff).transactionSuccess()
                else true
            }
        r.registerType(type)

        r.registerGlobalFunction("getBalance") { _, args -> economy(plugin).getBalance(offlinePlayer(args.getOrNull(0))) }
        r.registerGlobalFunction("hasBalance") { _, args ->
            val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: 0.0
            economy(plugin).has(offlinePlayer(args.getOrNull(0)), amount)
        }
        r.registerGlobalFunction("depositBalance") { _, args ->
            val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("depositBalance() expects an amount")
            economy(plugin).depositPlayer(offlinePlayer(args.getOrNull(0)), amount).transactionSuccess()
        }
        r.registerGlobalFunction("withdrawBalance") { _, args ->
            val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("withdrawBalance() expects an amount")
            economy(plugin).withdrawPlayer(offlinePlayer(args.getOrNull(0)), amount).transactionSuccess()
        }
        r.registerGlobalFunction("transferBalance") { _, args ->
            val from = offlinePlayer(args.getOrNull(0))
            val to = offlinePlayer(args.getOrNull(1))
            val amount = (args.getOrNull(2) as? Number)?.toDouble() ?: throw RuntimeError("transferBalance() expects an amount")
            val eco = economy(plugin)
            if (!eco.has(from, amount)) return@registerGlobalFunction false
            val withdrawn = eco.withdrawPlayer(from, amount).transactionSuccess()
            if (!withdrawn) return@registerGlobalFunction false
            val deposited = eco.depositPlayer(to, amount).transactionSuccess()
            if (!deposited) eco.depositPlayer(from, amount)
            deposited
        }
        r.registerGlobalFunction("setBalance") { _, args ->
            val target = offlinePlayer(args.getOrNull(0))
            val amount = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("setBalance() expects an amount")
            val eco = economy(plugin)
            val current = eco.getBalance(target)
            val diff = amount - current
            if (diff > 0) eco.depositPlayer(target, diff).transactionSuccess()
            else if (diff < 0) eco.withdrawPlayer(target, -diff).transactionSuccess()
            else true
        }
        r.registerGlobalFunction("getCurrencyNameSingular") { _, _ -> economy(plugin).currencyNameSingular() }
        r.registerGlobalFunction("isEconomyAvailable") { _, _ ->
            runCatching { economy(plugin); true }.getOrDefault(false)
        }
        r.registerGlobalFunction("formatBalance") { _, args ->
            val amount = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0
            economy(plugin).format(amount)
        }
        r.registerGlobalFunction("getCurrencyName") { _, _ -> economy(plugin).currencyNamePlural() }
    }

    fun namespaceValue(): WrappedObject = WrappedObject("economyapi", Unit)
}
