# DatabaseAPI

The DatabaseAPI lets LTLang scripts store and query data in a local SQLite database file. A script creates a `database` handle, connects it to a `.db` file inside the plugin's data folder, and then runs raw SQL or uses convenience methods for common operations (insert, update, delete, upsert, count, exists).

«Platform: Paper
API Type: Global Function + Object Type
Source: `bridge/DatabaseApi.kt` (object `DatabaseApi`)»

Only one function, `database()`, is global. Everything else is a method on the `database` object it returns. The backing engine is SQLite (via JDBC), so all SQL passed to this API must be SQLite-compatible.

---

## 1. How It Works

```
var db = database()
db.connect("players.db")
db.createTable("stats", "name TEXT PRIMARY KEY, kills INTEGER, deaths INTEGER")

db.insert("stats", {"name": "Steve", "kills": 0, "deaths": 0})

var row = db.get("stats", "name = 'Steve'")
print(row.get("kills"))
```

`database()` creates a handle with no connection. `connect(path)` opens (and creates, if missing) a SQLite file relative to the plugin's data folder, or at an absolute path if one is given. Every other method requires the handle to be connected first, or raises a runtime error — **except** that if the current handle was never connected, the API transparently falls back to the very first handle any script connected during this server session (see section 8, "Shared Connection Fallback"). This means a second `database()` handle in the same script, or in another script, can read and write the same data without calling `connect` itself, which is convenient but also a surprise if you expect each handle to be isolated.

---

## 2. Connecting

### database()

Creates a new, disconnected `database` handle. Takes no arguments.

```
var db = database()
```

### connect(path)

Opens a SQLite connection to a file.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `path` | String | No | File path. Relative paths resolve inside the plugin's data folder; absolute paths are used as-is. Defaults to `"database.db"`. |

```
db.connect("economy.db")
```

Parent directories are created automatically. The first handle any script connects during the server's lifetime becomes the shared fallback connection used by any other handle that is never explicitly connected (see section 8).

### disconnect()

Closes the connection and clears it from the handle. Subsequent calls on this handle will raise an error (or fall back to the shared connection, if one exists) until `connect` is called again.

```
db.disconnect()
```

### isConnected()

Returns `true` if this handle currently holds an open connection (does **not** check the shared fallback).

```
if not db.isConnected():
    db.connect("database.db")
```

---

## 3. Raw SQL

### execute(sql)

Runs a SQL statement that does not return rows (`CREATE TABLE`, `ALTER TABLE`, etc. — for `INSERT`/`UPDATE`/`DELETE` prefer the dedicated methods below, which handle parameter binding for you).

```
db.execute("CREATE INDEX idx_kills ON stats(kills)")
```

### query(sql)

Runs a SQL `SELECT` and returns every row as an array of maps, one map per row, keyed by column name.

```
var rows = db.query("SELECT * FROM stats ORDER BY kills DESC LIMIT 10")

for row in rows:
    print(row.get("name") + ": " + row.get("kills"))
```

### queryOne(sql)

Same as `query`, but returns only the first row (as a map), or `null` if the query returned nothing.

```
var top = db.queryOne("SELECT * FROM stats ORDER BY kills DESC LIMIT 1")
```

**Neither `execute`, `query` nor `queryOne` binds parameters for you.** Values you interpolate into the SQL string yourself are not escaped. Prefer `insert`/`update`/`get`/`count`/`exists` below when the data comes from user input, since those bind values safely; if you must build raw SQL from user input, sanitize it yourself first.

---

## 4. Tables

### createTable(name, schema)

Creates a table if it does not already exist.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Table name. |
| `schema` | String | Yes | Column definitions exactly as they would appear inside `CREATE TABLE name (...)`, e.g. `"id INTEGER PRIMARY KEY, name TEXT"`. |

```
db.createTable("warps", "name TEXT PRIMARY KEY, world TEXT, x REAL, y REAL, z REAL")
```

### dropTable(name)

Drops a table if it exists. Does nothing if it does not.

```
db.dropTable("temp_data")
```

### tableExists(name)

Returns `true` if a table with that name exists.

```
if not db.tableExists("warps"):
    db.createTable("warps", "name TEXT PRIMARY KEY, world TEXT, x REAL, y REAL, z REAL")
```

### getTables()

Returns an array of all table names in the database.

