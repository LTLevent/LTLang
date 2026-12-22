# FileAPI

The FileAPI lets LTLang scripts read, write, copy, move, rename, list and inspect files and directories inside the plugin's data folder.

«Platform: Paper
API Type: Global Functions
Source: `bridge/FileApi.kt` (object `FileApi`)»

All functions are global. Every path, no matter how it's written, is resolved and locked relative to the plugin's data folder — there is no way to read or write files anywhere else on the server through this API.

---

## 1. How It Works

```
if not fileExists("scores.txt"):
    fileWrite("scores.txt", "")

fileAppend("scores.txt", "Steve: 100\n")

var content = fileRead("scores.txt")
print(content)
```

Every function takes a path as its first (or only) string argument. All paths are resolved relative to the plugin's data folder (usually `plugins/LTLang/`). A path that resolves outside that folder — including via `../` segments — raises `"Path '...' is outside the plugin's data folder"`.

---

## 2. Reading and Writing Whole Files

### fileRead(path)

Reads an entire file as a UTF-8 string. Raises an error if the file does not exist.

```
var text = fileRead("notes.txt")
```

### fileWrite(path, content)

Overwrites (or creates) a file with the given content. Creates parent directories automatically.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `path` | String | Yes | File path. |
| `content` | String | No | Text to write. Defaults to an empty string. |

```
fileWrite("settings.txt", "enabled=true")
```

### fileAppend(path, content)

Appends to the end of a file, creating it (and parent directories) if it does not exist.

```
fileAppend("log.txt", "Server started\n")
```

### fileReadLines(path)

Reads a file and returns its lines as an array of strings. **Limited to files up to 8 MiB** — larger files raise an error rather than being read.

```
for line in fileReadLines("names.txt"):
    print(line)
```

### fileWriteLines(path, lines)

Writes an array of strings to a file, one per line, joined with the platform's line separator. Overwrites any existing content. Returns `true`.

```
fileWriteLines("names.txt", ["Alice", "Bob", "Carol"])
```

---

## 3. Checking and Inspecting

### fileExists(path)

Returns `true` if a file or directory exists at the path.

```
if fileExists("config/custom.yml"):
    print("Custom config found.")
```

### fileIsDirectory(path)

Returns `true` if the path exists and is a directory.

```
if fileIsDirectory("data"):
    print("data is a folder.")
```

### fileIsEmpty(path)

For a directory, returns whether it has no entries. For a file, returns whether its size is zero. Raises an error if the path does not exist at all.

```
if fileIsEmpty("queue"):
    print("Nothing queued.")
```

### fileSize(path)

Returns the file size in bytes, or `null` if the path does not exist. Raises an error only if `path` itself is missing as an argument, not if the file is missing.

```
var size = fileSize("database.db")

if size != null:
    print(size + " bytes")
```

### fileLastModified(path)

Returns the last-modified time as Unix seconds (not milliseconds), or `null` if the path does not exist.

```
var modified = fileLastModified("config.yml")
```

### fileExtension(path)

Returns the file's extension in lowercase, without the dot, or an empty string if there is none.

```
print(fileExtension("script.LT"))   // "lt"
```

### fileAbsolutePath(path)

