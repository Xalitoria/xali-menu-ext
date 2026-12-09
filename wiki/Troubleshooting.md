# Troubleshooting

Common issues when installing, configuring, or developing **XaliMenu Extensions** and how to resolve them.

## Extension Jar Does Not Load (Placed in `plugins/` by Mistake)

**Symptom:** The server logs an invalid plugin descriptor error (`plugin.yml` / `paper-plugin.yml` missing) on startup, or `/xmenu extensions` shows no extensions loaded.

**Cause:** The jar was placed in `plugins/` instead of `plugins/XaliMenu/extensions/`. Extension jars are not Bukkit/Paper plugins.

**Fix:**
1. Remove `xali-menu-ext-*.jar` from `plugins/`.
2. Move it into `plugins/XaliMenu/extensions/`.
3. Restart the server or run `/xmenu extensions reload`.

---

## Extension Stays in `waiting for [Essentials]`

**Symptom:** `/xmenu extensions` lists `essentials` and `kits` with state `waiting for [Essentials]`, and their menus/commands are unavailable.

**Cause:** The required plugin (`Essentials`) is not installed, failed to enable, or is not compatible with your server software.

**Fix:**
- Confirm EssentialsX is installed in `plugins/` and enabled in `/plugins`.
- **On Folia 26.x:** Standard Spigot/Paper builds of EssentialsX may refuse to enable on Folia. Install a Folia-compatible build of EssentialsX.
- Once `Essentials` enables, XaliMenu automatically transitions waiting extensions to `registered`.

---

## `failed: it uses <class>, which is not there` (`NoClassDefFoundError`)

**Symptom:** `/xmenu extensions` shows an extension as:

```text
failed: it uses com.earth2me.essentials.User, which is not there (is the plugin it is for installed?)
```

