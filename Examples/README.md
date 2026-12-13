## Codes (LTLang)

### [Letter Game](/Examples/LetterGame.ltl)
- Letter Game Every 15 seconds, a random letter pops up—if a block doesn't start with that letter, it vanishes
- /game start: starts the game
- /game stop: stops game
- /game set <name> <value>: sets value <name> to <value>
- /game reset: resets game

**Requirements**

Replace the code `plugins/LTLang/config.yml` with this.
```yaml
settings:
  load-scripts-on-start: true
  log-script-loads: true
  log-runtime-errors: true
  max-loop-steps: 2147483647
  max-call-depth: 2147483647
  script-timeout-ms: 2147483647
```

### [Shop](/Examples/Shop.ltl)
- Shop SMP-style multi-category GUI shop—browse End, Nether, Utility & PvP, and Food items with a purchase confirmation menu and automatic economy support
- /shop: opens the shop GUI
- OP test balance: grants $1,000,000 to OP players automatically on join or reload
- You can customize from veriables

**Requirements**

- Optional: **Vault** and an economy plugin (automatically falls back to built-in player balance if Vault is not installed).
