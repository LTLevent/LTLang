### Functions

LTLang provides built-in global functions for scripting, player management, server operations, scheduling, file handling, data conversion and integrations.

Output and Logging

Function| Description
"print(message)"| Prints a message to the console.
"log(message)"| Writes an informational log message.
"warn(message)"| Writes a warning message.
"error(message)"| Writes an error message.
"debug(message)"| Writes a debug message.

Type Conversion and Utilities

Function| Description
"type(value)"| Returns the type of a value.
"str(value)"| Converts a value to a string.
"int(value)"| Converts a value to an integer.
"float(value)"| Converts a value to a floating-point number.
"bool(value)"| Converts a value to a boolean.
"len(value)"| Returns the length of a value.
"range(start, stop, step)"| Generates a numeric range.
"random(min, max)"| Generates a random number.
"round(value, digits)"| Rounds a number.
"min(values)"| Returns the smallest value.
"max(values)"| Returns the largest value.
"abs(value)"| Returns the absolute value.
"clamp(value, min, max)"| Restricts a number to a specified range.

Player Management

Function| Description
"broadcast(message)"| Sends a message to all online players.
"send(player, message)"| Sends a message to a player.
"kick(player, reason)"| Kicks a player from the server.
"ban(player, reason)"| Bans a player.
"unban(player)"| Removes a player's ban.
"isOnline(player)"| Checks whether a player is online.
"getPlayer(name)"| Gets an online player by name.
"getPlayerByUUID(uuid)"| Gets an online player by UUID.
"getPlayers()"| Returns online players.

World Management

Function| Description
"getWorld(name)"| Gets a world by name.
"getWorlds()"| Returns the server's loaded worlds.

Commands

Function| Description
"execute(command)"| Executes a server command.
"dispatchCommand(sender, command)"| Executes a command as a specified sender.

Sound and Effects

Function| Description
"playSound(player, sound, volume, pitch)"| Plays a sound for a player.
"stopSound(player, sound)"| Stops a sound for a player.
"playEffect(location, effect)"| Plays an effect at a location.
"playParticle(location, particle, count)"| Spawns particles at a location.
"sendTitle(player, title, subtitle)"| Displays a title and subtitle.
"actionBar(player, message)"| Displays an action bar message.
"sendBossBar(player, title, progress)"| Displays a boss bar for a player.

Variables

Function| Description
"getPlayerVar(player, key)"| Gets a player-specific variable.
"setPlayerVar(player, key, value)"| Sets a player-specific variable.
"deletePlayerVar(player, key)"| Deletes a player-specific variable.
"getGlobalVar(key)"| Gets a global variable.
"setGlobalVar(key, value)"| Sets a global variable.
"deleteGlobalVar(key)"| Deletes a global variable.
"getServerVar(key)"| Gets a server variable.
"setServerVar(key, value)"| Sets a server variable.
"deleteServerVar(key)"| Deletes a server variable.
"getTempVar(key)"| Gets a temporary variable.
"setTempVar(key, value)"| Sets a temporary variable.
"deleteTempVar(key)"| Deletes a temporary variable.

Scheduling

Function| Description
"wait(duration)"| Waits for a specified duration.
"delay(duration, callback)"| Schedules a callback after a delay.
"repeat(interval, callback)"| Repeatedly executes a callback.
"runAsync(callback)"| Executes code asynchronously.
"runSync(callback)"| Executes code synchronously on the main server thread.
"createTask(callback)"| Creates a scheduled task.
"cancelTask(task)"| Cancels a scheduled task.

Server Information

Function| Description
"getTPS()"| Returns the server's TPS.
"getOnlineCount()"| Returns the number of online players.
"getMaxPlayers()"| Returns the maximum player count.
"getServerName()"| Returns the server name.
"getServerVersion()"| Returns the server version.
"getPlugin(name)"| Gets a loaded plugin by name.
"isPluginEnabled(name)"| Checks whether a plugin is enabled.

JSON and YAML

Function| Description
"jsonParse(text)"| Parses JSON text into a value.
"jsonStringify(value)"| Converts a value into JSON text.
"yamlParse(text)"| Parses YAML text into a value.
"yamlStringify(value)"| Converts a value into YAML text.

File Operations

