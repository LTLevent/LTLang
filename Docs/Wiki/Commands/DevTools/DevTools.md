# DevTools

Four `/ltlang` subcommands specifically for script developers: syntax-checking without running, dumping a script's full parsed AST to a file, generating a Markdown documentation skeleton from a script's declarations, and a quick structural inspection summary printed straight to chat.

«Platform: Paper
API Type: Built-in Plugin Command (subcommands of `/ltlang`)
Source: `command/DevToolsCommands.kt` (object `DevToolsCommands`)»

All four require `ltlang.admin`, same as every other `/ltlang` subcommand (see "The /ltlang Command" page).

---

## 1. compile / check / validate

```
/ltlang compile <file>
/ltlang check <file>
/ltlang validate <file>
```

All three names do the exact same thing — lex and parse the file, reporting whether it's syntactically valid, **without running any of its code**. On success, reports the number of top-level statements. On failure, lists up to 20 syntax errors with exact line/column, and a count of how many more there are beyond that if truncated.

```
/ltlang check myscript.lt
// 'myscript.lt' compiled successfully (14 top-level statements).

/ltlang check broken.lt
// 'broken.lt' has 3 syntax error(s):
//   line 5:12 - Expected ':' after condition
//   line 9:1 - Unexpected token 'elseif'
//   line 20:5 - Unterminated string literal
//   ...and 0 more.
```

Use this before reloading a script you're actively editing, to catch syntax mistakes without the risk of a bad top-level statement actually running partway (see ScriptLifecycle for what normally happens on a load failure versus this dry check).

---

## 2. ast / dump

```
/ltlang ast <file>
/ltlang dump <file>
```

Parses the file and writes a full, indented, human-readable dump of its AST (every statement and expression node, with line numbers and field values) to a file at `<plugin data folder>/debug/<file_with_slashes_replaced_by_underscores>.ast.txt`. Chat only reports where the file was written and the top-level statement count — the actual dump is too large to usefully show in chat.

```
/ltlang ast myscript.lt
// AST for 'myscript.lt' (14 top-level statements) written to /path/to/plugins/LTLang/debug/myscript.lt.ast.txt
```

This is a genuine debugging tool for understanding exactly how the parser interpreted your script's syntax — useful when something isn't parsing the way you expect and you want to see the literal tree structure rather than guess.

---

## 3. docs

```
/ltlang docs <file>
```

Parses the file and generates a Markdown documentation skeleton — a `# filename` heading plus a `## Functions` section listing every top-level `function`/`async function` declaration with its parameter list — written to `<plugin data folder>/docs/<file_with_slashes_replaced_by_underscores>.md`.

```
/ltlang docs myscript.lt
// Documentation for 'myscript.lt' written to /path/to/plugins/LTLang/docs/myscript.lt.md
```

This generates a starting skeleton from your script's own function signatures — it does not read doc comments or produce anything as detailed as this wiki's own pages; think of it as a quick auto-generated outline you'd then hand-edit, not a finished reference document.

---

## 4. inspect

```
/ltlang inspect <file>
```

Parses the file (reporting syntax errors the same way `compile` does, if any — pointing you to `/ltlang check` for the full list) and prints a structural summary directly to chat: total top-level statements, function/class/variable counts, token count, every event handler's name/parameters/priority, and every class/interface's name and field/method counts.

```
/ltlang inspect myscript.lt
// Inspection: myscript.lt
//  Top-level statements: 14
//  Functions: 6 | Classes/interfaces: 1 | Variables: 3
//  Event handlers: 2 | Tokens: 412
//  Event: on_join(player, joinMessage) [NORMAL]
//  Event: on_block_break(player, block) [HIGH]
//  class ShopItem: 3 fields, 2 methods
```

Unlike `ast`, this doesn't write anything to disk — it's meant for a quick "what does this script actually declare" glance right in chat.

---

## 5. Complete Example: A Typical Debugging Workflow

```
/ltlang check myscript.lt
// (fix any syntax errors reported)

/ltlang inspect myscript.lt
// (confirm the event handlers and functions look right)

/ltlang reload myscript.lt
// (actually load and run it)

/ltlang ast myscript.lt
// (only if something's still not parsing the way you expect)
```

---

## 6. Important Notes and Limitations

- None of these four subcommands actually **run** the script's top-level code — `compile`/`check`/`validate` and `inspect` only lex/parse; `ast` and `docs` also only lex/parse. Use `/ltlang load`/`reload` (from "The /ltlang Command" page) to actually run a script.
- `ast` and `docs` write to files under the plugin's data folder (`debug/` and `docs/` subfolders respectively) rather than printing the full content to chat — check those files directly for the actual output.
- `docs` generates only a minimal function-signature skeleton, not full prose documentation — it is a starting point for a human to expand, not a substitute for hand-written docs (like the rest of this wiki).
- `compile`/`check` truncates its error list at 20 entries; if a script has many syntax errors, fix the first batch and re-run to see the rest.

---

## 7. Reference

| Subcommand | Writes To | Purpose |
|---|---|---|
| `compile` / `check` / `validate` | Chat only | Syntax-check without running; lists up to 20 errors. |
| `ast` / `dump` | `debug/<file>.ast.txt` | Full indented AST dump. |
| `docs` | `docs/<file>.md` | Markdown function-signature skeleton. |
| `inspect` | Chat only | Quick structural summary (functions, classes, events, variables, tokens). |
