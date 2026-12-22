# EconomyAPI

The EconomyAPI lets LTLang scripts read and change player balances through whatever Vault-compatible economy plugin is installed on the server (such as EssentialsX Economy, CMI, or a dedicated economy plugin). LTLang does not implement its own currency — every call is forwarded to Vault's `Economy` service.

«Platform: Paper
API Type: Global Functions + Namespace
Source: `bridge/EconomyApi.kt` (object `EconomyApi`)»

Every function exists twice: as a bare global function (`getBalance(player)`) and as a method on an `economyapi` namespace object (`EconomyAPI.getBalance(player)`, if your script exposes the namespace under that name — check with your IDE/import setup). Both forms call the same code and behave identically; use whichever reads better in your script.

**Requires Vault, plus an installed economy plugin that registers a Vault `Economy` provider.** Without both, every function raises a runtime error the first time it is called.

---

## 1. How It Works

LTLang looks up Vault's registered `Economy` provider once and caches it. All balance operations are just friendly wrappers over that provider's API, so behaviour (decimal precision, negative balances, currency name) is whatever the underlying economy plugin implements — LTLang adds no rules of its own on top.

```
if isEconomyAvailable():
    print("Balance: " + formatBalance(getBalance(player)))
else:
    print("No economy plugin installed.")
```

### isEconomyAvailable()

Returns `true` if a Vault economy provider is currently registered, `false` otherwise. Safe to call even if no economy plugin is installed — it does not raise an error.

```
if not isEconomyAvailable():
    print("Economy features are disabled on this server.")
```

---

## 2. Reading Balances

### getBalance(player)

Returns a player's current balance as a decimal number.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player, player name, or OfflinePlayer-like value | Yes | The account to check. Accepts offline players — the name does not need to be online. |

```
var balance = getBalance(player)
print(balance)
```

### hasBalance(player, amount)

Returns whether a player has at least `amount`.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player or name | Yes | The account to check. |
| `amount` | Number | No | Amount to compare against. Defaults to `0`. |

```
if hasBalance(player, 100):
    print("Can afford it.")
```

---

## 3. Changing Balances

### depositBalance(player, amount)

Adds money to a player's balance. Returns `true` if the underlying economy plugin reported success.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player or name | Yes | The account to credit. |
| `amount` | Number | Yes | Amount to add. |

```
depositBalance(player, 50)
```

### withdrawBalance(player, amount)

Removes money from a player's balance. Returns `true` if the underlying economy plugin reported success. **Whether this allows a balance to go negative depends entirely on the installed economy plugin** — LTLang does not check `hasBalance` for you first.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player or name | Yes | The account to debit. |
| `amount` | Number | Yes | Amount to remove. |

```
if hasBalance(player, 50):
    withdrawBalance(player, 50)
else:
    player.sendMessage("Insufficient funds.")
```

### setBalance(player, amount)

Sets a player's balance to an exact value. There is no native "set" in Vault's API, so LTLang computes the difference from the current balance and deposits or withdraws it.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player or name | Yes | The account to change. |
| `amount` | Number | Yes | Target balance. |

```
setBalance(player, 1000)
```

If the amount is already equal to the current balance, this returns `true` immediately without calling the economy plugin.

### transferBalance(from, to, amount)

Moves money from one player to another: withdraws from `from`, then deposits into `to`. Returns `true` only if both halves succeed.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `from` | Player or name | Yes | Sender. |
| `to` | Player or name | Yes | Recipient. |
| `amount` | Number | Yes | Amount to transfer. |

```
transferBalance(sender, target, 25)
```

If `from` does not have `amount` available, the function returns `false` immediately and nothing is withdrawn or deposited. If the withdrawal succeeds but the deposit into `to` then fails (for example, the economy plugin rejects it for some reason), LTLang attempts to refund `from` by depositing the amount back, and the function still returns `false`.

---

## 4. Display

### formatBalance(amount)