**Causes:**
1. **For admins:** The target plugin is missing or an incompatible version (for example, an older EssentialsX jar missing `net.ess3.provider.SerializationProvider`). Update the target plugin to EssentialsX 2.21.2 or newer.
2. **For extension developers:** Your `MenuExtension` subclass references a class from the target plugin directly in a field, constructor, or method signature. XaliMenu instantiates `MenuExtension` before checking `requiredPlugins`, triggering a `NoClassDefFoundError` when that plugin is absent. Move all target-plugin imports into a separate helper class or Kotlin `object` called only inside `register(context)`. See [Development — Classloading Isolation Pattern](Development#classloading-isolation-pattern).

---

## XaliMenu Version Mismatch

**Symptoms:**
- Extension fails to register with `NoSuchMethodError` on `ExtensionContext.registerMenuFolder(...)`.
- Shipped menu commands (`/kit`, `/kits`, `/kitpreview`, `/kiteditor`) do not tab-complete or fail to register cleanly on startup.

**Cause:** Your XaliMenu jar is older than the API version the extension expects.

**Fix:**
- Update XaliMenu to **0.8.0 or newer** for `registerMenuFolder` support, and **0.12.0 or newer** (recommended) so extensions load before Brigadier command registration.
- Confirm that XaliMenu and `xali-menu-ext` come from compatible releases on [Releases](https://github.com/Xalitoria/xali-menu-ext/releases).

---

## Duplicate Extension Identifier Error

**Symptom:** `/xmenu extensions` shows:

```text
failed: the identifier 'essentials' is also used by another extension
```

**Cause:** Two versions of the same extension jar (for example, `xali-menu-ext-essentials-0.2.0.jar` and `xali-menu-ext-essentials-0.2.1.jar`) are both sitting in `plugins/XaliMenu/extensions/`.

**Fix:** Delete the older jar from `plugins/XaliMenu/extensions/` and run `/xmenu extensions reload`.

---

## `/xmenu reload` Did Not Pick Up a New or Updated Jar

**Symptom:** You dropped a new or updated jar into `plugins/XaliMenu/extensions/` and ran `/xmenu reload`, but nothing changed.

**Cause:** `/xmenu reload` reloads only configuration and `.conf` menu files; it intentionally does not rescan extension jars.

**Fix:** Run `/xmenu extensions reload` to reload extension jars and menus together. If the extension adds or changes one-word `commands`, restart the server so Brigadier registers the new command labels.

---

## Menu Namespace or Command Collisions (Earlier Manual Copies)

**Symptom:** Running `/kit`, `/kits`, `/kitpreview`, or `/kiteditor` opens an outdated menu, or startup logs:

```text
Found earlier manual copies in plugins/XaliMenu/menus (kits.conf, kitpreview.conf, kiteditor.conf);
the extension now ships its own menus in plugins/XaliMenu/extensions/kits/menus (namespace 'kits').
Remove the copies in plugins/XaliMenu/menus if you want the shipped ones to handle their commands.
```

**Cause:** Older setups required manually copying `.conf` files into `plugins/XaliMenu/menus/`. The extension now ships and registers its own namespaced menus automatically (`kits:*` and `essentials:*`) and never deletes admin files in `plugins/XaliMenu/menus/`.

**Fix:**
1. Back up any custom edits from `plugins/XaliMenu/menus/{kits,kitpreview,kiteditor,es,esw,esh,esk}.conf`.
2. Delete those duplicate files from `plugins/XaliMenu/menus/` (or move your edits into `plugins/XaliMenu/extensions/kits/menus/` or `plugins/XaliMenu/extensions/essentials/menus/`).
3. Restart the server so the shipped menus cleanly own their commands.

> [!TIP]
> If you ever need EssentialsX's native chat commands alongside the GUI menus, `/ekit`, `/ekits`, `/eshowkit`, `/ecreatekit`, and `/edelkit` are never overridden by the shipped menus.

---

## Players Cannot Open `/kit`, Preview Kits, or Edit/Delete Kits

**Symptoms & Fixes:**

| Issue | Cause & Resolution |
|---|---|
| Default players see *"You do not have permission to view kits."* on `/kit` or `/kits` | EssentialsX does **not** grant `essentials.kit` to default players. Grant `essentials.kit` (plus `essentials.kits.<name>` for each claimable kit) in your permissions plugin. |
| Players see kits in `/kits` with `Status: Locked` | Expected when `usable = false` in `kits.conf` and the player lacks `essentials.kits.<name>`. Either grant `essentials.kits.<name>` or change `usable = true` in `plugins/XaliMenu/extensions/kits/menus/kits.conf` to hide unpermitted kits. |
| Right-clicking a kit in `/kits` or running `/kitpreview <kit>` says *"You do not have permission to preview kits."* | Grant `essentials.showkit`. |
| Shift-clicking a kit, clicking **Create New Kit**, or running `/kiteditor <kit>` is hidden or denied | Grant `essentials.createkit`. Modifying an existing kit (`add-held`, `import-inventory`, `remove-item`, `give-item`, `set-delay`) also checks `essentials.kits.<name>`. |
| **Delete Kit** button is hidden or denied in `/kiteditor` | Deleting a kit requires **both** `essentials.delkit` and `essentials.kits.<name>`, matching EssentialsX's `/delkit` rules. |
| Claiming a kit or using warps/homes fails silently or prints a jail message | EssentialsX blocks kit claims, warps, homes, and `/back` while a player is jailed (only `essentials:afk` is allowed while jailed). |

---

## Kit Editor Refuses to Modify a Kit ("cannot be read")

**Symptom:** Clicking **Add Held Item**, **Import Inventory**, **Remove Item**, or **Kit Delay** sends:

```text
Kit <name> cannot be read, so it was left unchanged.
```

**Cause:** EssentialsX failed to parse the kit's raw `items` list from `kits.yml` (for example, due to malformed YAML or a corrupted kit entry). The extension deliberately aborts instead of overwriting the kit with an empty list.

**Fix:** Inspect `plugins/Essentials/kits.yml` and server logs for YAML or kit parsing errors, fix the broken kit entry, run `/essentials reload`, and retry in `/kiteditor`.

---

## Getting More Help

1. Run `/xmenu extensions` and `/xmenu extensions info <id>` to confirm extension state and registered types.
2. Run `/xmenu validate` to catch invalid `essentials:kit-preview`, `kits:kit-info`, `kits:kit-preview`, or `essentials:state` settings.
3. Open an issue on [GitHub Issues](https://github.com/Xalitoria/xali-menu-ext/issues) with your Paper/Folia version, XaliMenu version, EssentialsX version, `xali-menu-ext` jar version, and relevant console logs.