Function| Description
"readFile(path)"| Reads a file.
"writeFile(path, content)"| Writes content to a file.
"appendFile(path, content)"| Appends content to a file.
"listFiles(path)"| Lists files in a directory.
"fileExists(path)"| Checks whether a file exists.
"deleteFile(path)"| Deletes a file.
"createDirectory(path)"| Creates a directory.

Integrations

Function| Description
"isProtocolLibEnabled()"| Checks whether ProtocolLib is available.
"isInRegion(player, region)"| Checks whether a player is inside a WorldGuard region.
"placeholder(player, text)"| Parses PlaceholderAPI placeholders.

Economy

Function| Description
"getBalance(player)"| Gets a player's economy balance.
"hasBalance(player, amount)"| Checks whether a player has enough money.
"deposit(player, amount)"| Deposits money into a player's account.
"withdraw(player, amount)"| Withdraws money from a player's account.
"formatBalance(amount)"| Formats an economy amount.

Scoreboard

Function| Description
"createScoreboard(player, title)"| Creates a scoreboard for a player.
"setScoreboardTitle(player, title)"| Changes the scoreboard title.
"setScoreboardLine(player, line, text)"| Sets a scoreboard line.
"removeScoreboardLine(player, line)"| Removes a scoreboard line.
"clearScoreboard(player)"| Clears a player's scoreboard.

BossBar

Function| Description
"createBossBar(title, color, style)"| Creates a boss bar.
"setBossBarTitle(bossbar, title)"| Changes the boss bar title.
"setBossBarProgress(bossbar, progress)"| Changes the boss bar progress.
"addBossBarPlayer(bossbar, player)"| Adds a player to a boss bar.
"removeBossBarPlayer(bossbar, player)"| Removes a player from a boss bar.
"removeBossBar(bossbar)"| Removes a boss bar.

TabList

Function| Description
"setTabHeader(player, header)"| Sets the tab list header.
"setTabFooter(player, footer)"| Sets the tab list footer.
"setTabName(player, name)"| Changes a player's tab list name.

HTTP

Function| Description
"httpGet(url)"| Sends an HTTP GET request.
"httpPost(url, body)"| Sends an HTTP POST request.
"httpPut(url, body)"| Sends an HTTP PUT request.
"httpPatch(url, body)"| Sends an HTTP PATCH request.
"httpDelete(url)"| Sends an HTTP DELETE request.
"httpRequest(method, url)"| Sends a customizable HTTP request.
"httpHead(url)"| Sends an HTTP HEAD request.
"httpOptions(url)"| Sends an HTTP OPTIONS request.
"httpGetAsync(url, callback)"| Sends an asynchronous GET request.
"httpPostAsync(url, body, callback)"| Sends an asynchronous POST request.
"httpSetHeader(request, key, value)"| Sets a request header.
"httpSetHeaders(request, headers)"| Sets multiple request headers.
"httpSetBody(request, body)"| Sets the request body.
"httpSetTimeout(request, timeout)"| Sets the request timeout.
"httpSetContentType(request, type)"| Sets the request content type.
"httpSend(request)"| Sends a configured request.
"httpGetStatus(response)"| Gets the HTTP response status.
"httpGetBody(response)"| Gets the response body.
"httpGetHeaders(response)"| Gets the response headers.
"httpParseJSON(response)"| Parses the response body as JSON.
"httpDownload(url, path)"| Downloads content to a file.
"httpUpload(url, path)"| Uploads a file.
"httpCreateRequest(method, url)"| Creates an HTTP request object.

Usage Examples

Player Management

var player = getPlayer("Steve")

if player != null:
    send(player, "Welcome to the server!")

Loops

for player in getPlayers():
    send(player, "Server announcement!")

Variables

setPlayerVar(player, "coins", 100)

var coins = getPlayerVar(player, "coins")
print(coins)

Scheduling

delay(5, lambda:
    broadcast("Five seconds have passed!")
)

HTTP Requests

var response = httpGet("https://example.com")
print(httpGetStatus(response))
print(httpGetBody(response))

JSON

var data = jsonParse("{\"name\":\"Steve\"}")
print(data)

File Operations

writeFile("data.txt", "Hello from LTLang!")
var content = readFile("data.txt")
print(content)

Economy

if hasBalance(player, 100):
    withdraw(player, 100)
    send(player, "Purchase successful!")
else:
    send(player, "Not enough money!")