Formats a number as currency using the economy plugin's own formatting rules (symbol, decimal places, thousands separators — whatever the provider implements).

```
print(formatBalance(1234.5))
```

### getCurrencyName()

Returns the plural currency name (for example `"Dollars"`).

```
print(getBalance(player) + " " + getCurrencyName())
```

### getCurrencyNameSingular()

Returns the singular currency name (for example `"Dollar"`).

```
if getBalance(player) == 1:
    print("1 " + getCurrencyNameSingular())
```

---

## 5. Complete Example: Shop Command

```
function shopCommand(sender, command):
    var price = 250

    if not isEconomyAvailable():
        sender.sendMessage("The shop is currently unavailable.")
        return false

    if not hasBalance(sender, price):
        sender.sendMessage("You need " + formatBalance(price) + " to buy this item.")
        return false

    withdrawBalance(sender, price)
    sender.getInventory().addItem("DIAMOND")
    sender.sendMessage("Purchased a diamond for " + formatBalance(price) + "!")

registerSlashCommand("shop", "Buys a diamond", "shopCommand")
setSlashCommandPlayerOnly("shop", true)
```

---

## 6. Jackpot Example: Full Shop and Payment System

This example combines balance checks, deposits, withdrawals, transfers, formatted messages, and admin balance controls across several commands.

```
// ---------- shop catalogue ----------
var shopItems = {
    "diamond": 250,
    "emerald": 100,
    "iron": 20,
    "gold": 35
}

// ---------- /balance ----------
function balanceCommand(sender, command):
    if not isEconomyAvailable():
        sender.sendMessage("Economy is not available on this server.")
        return false

    sender.sendMessage("Your balance: " + formatBalance(getBalance(sender)))

registerSlashCommand("balance", "Shows your balance", "balanceCommand")
setSlashCommandAliases("balance", ["bal", "money"])

// ---------- /pay ----------
function payCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /pay <player> <amount>")
        return false

    var targetName = command.getArgument(0)
    var amount = command.getArgument(1)
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    if target == sender:
        sender.sendMessage("You cannot pay yourself.")
        return false

    if not hasBalance(sender, amount):
        sender.sendMessage("You don't have " + formatBalance(amount) + ".")
        return false

    if transferBalance(sender, target, amount):
        sender.sendMessage("Sent " + formatBalance(amount) + " to " + targetName + ".")
        target.sendMessage("Received " + formatBalance(amount) + " from " + sender.getName() + ".")
        return true

    sender.sendMessage("The transfer failed. No money was moved.")
    return false

registerSlashCommand("pay", "Sends money to another player", "payCommand")
setSlashCommandPlayerOnly("pay", true)
addSlashCommandArgument("pay", "player", "string")
addSlashCommandArgument("pay", "amount", "number")

// ---------- /shop ----------
function shopListCommand(sender):
    sender.sendMessage("§6Available items:")

    for item in shopItems.keys():
        sender.sendMessage("§f" + item + " §7- " + formatBalance(shopItems.get(item)))

function shopBuyCommand(sender, itemName):
    if not shopItems.has(itemName):
        sender.sendMessage("Unknown item: " + itemName)
        return false

    var price = shopItems.get(itemName)

    if not hasBalance(sender, price):
        sender.sendMessage("You need " + formatBalance(price) + " for " + itemName + ".")
        return false

    withdrawBalance(sender, price)
    sender.getInventory().addItem(itemName.toUpperCase())
    sender.sendMessage("Bought " + itemName + " for " + formatBalance(price) + ".")
    return true

function shopCommand(sender, command):
    if command.arguments.size() < 1:
        shopListCommand(sender)
        return true

    var action = command.getArgument(0).toLowerCase()

    if action == "list":
        shopListCommand(sender)
        return true

    if action == "buy":
        if command.arguments.size() < 2:
            sender.sendMessage("Usage: /shop buy <item>")
            return false
        return shopBuyCommand(sender, command.getArgument(1).toLowerCase())

    sender.sendMessage("Usage: /shop <list|buy> [item]")
    return false

function shopSuggestions(player, args):
    if args.size() <= 1:
        return ["list", "buy"]
    return shopItems.keys()

registerSlashCommand("shop", "Server item shop", "shopCommand")
setSlashCommandPlayerOnly("shop", true)
setSlashCommandUsage("shop", "/shop <list|buy> [item]")
setSlashCommandTabCompleter("shop", "shopSuggestions")

// ---------- /eco (admin) ----------
function ecoCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /eco <give|take|set> <player> [amount]")
        return false

    var action = command.getArgument(0).toLowerCase()
    var targetName = command.getArgument(1)
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    if action == "give":
        var amount = command.getArgument(2)
        depositBalance(target, amount)
        sender.sendMessage("Gave " + formatBalance(amount) + " to " + targetName)
        target.sendMessage("You received " + formatBalance(amount) + " from an admin.")
        return true

    if action == "take":
        var amount = command.getArgument(2)
        withdrawBalance(target, amount)
        sender.sendMessage("Took " + formatBalance(amount) + " from " + targetName)
        return true

    if action == "set":
        var amount = command.getArgument(2)
        setBalance(target, amount)
        sender.sendMessage("Set " + targetName + "'s balance to " + formatBalance(amount))
        return true

    sender.sendMessage("Unknown action: " + action)
    return false

registerSlashCommand("eco", "Admin economy management", "ecoCommand")
setSlashCommandPermission("eco", "ltlang.admin")
addSlashCommandArgument("eco", "action", "string")
addSlashCommandArgument("eco", "player", "string")
addSlashCommandArgument("eco", "amount", "number")

// ---------- /baltop would require combining with DatabaseAPI or PlayerDataAPI, since
// Vault does not provide a built-in way to list every known balance ----------
```

