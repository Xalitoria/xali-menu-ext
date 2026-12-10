# Troubleshooting

Common issues and fixes for installing, configuring, and developing **XaliMenu Extensions**.

## Extension Jar Does Not Load (Placed in `plugins/`)

**Problem:** Startup logs a missing `plugin.yml` or `paper-plugin.yml` error, or `/xmenu extensions` lists no extensions.

**Fix:** Move the jar out of `plugins/` into `plugins/XaliMenu/extensions/` and run `/xmenu extensions reload` (or restart the server).

```text
Wrong:   plugins/xali-menu-ext-essentials-0.2.1.jar
Correct: plugins/XaliMenu/extensions/xali-menu-ext-essentials-0.2.1.jar
```

---

## Extension Stays in `waiting for [Essentials]`

**Problem:** `/xmenu extensions` lists `essentials` and `kits` as `waiting for [Essentials]`, and their menus and commands are unavailable.

**Fix:**
1. Confirm `Essentials` is installed in `plugins/` and enabled in `/plugins`.
2. On Folia 26.x, replace standard Spigot/Paper EssentialsX builds with a Folia-compatible build of EssentialsX.
3. Once `Essentials` enables, XaliMenu moves waiting extensions to `registered` automatically.

---

## `failed: it uses <class>, which is not there` (`NoClassDefFoundError`)

**Problem:** `/xmenu extensions` reports:

```text
failed: it uses com.earth2me.essentials.User, which is not there (is the plugin it is for installed?)
```

**Fix (server admins):** Install or update EssentialsX to **2.21.2 or newer** (older builds lack `net.ess3.provider.SerializationProvider`).

**Fix (extension developers):** Remove all target-plugin imports and types from the `MenuExtension` class itself and delegate to a helper class or Kotlin `object` inside `register(context)`. See [Development — Classloading Isolation](Development#classloading-isolation).

---

## XaliMenu Version Mismatch

**Problem:** Console logs `NoSuchMethodError` on `ExtensionContext.registerMenuFolder(...)`, or shipped commands (`/kit`, `/kits`, `/kitpreview`, `/kiteditor`) do not tab-complete or register at startup.

**Fix:** Update XaliMenu to **0.8.0+** (required for `registerMenuFolder`) or **0.12.0+** (recommended so extensions load before Brigadier command registration). Verify matching versions on [Releases](https://github.com/Xalitoria/xali-menu-ext/releases).

---

## Duplicate Extension Identifier

**Problem:** `/xmenu extensions` reports:

```text
failed: the identifier 'essentials' is also used by another extension
```

**Fix:** Remove the older duplicate jar from `plugins/XaliMenu/extensions/` so only one version remains, then run `/xmenu extensions reload`.

---

## `/xmenu reload` Ignores a New or Updated Jar

**Problem:** Adding or replacing a jar in `plugins/XaliMenu/extensions/` and running `/xmenu reload` has no effect.

**Fix:** `/xmenu reload` reloads `.conf` menus and config only. Run `/xmenu extensions reload` to rescan extension jars. Restart the server if the extension adds or changes one-word `commands` entries.

---

## Earlier Manual Copies Override Shipped Menus

**Problem:** `/kit`, `/kits`, `/kitpreview`, or `/kiteditor` opens an older menu, or startup logs:

```text
Found earlier manual copies in plugins/XaliMenu/menus (kits.conf, kitpreview.conf, kiteditor.conf);
the extension now ships its own menus in plugins/XaliMenu/extensions/kits/menus (namespace 'kits').
Remove the copies in plugins/XaliMenu/menus if you want the shipped ones to handle their commands.
```

**Fix:**
1. Move any custom edits from `plugins/XaliMenu/menus/{kits,kitpreview,kiteditor,es,esw,esh,esk}.conf` into `plugins/XaliMenu/extensions/kits/menus/` or `plugins/XaliMenu/extensions/essentials/menus/`.
2. Delete the duplicate files from `plugins/XaliMenu/menus/`.
3. Restart the server.

> [!TIP]
> EssentialsX's native chat commands (`/ekit`, `/ekits`, `/eshowkit`, `/ecreatekit`, `/edelkit`) are never overridden by shipped menus.

---

## Kit Permission Denials or Locked Kits

| Problem | Fix |
|---|---|
| Default players see *"You do not have permission to view kits."* on `/kit` or `/kits` | EssentialsX does not grant `essentials.kit` by default. Grant `essentials.kit` and `essentials.kits.<name>` to the default group. |
| Kits display `Status: Locked` in `/kits` | Expected when `usable = false` and the player lacks `essentials.kits.<name>`. Grant `essentials.kits.<name>` or set `usable = true` in `kits.conf`. |
| `/kitpreview <kit>` or right-click preview is denied | Grant `essentials.showkit`. |
| Shift-click edit, **Create New Kit**, or `/kiteditor <kit>` is hidden or denied | Grant `essentials.createkit` (and `essentials.kits.<name>` to modify existing kits). |
| **Delete Kit** is hidden or denied in `/kiteditor` | Grant both `essentials.delkit` and `essentials.kits.<name>`. |
| Kit claim, warp, home, or `/back` fails for a jailed player | EssentialsX blocks these actions while jailed (only `essentials:afk` is allowed). |

Grant standard player kit permissions with LuckPerms:

```text
/lp group default permission set essentials.kit true
/lp group default permission set essentials.kits.tools true
/lp group default permission set essentials.showkit true
```

Hide unpermitted kits in `/kits` instead of showing `Status: Locked`, then run `/xmenu reload`:

**File:** `plugins/XaliMenu/extensions/kits/menus/kits.conf`

```hocon
pages {
  catalog { type = "kits:kits", usable = true }
  # ...
}
```

---

## Kit Editor Reports Kit Cannot Be Read

**Problem:** Clicking **Add Held Item**, **Import Inventory**, **Remove Item**, or **Kit Delay** prints:

```text
Kit <name> cannot be read, so it was left unchanged.
```

**Fix:** EssentialsX failed to parse the kit's raw `items` list (usually malformed YAML). Check `plugins/Essentials/kits.yml` and server logs, repair the kit entry, run `/essentials reload`, and retry in `/kiteditor`.

---

## Reporting an Issue

1. Run `/xmenu extensions` and `/xmenu extensions info <id>` to check extension states.
2. Run `/xmenu validate` to catch invalid `essentials:kit-preview`, `kits:kit-info`, `kits:kit-preview`, or `essentials:state` settings.
3. Open a report on [GitHub Issues](https://github.com/Xalitoria/xali-menu-ext/issues) with your Paper/Folia, XaliMenu, EssentialsX, and `xali-menu-ext` versions plus relevant console logs.