```
for table in db.getTables():
    print(table)
```

### getColumns(name)

Returns an array of column names for a table.

```
for column in db.getColumns("warps"):
    print(column)
```

---

## 5. Reading and Writing Rows

### insert(table, data)

Inserts one row. `data` is a map of column name to value.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `table` | String | Yes | Table name. |
| `data` | Map | Yes | Column values to insert. |

```
db.insert("stats", {"name": "Alex", "kills": 0, "deaths": 0})
```

### get(table, condition)

Returns the first matching row as a map, or `null` if nothing matched.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `table` | String | Yes | Table name. |
| `condition` | String | No | Raw SQL `WHERE` clause (without the word `WHERE`). Defaults to `"1=1"` (matches everything, returning an arbitrary first row). |

```
var row = db.get("stats", "name = 'Alex'")

if row != null:
    print(row.get("kills"))
```

### update(table, data, condition)

Updates matching rows. Returns the number of rows affected.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `table` | String | Yes | Table name. |
| `data` | Map | Yes | Column values to set. |
| `condition` | String | No | Raw SQL `WHERE` clause. Defaults to `"1=1"` — **omitting this updates every row in the table.** |

```
var affected = db.update("stats", {"kills": 5}, "name = 'Alex'")
print(affected + " row(s) updated")
```

### upsert(table, data, conflictColumn)

Inserts a row, or updates it if a row with the same value in `conflictColumn` already exists (SQLite `ON CONFLICT ... DO UPDATE`).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `table` | String | Yes | Table name. |
| `data` | Map | Yes | Column values. |
| `conflictColumn` | String | Yes | Column with a `UNIQUE`/`PRIMARY KEY` constraint to detect conflicts on. |

```
db.upsert("stats", {"name": "Alex", "kills": 10, "deaths": 2}, "name")
```

`conflictColumn` must have a uniqueness constraint in the table's schema, or SQLite will reject the statement.

### delete(table, condition)

Deletes matching rows. Returns the number of rows deleted.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `table` | String | Yes | Table name. |
| `condition` | String | No | Raw SQL `WHERE` clause. Defaults to `"1=1"` — **omitting this deletes every row in the table.** |

```
db.delete("stats", "name = 'Alex'")
```

### count(table, condition) / exists(table, condition)

`count` returns the number of matching rows; `exists` returns whether at least one row matches.

```
var total = db.count("stats", "kills > 10")
var hasAny = db.exists("stats", "name = 'Alex'")
```

Both default `condition` to `"1=1"` if omitted.

### lastInsertId()

Returns the SQLite `rowid` of the most recent insert on this connection.

```
db.insert("warps", {"name": "spawn", "world": "world", "x": 0, "y": 64, "z": 0})
print(db.lastInsertId())
```

---

## 6. Transactions

### beginTransaction()

Turns off auto-commit, so subsequent statements are grouped until `commit()` or `rollback()`.

```
db.beginTransaction()
```

### commit()

Commits the pending statements and restores auto-commit mode.

```
db.commit()
```

### rollback()

Discards the pending statements and restores auto-commit mode.

```
db.rollback()
```

```
db.beginTransaction()

try:
    db.update("stats", {"kills": db.get("stats", "name = 'Alex'").get("kills") + 1}, "name = 'Alex'")
    db.commit()
except:
    db.rollback()
```

---

## 7. Complete Example: Player Stats

```
var db = database()
db.connect("playerstats.db")
db.createTable("stats", "uuid TEXT PRIMARY KEY, name TEXT, kills INTEGER, deaths INTEGER")

function recordKill(killer, victim):
    var killerUuid = killer.getUniqueId()
    var victimUuid = victim.getUniqueId()

    if not db.exists("stats", "uuid = '" + killerUuid + "'"):
        db.insert("stats", {"uuid": killerUuid, "name": killer.getName(), "kills": 0, "deaths": 0})

    if not db.exists("stats", "uuid = '" + victimUuid + "'"):
        db.insert("stats", {"uuid": victimUuid, "name": victim.getName(), "kills": 0, "deaths": 0})

    var killerRow = db.get("stats", "uuid = '" + killerUuid + "'")
    db.update("stats", {"kills": killerRow.get("kills") + 1}, "uuid = '" + killerUuid + "'")

    var victimRow = db.get("stats", "uuid = '" + victimUuid + "'")
    db.update("stats", {"deaths": victimRow.get("deaths") + 1}, "uuid = '" + victimUuid + "'")

on_player_death(player, deathMessage, killer):
    if killer != null:
        recordKill(killer, player)
```