Things to try:

```
/balance
/pay Steve 50
/shop
/shop buy diamond
/eco give Alex 500
/eco set Steve 0
```

---

## 7. Important Notes and Limitations

- This API does nothing on its own — it requires Vault and a separate economy plugin that registers a Vault `Economy` provider. Without one, every function except `isEconomyAvailable()` raises a runtime error.
- `withdrawBalance` does not check the balance first; whether it allows going negative is entirely up to the installed economy plugin.
- `setBalance` is implemented as a deposit or withdrawal of the difference — it is not a single atomic "set" operation, so in rare cases (concurrent changes to the same balance) the final amount could be affected by a race with another transaction.
- `transferBalance` attempts to refund the sender if the withdrawal succeeds but the deposit into the recipient fails, but this refund is a best-effort second call, not a guaranteed atomic rollback.
- There is no built-in function to list every player's balance (a leaderboard) — Vault does not expose this. Combine EconomyAPI with DatabaseAPI or PlayerDataAPI if you need to track and rank many players' balances yourself.
- Currency name and formatting come entirely from the installed economy plugin; LTLang does not define its own currency symbol or decimal rules.

---

## 8. Function Reference

| Function | Description |
|---|---|
| `isEconomyAvailable()` | Returns whether a Vault economy provider is registered. |
| `getBalance(player)` | Returns a player's balance. |
| `hasBalance(player, amount)` | Returns whether a player has at least `amount`. |
| `depositBalance(player, amount)` | Adds to a player's balance. |
| `withdrawBalance(player, amount)` | Removes from a player's balance. |
| `setBalance(player, amount)` | Sets a player's balance to an exact value. |
| `transferBalance(from, to, amount)` | Moves money between two players. |
| `formatBalance(amount)` | Formats a number as currency text. |
| `getCurrencyName()` | Returns the plural currency name. |
| `getCurrencyNameSingular()` | Returns the singular currency name. |

All of the above are also available as methods on the `economyapi` namespace object, with identical behaviour (for example `EconomyAPI.getBalance(player)`), except `isEconomyAvailable`, which is global-only.
