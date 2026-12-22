# Configuration

Three distinct things are all called "configuration" in LTLang, and this section separates them clearly.

«Platform: Paper
API Type: Overview
Source: `ConfigManager`, `bridge/ConfigApi.kt`, `bridge/SystemApi.kt`, `command/LTLangCommand.kt`»

---

## 1. Pages in This Section

| Page | Covers |
|---|---|
| PluginSettings | The plugin's own `config.yml` under `settings.*` — execution limits, logging, startup behavior |
| ConfigFiles | How a *script* reads/writes its own YAML config files (ConfigAPI) versus the plugin's shared config (SystemAPI) |
| ScriptSettings | Per-script enable/disable, and where execution limits are actually configured |

---

## 2. The Three Things, At a Glance

1. **The plugin's own settings** (`settings.*` in `config.yml`) — how LTLang itself behaves. See PluginSettings.
2. **A script's own config file** (any YAML file a script chooses to `config().load(...)`) — a script's private settings, fully independent of #1. See ConfigFiles, and the full method reference on ConfigAPI.
3. **Whether a script is enabled at all** — a per-file on/off switch managed through `/ltlang enable`/`disable`. See ScriptSettings and LTLang.