---

## 8. Jackpot Example: Economy and Leaderboard System

This example combines connecting and seeding a database, per-player upserts, transactions, raw queries for a leaderboard, and commands that read and write through the API.

```
// ---------- connection ----------
var econDb = database()
econDb.connect("economy.db")
econDb.createTable("accounts", "uuid TEXT PRIMARY KEY, name TEXT, balance REAL DEFAULT 0")
econDb.createTable("transactions", "id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT, amount REAL, reason TEXT, timestamp INTEGER")

// ---------- helpers ----------
function ensureAccount(player):
    var uuid = player.getUniqueId()

    if not econDb.exists("accounts", "uuid = '" + uuid + "'"):
        econDb.insert("accounts", {"uuid": uuid, "name": player.getName(), "balance": 100.0})

function getBalance(player):
    ensureAccount(player)
    var row = econDb.get("accounts", "uuid = '" + player.getUniqueId() + "'")
    return row.get("balance")

function logTransaction(player, amount, reason):
    econDb.insert("transactions", {
        "uuid": player.getUniqueId(),
        "amount": amount,
        "reason": reason,
        "timestamp": currentTimeMillis()
    })

function deposit(player, amount, reason):
    ensureAccount(player)
    econDb.beginTransaction()

    var current = getBalance(player)
    econDb.update("accounts", {"balance": current + amount}, "uuid = '" + player.getUniqueId() + "'")
    logTransaction(player, amount, reason)

    econDb.commit()

function withdraw(player, amount, reason):
    ensureAccount(player)
    var current = getBalance(player)

    if current < amount:
        return false

    econDb.beginTransaction()
    econDb.update("accounts", {"balance": current - amount}, "uuid = '" + player.getUniqueId() + "'")
    logTransaction(player, -amount, reason)
    econDb.commit()

    return true

// ---------- join handling ----------
on_join(player, joinMessage):
    ensureAccount(player)

// ---------- /balance ----------
function balanceCommand(sender, command):
    sender.sendMessage("Your balance: " + getBalance(sender))

registerSlashCommand("balance", "Shows your balance", "balanceCommand")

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

    if withdraw(sender, amount, "payment to " + targetName):
        deposit(target, amount, "payment from " + sender.getName())
        sender.sendMessage("Sent " + amount + " to " + targetName)
        target.sendMessage("Received " + amount + " from " + sender.getName())
        return true

    sender.sendMessage("Insufficient balance.")
    return false

registerSlashCommand("pay", "Sends money to another player", "payCommand")
setSlashCommandPlayerOnly("pay", true)
addSlashCommandArgument("pay", "player", "string")
addSlashCommandArgument("pay", "amount", "number")

// ---------- /baltop ----------
function baltopCommand(sender, command):
    var rows = econDb.query("SELECT name, balance FROM accounts ORDER BY balance DESC LIMIT 10")

    sender.sendMessage("§6Top balances:")
    var rank = 1

    for row in rows:
        sender.sendMessage(rank + ". " + row.get("name") + " - " + row.get("balance"))
        rank = rank + 1

registerSlashCommand("baltop", "Shows the balance leaderboard", "baltopCommand")

// ---------- /history ----------
function historyCommand(sender, command):
    var rows = econDb.query(
        "SELECT amount, reason, timestamp FROM transactions WHERE uuid = '" + sender.getUniqueId() +
        "' ORDER BY timestamp DESC LIMIT 5"
    )

    sender.sendMessage("§6Recent transactions:")

    for row in rows:
        sender.sendMessage(row.get("amount") + " - " + row.get("reason"))

registerSlashCommand("history", "Shows your recent transactions", "historyCommand")
setSlashCommandPlayerOnly("history", true)

// ---------- /eco (admin) ----------
function ecoCommand(sender, command):
    if command.arguments.size() < 3:
        sender.sendMessage("Usage: /eco <give|take|set> <player> <amount>")
        return false

    var action = command.getArgument(0).toLowerCase()
    var targetName = command.getArgument(1)
    var amount = command.getArgument(2)
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    if action == "give":
        deposit(target, amount, "admin grant by " + sender.getName())
        sender.sendMessage("Gave " + amount + " to " + targetName)
        return true

    if action == "take":
        withdraw(target, amount, "admin deduction by " + sender.getName())
        sender.sendMessage("Took " + amount + " from " + targetName)
        return true

    if action == "set":
        ensureAccount(target)
        econDb.update("accounts", {"balance": amount}, "uuid = '" + target.getUniqueId() + "'")
        sender.sendMessage("Set " + targetName + "'s balance to " + amount)
        return true

    sender.sendMessage("Unknown action: " + action)
    return false

registerSlashCommand("eco", "Admin economy management", "ecoCommand")
setSlashCommandPermission("eco", "ltlang.admin")
addSlashCommandArgument("eco", "action", "string")
addSlashCommandArgument("eco", "player", "string")
addSlashCommandArgument("eco", "amount", "number")
```