Returns the resolved absolute path on disk (still confined to the plugin's data folder; this does not escape the sandbox, it just shows where the path points).

```
print(fileAbsolutePath("config.yml"))
```

---

## 4. Listing

### fileList(path)

Returns an array of entry names (files and directories, not recursive) directly inside a directory. Returns an empty array if the path is not a valid directory.

```
for name in fileList("scripts"):
    print(name)
```

### fileListRecursive(path)

Returns an array of **relative file paths** (using `/` separators) for every file nested anywhere under a directory, excluding directories themselves. Returns an empty array if the path is not a directory.

```
for relativePath in fileListRecursive("data"):
    print(relativePath)
```

---

## 5. Creating, Copying, Moving, Deleting

### fileMakeDirectory(path)

Creates a directory, including any missing parent directories. Returns `true` if the directory now exists (including if it already existed).

```
fileMakeDirectory("backups/2026")
```

### fileCopy(source, destination)

Copies a file, overwriting the destination if it exists. Raises an error if `source` is not a file (does not copy directories). Creates destination parent directories automatically. Returns `true`.

```
fileCopy("config.yml", "backups/config-backup.yml")
```

### fileMove(source, destination)

Moves (renames across directories) a file or directory, overwriting the destination if it exists. Raises an error if `source` does not exist. Returns `true`.

```
fileMove("temp/draft.txt", "final/draft.txt")
```

### fileRename(path, newName)

Renames a file or directory in place (within the same parent directory — `newName` is just a name, not a path). Returns `true`/`false` depending on whether the underlying rename succeeded. Raises an error if `path` does not exist.

```
fileRename("old-name.txt", "new-name.txt")
```

### fileDelete(path)

Deletes a single file (or an empty directory). Returns `false` if the path does not exist or the delete failed (for example, a non-empty directory) rather than raising an error.

```
fileDelete("temp.txt")
```

### fileDeleteDirectory(path)

Deletes a directory and everything inside it recursively. Raises an error if `path` is not a directory. Returns `true`/`false` depending on whether every file was deleted.

```
fileDeleteDirectory("cache")
```

**There is no confirmation step** — `fileDeleteDirectory` removes everything inside immediately once called.

---

## 6. Complete Example: Simple Log Rotation

```
function rotateLogIfLarge(path, maxBytes):
    var size = fileSize(path)

    if size != null and size > maxBytes:
        var timestamp = currentTimeMillis()
        fileMove(path, "logs/archive-" + timestamp + ".log")
        fileWrite(path, "")

on_server_start():
    fileMakeDirectory("logs/archive")
    rotateLogIfLarge("logs/current.log", 5 * 1024 * 1024)
```

---

## 7. Jackpot Example: Per-Player Note Files and a Backup System

This example combines reading/writing per-player text files, directory listing, size checks, copying for backups, and a cleanup command, all wired through commands.

```
// ---------- helpers ----------
function notesPath(player):
    return "notes/" + player.getUniqueId() + ".txt"

function ensureNotesDir():
    if not fileIsDirectory("notes"):
        fileMakeDirectory("notes")

// ---------- /note add ----------
function noteAddCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /note add <text>")
        return false

    ensureNotesDir()

    var text = command.getFullText().replace("note add ", "")
    var path = notesPath(sender)

    fileAppend(path, text + "\n")
    sender.sendMessage("Note saved.")
    return true

// ---------- /note list ----------
function noteListCommand(sender, command):
    var path = notesPath(sender)

    if not fileExists(path):
        sender.sendMessage("You have no notes.")
        return true

    var lines = fileReadLines(path)
    var index = 1

    for line in lines:
        if line != "":
            sender.sendMessage(index + ". " + line)
            index = index + 1

    return true

// ---------- /note clear ----------
function noteClearCommand(sender, command):
    var path = notesPath(sender)

    if fileExists(path):
        fileWrite(path, "")
        sender.sendMessage("Notes cleared.")
    else:
        sender.sendMessage("You have no notes.")

    return true

function noteCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /note <add|list|clear> [text]")
        return false

    var action = command.getArgument(0).toLowerCase()

    if action == "add":
        return noteAddCommand(sender, command)
    if action == "list":
        return noteListCommand(sender, command)
    if action == "clear":
        return noteClearCommand(sender, command)

    sender.sendMessage("Unknown action: " + action)
    return false

registerSlashCommand("note", "Manages your personal notes", "noteCommand")
setSlashCommandPlayerOnly("note", true)
setSlashCommandUsage("note", "/note <add|list|clear> [text]")

// ---------- admin backup tools ----------
function backupCommand(sender, command):
    var timestamp = currentTimeMillis()
    var backupDir = "backups/" + timestamp

    fileMakeDirectory(backupDir)

    if fileIsDirectory("notes"):
        for name in fileList("notes"):
            fileCopy("notes/" + name, backupDir + "/" + name)

    sender.sendMessage("Backed up notes to " + backupDir)
    return true

registerSlashCommand("backup", "Backs up all player notes", "backupCommand")
setSlashCommandPermission("backup", "ltlang.admin")

function backupListCommand(sender, command):
    if not fileIsDirectory("backups"):
        sender.sendMessage("No backups yet.")
        return true

    for name in fileList("backups"):
        var count = fileList("backups/" + name).size()
        sender.sendMessage(name + " - " + count + " file(s)")

    return true

registerSlashCommand("backuplist", "Lists available backups", "backupListCommand")
setSlashCommandPermission("backuplist", "ltlang.admin")

function backupCleanCommand(sender, command):
    if not fileIsDirectory("backups"):
        sender.sendMessage("No backups to clean.")
        return true

    var oneWeekAgoSeconds = (currentTimeMillis() / 1000) - (7 * 24 * 60 * 60)
    var removed = 0

    for name in fileList("backups"):
        var path = "backups/" + name
        var modified = fileLastModified(path)

        if modified != null and modified < oneWeekAgoSeconds:
            fileDeleteDirectory(path)
            removed = removed + 1

    sender.sendMessage("Removed " + removed + " old backup(s).")
    return true

registerSlashCommand("backupclean", "Deletes backups older than a week", "backupCleanCommand")
setSlashCommandPermission("backupclean", "ltlang.admin")
```

Things to try:

```
/note add Remember to restock the shop
/note add Check the new spawn build
/note list
/note clear

/backup
/backuplist
/backupclean
```

---

## 8. Important Notes and Limitations

- Every path is resolved relative to the plugin's data folder and checked against escaping it — this applies uniformly to every function in this API, not just reads or just writes.
- `fileReadLines` enforces an **8 MiB limit**; larger files raise an error instead of reading partially. Use `fileRead` plus your own line-splitting, or process the file in chunks outside LTLang, for bigger files.
- `fileDelete` and `fileRename` return `false` on failure rather than raising an error; `fileDeleteDirectory`, `fileCopy` and `fileMove` raise an error if the source path does not exist (or, for `fileDeleteDirectory`, isn't a directory).
- `fileDeleteDirectory` has no confirmation or undo — it deletes recursively and immediately.
- `fileSize` and `fileLastModified` return `null` (not an error) for a missing path, but still require `path` to be passed as an argument at all.
- `fileLastModified` returns **seconds**, not milliseconds, unlike most other time-related values in LTLang — convert carefully when comparing against `currentTimeMillis() / 1000`.
- `fileListRecursive` returns only files, never directory entries, and uses forward slashes (`/`) in the relative paths it returns regardless of the server's operating system.

---

## 9. Function Reference

| Function | Description |
|---|---|
| `fileRead(path)` | Reads an entire file as text. |
| `fileWrite(path, content)` | Overwrites (or creates) a file. |
| `fileAppend(path, content)` | Appends text to a file. |
| `fileReadLines(path)` | Reads a file's lines as an array (max 8 MiB). |
| `fileWriteLines(path, lines)` | Writes an array of lines to a file. |
| `fileExists(path)` | Returns whether a path exists. |
| `fileIsDirectory(path)` | Returns whether a path is a directory. |
| `fileIsEmpty(path)` | Returns whether a file or directory is empty. |
| `fileSize(path)` | Returns file size in bytes, or `null`. |
| `fileLastModified(path)` | Returns last-modified time in Unix seconds, or `null`. |
| `fileExtension(path)` | Returns the lowercase file extension. |
| `fileAbsolutePath(path)` | Returns the resolved absolute path. |
| `fileList(path)` | Lists entries directly inside a directory. |
| `fileListRecursive(path)` | Lists all nested file paths under a directory. |
| `fileMakeDirectory(path)` | Creates a directory and parents. |
| `fileCopy(source, destination)` | Copies a file. |
| `fileMove(source, destination)` | Moves a file or directory. |
| `fileRename(path, newName)` | Renames a file or directory in place. |
| `fileDelete(path)` | Deletes a file or empty directory. |
| `fileDeleteDirectory(path)` | Recursively deletes a directory. |
