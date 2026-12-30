## Codes (LTLang)

### [Letter Game](LetterGame.ltl)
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

### [Shop](Shop.ltl)
- Shop SMP-style multi-category GUI shop—browse End, Nether, Utility & PvP, and Food items with a purchase confirmation menu and automatic economy support
- /shop: opens the shop GUI
- OP test balance: grants $1,000,000 to OP players automatically on join or reload
- You can customize from veriables

**Requirements**

- Optional: **Vault** and an economy plugin (automatically falls back to built-in player balance if Vault is not installed).

### [WorldWar](WorldWar3.ltl)
- WorldWar Found a country, claim chunks, raise a villager army and go to war—with diplomacy, taxes, factories, bombs and air defense
- /menu: opens the country management menu
- /spawn: teleports to your capital
- /terrorists: shows the terrorist list

**Country**
- /country create <name>: founds a country
- /country delete: deletes your country (asks for confirmation)
- /country color <color>: changes the country color
- /country buychunk: buys the chunk you stand in
- /country plotname <name|reset>: renames your plot
- /country town <name>: founds a town
- /country factory: builds a factory
- /country income <0-200>: sets the public income rate
- /country taxrate <0-100>: sets the tax rate

**Citizens**
- /country invite <player>: invites a player
- /country join <country>: accepts an invitation
- /country decline <country>: declines an invitation
- /country promote <player>: promotes a member
- /country demote <player>: demotes a member
- /country kick <player>: kicks a member

**Army**
- /country soldier: buys a villager soldier
- /country army: shows army status
- /country recall: calls the army back
- /country defense: buys air defense

**War and diplomacy**
- /country war <country>: declares war
- /country ceasefire <country> <minDays> <maxDays>: offers a ceasefire
- /country accept <country>: accepts a ceasefire or war invite
- /country reject <country>: rejects a ceasefire or war invite
- /country peace <country> <chunks> <reparation>: offers a peace treaty
- /country acceptpeace <country>: accepts a peace treaty
- /country rejectpeace <country>: rejects a peace treaty

**Admin (OP only)**
- /wwadmin list: lists countries and treasuries
- /wwadmin treasury <country> <amount>: adds or removes treasury money
- /wwadmin delete <country>: deletes a country
- /wwadmin reset: deletes all data

- You can customize command names and settings from the variables at the top

**Requirements**

- **LTLang 3.0.0 or newer**
- Paper server
- Optional: **Vault** and an economy plugin
- Set this in `plugins/LTLang/config.yml`, then restart the server:
```yaml
villager:
  auto-manage: false
```
