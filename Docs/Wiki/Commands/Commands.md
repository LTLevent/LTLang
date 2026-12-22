# Commands

This section covers the plugin's own built-in `/ltlang` admin command — not the slash-command system LTLang *scripts* can register (that's CommandAPI, a completely different and much larger topic).

«Platform: Paper
API Type: Overview
Source: `command/LTLangCommand.kt`, `command/DevToolsCommands.kt`»

---

## 1. Pages in This Section

| Page | Covers |
|---|---|
| LTLang | The full `/ltlang` admin command: list, reload, load, unload, enable/disable, stop/resume, tasks, events |
| DevTools | The four developer-tooling subcommands: compile/check, ast/dump, docs, inspect |

---

## 2. Don't Confuse This With CommandAPI

If you're looking for how to make **your own script** register a `/mycommand` that players can use, see CommandAPI instead — `registerSlashCommand`, subcommands, arguments, permissions, cooldowns, and tab completion are all documented there. This "Commands" section is specifically about the plugin's own `/ltlang` management command for server admins.