Things to try:

```
/balance
/pay Steve 25
/baltop
/history
/eco give Alex 500
/eco set Steve 1000
```

---

## 9. Shared Connection Fallback

When any method other than `connect`, `disconnect`, or `isConnected` is called on a handle that has never been connected, the API uses the connection from the **first handle any script connected during this server session**, instead of raising an error. This means:

- The first `database()` call anywhere followed by `connect()` establishes the session-wide fallback.
- A second script that calls `database()` but never calls `connect()` will silently read and write through that same first connection, to whatever file it points at.
- If no handle has ever been connected yet, calling a method before any `connect()` raises `"Database is not connected; call database.connect(path) first"`.

This is convenient for sharing one database across multiple scripts without passing the handle around, but it also means forgetting `connect()` does not fail loudly if another script already connected one — it quietly uses that one instead. Always call `connect()` explicitly if your script must guarantee it is writing to its own file.

---

## 10. Important Notes and Limitations

- The engine is SQLite. SQL must be SQLite syntax; features from other database engines (window functions vary, stored procedures, etc.) are not guaranteed to work.
- `execute`, `query` and `queryOne` do not bind parameters. Any value you interpolate into these SQL strings yourself is not escaped — build conditions carefully when they include player-supplied text.
- `update` and `delete` default their `condition` to `"1=1"` when omitted, which affects **every row in the table**. Always pass a condition unless that is actually what you want.
- `upsert`'s `conflictColumn` must have a `UNIQUE` or `PRIMARY KEY` constraint in the table schema, or the underlying `ON CONFLICT` clause will fail.
- Integer columns come back as whole numbers (longs) through `query`/`queryOne`/`get`; other SQLite types pass through largely unchanged.
- See section 9 above for the shared-connection fallback behaviour — it is easy to rely on accidentally.

---

## 11. Function Reference

| Function | Description |
|---|---|
| `database()` | Creates a new, disconnected database handle. |

## 12. Object Reference: database

| Method | Description |
|---|---|
| `connect(path)` | Opens a SQLite connection to a file. |
| `disconnect()` | Closes the connection. |
| `isConnected()` | Returns whether this handle has an open connection. |
| `execute(sql)` | Runs a SQL statement with no result rows. |
| `query(sql)` | Runs a `SELECT` and returns all rows as an array of maps. |
| `queryOne(sql)` | Runs a `SELECT` and returns only the first row, or `null`. |
| `createTable(name, schema)` | Creates a table if missing. |
| `dropTable(name)` | Drops a table if it exists. |
| `tableExists(name)` | Returns whether a table exists. |
| `getTables()` | Returns all table names. |
| `getColumns(name)` | Returns a table's column names. |
| `insert(table, data)` | Inserts one row. |
| `get(table, condition)` | Returns the first matching row, or `null`. |
| `update(table, data, condition)` | Updates matching rows; returns rows affected. |
| `upsert(table, data, conflictColumn)` | Inserts or updates on conflict. |
| `delete(table, condition)` | Deletes matching rows; returns rows affected. |
| `count(table, condition)` | Returns the number of matching rows. |
| `exists(table, condition)` | Returns whether any row matches. |
| `lastInsertId()` | Returns the rowid of the last insert. |
| `beginTransaction()` | Disables auto-commit. |
| `commit()` | Commits pending statements. |
| `rollback()` | Discards pending statements. |
