from pathlib import Path
import re
def edit(path, replacements):
    p = Path(path)
    s = p.read_text()
    original = s
    for old, new in replacements:
        if old not in s:
            print(f"[SKIP] Bulunamadi: {path}: {old[:70]!r}")
            continue
        s = s.replace(old, new)
        print(f"[OK] {path}: degistirildi")
    if s != original:
        backup = p.with_suffix(p.suffix + ".bak")
        if not backup.exists():
            backup.write_text(original)
        p.write_text(s)
edit("src/main/kotlin/com/ltlang/bridge/GameEvents.kt", [
    ("import org.bukkit.event.weather.WeatherChangeEvent", "import org.bukkit.event.weather.WeatherChangeEvent\nimport org.bukkit.event.hanging.HangingBreakEvent\nimport org.bukkit.event.hanging.HangingPlaceEvent"),
    ("(raw as EntityPickupItemEvent).item.itemStack", "(raw as EntityPickupItemEvent).item.itemStack"),
    ("(raw as HangingBreakEvent).entity", "(raw as HangingBreakEvent).entity"),
    ("(raw as HangingPlaceEvent).entity", "(raw as HangingPlaceEvent).entity"),
])
edit("src/main/kotlin/com/ltlang/bridge/MinecraftModulesApi.kt", [
    ("p.scoreboard = Bukkit.getScoreboardManager()?.mainScoreboard", "Bukkit.getScoreboardManager()?.mainScoreboard?.let { p.scoreboard = it }")
])
