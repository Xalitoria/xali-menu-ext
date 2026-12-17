# Troubleshooting

Quick fixes for the most common **XaliMenu Extensions** problems.

## Installation and Loading

### Extension Jar Does Not Load (Placed in `plugins/`)

**Why this happens:**
Extension jars are not Paper or Folia plugins. Dropping them in `plugins/` makes Paper log a missing `plugin.yml` or `paper-plugin.yml` error and leaves `/xmenu extensions` empty.

**How to fix it:**
Move the jar into `plugins/XaliMenu/extensions/` and run `/xmenu extensions reload` (or restart the server):

```text
Wrong:   plugins/xali-menu-ext-essentials-<version>.jar
Correct: plugins/XaliMenu/extensions/xali-menu-ext-essentials-<version>.jar
```

### Extension Stays in `waiting for Essentials`

**Why this happens:**
The `Essentials` plugin is missing, failed to start (for example, a non-Folia EssentialsX jar on Folia), or has not finished starting yet.

**How to fix it:**
1. Confirm `Essentials` is in `plugins/` and shows green in `/plugins`.
2. On Folia 26.2+, use a Folia-compatible build of EssentialsX.
3. As soon as `Essentials` enables, XaliMenu switches waiting extensions to `registered` automatically.

### `failed: it uses <class>, which is not there`

**Why this happens:**
The server is running an older EssentialsX build that lacks item-saving support — or, when coding a custom extension, the main extension class directly references a missing third-party plugin class.

```text
failed: it uses com.earth2me.essentials.User, which is not there (is the plugin it is for installed?)
```

**How to fix it:**
- **Server admins**: Install or update EssentialsX to **2.21.2 or newer**.
- **Extension developers**: Remove all target-plugin imports from your main extension class and move them into a separate helper class called inside `register(context)`. See [Development — Classloading Isolation](Development#classloading-isolation).

### XaliMenu Version Mismatch

**Why this happens:**
The server is running an older version of XaliMenu that lacks shipped menu folders or early extension loading. Startup then logs an error, or commands (`/kit`, `/kits`, `/kitpreview`, `/kiteditor`) fail to tab-complete.

**How to fix it:**
Update XaliMenu to **0.8.0+** (required for shipped menu folders) or **0.12.0+** (recommended so shipped commands register cleanly at startup). Check matching versions on [Releases](https://github.com/Xalitoria/xali-menu-ext/releases).

### Duplicate Extension Identifier

**Why this happens:**
Two versions of the same extension jar are inside `plugins/XaliMenu/extensions/`, causing `/xmenu extensions` to report:

```text
failed: the identifier 'essentials' is also used by another extension
```

**How to fix it:**
Delete the older duplicate jar from `plugins/XaliMenu/extensions/` so only one copy remains, then run `/xmenu extensions reload`.

### `/xmenu reload` Ignores a New or Updated Jar

**Why this happens:**
`/xmenu reload` only reloads `.conf` menus and config files — it does not rescan extension jars.

**How to fix it:**
Run `/xmenu extensions reload` after adding, replacing, or removing any jar in `plugins/XaliMenu/extensions/`. New one-word commands work right away, while tab completion and removed commands need a server restart.

## Shipped Menus and Overrides

### Earlier Manual Copies Override Shipped Menus

**Why this happens:**
Old menu files inside `plugins/XaliMenu/menus/` (such as `kits.conf`, `kitpreview.conf`, `kiteditor.conf`, or `es*.conf`) clash with the shipped menus because they register the same commands (like `/kits`, `/kitpreview`, or `/xesh`), not because their menu IDs collide. Startup logs a reminder and leaves your files untouched.

**How to fix it:**
1. Move any custom edits from `plugins/XaliMenu/menus/{kits,kitpreview,kiteditor,es,esw,esh,esk}.conf` into `plugins/XaliMenu/extensions/kits/menus/` or `plugins/XaliMenu/extensions/essentials/menus/`.
2. Delete the duplicate files from `plugins/XaliMenu/menus/`.
3. Restart the server.

> [!TIP]
> EssentialsX's own `e`-prefixed commands (`/ekit`, `/ekits`, `/eshowkit`, `/ecreatekit`, `/edelkit`) are never overridden by shipped menus.

## Permissions, Teleports, and Homes

### Players Cannot View, Claim, Preview, or Edit Kits

**Why this happens:**
EssentialsX does not grant kit permissions to default players. Kit previews (`/kitpreview`, `kits:items`, `kits:kit-info`, `kits:kit-preview`, `essentials:kit-preview`) also require **`essentials.kits.<name>`** in addition to `essentials.showkit`.

**How to fix it:**
Check the table below and grant the needed EssentialsX permissions:

| Symptom | Required Permission / Fix |
|---|---|
| Default players see *"You do not have permission to view kits."* on `/kit` or `/kits` | Grant `essentials.kit` and `essentials.kits.<name>` to your default group. |
| Kits show `Status: Locked` in `/kits` | Normal when `usable = false` and the player lacks `essentials.kits.<name>`. Grant `essentials.kits.<name>` or set `usable = true` in `kits.conf`. |
| `/kitpreview <kit>`, right-click preview, or kit lore previews show nothing or deny access | Grant **both** `essentials.showkit` and `essentials.kits.<name>`. |
| Shift-click edit, **Edit Kit** in `/kitpreview`, **Create New Kit**, or `/kiteditor <kit>` is hidden or denied | Grant `essentials.createkit` (plus `essentials.kits.<name>` to view or edit existing kits). Players on Bedrock can open the editor with **Edit Kit** inside `/kitpreview` instead of shift-clicking. |
| **Delete Kit** is hidden or denied in `/kiteditor` | Grant both `essentials.delkit` and `essentials.kits.<name>`. |
| Kit claim, warp, home, or `/back` fails for a jailed player | EssentialsX blocks these actions while jailed (only `essentials:afk` works in jail). |

Grant standard player kit permissions with LuckPerms:

```text
/lp group default permission set essentials.kit true
/lp group default permission set essentials.kits.tools true
/lp group default permission set essentials.showkit true
```

To hide locked kits in `/kits` instead of showing `Status: Locked`, set `usable = true` and run `/xmenu reload`:

**File:** `plugins/XaliMenu/extensions/kits/menus/kits.conf`
```hocon
pages {
  catalog { type = "kits:kits", usable = true }
}
```

### Cross-World Warp, Home, or `/back` Fails With No Permission

**Why this happens:**
EssentialsX checks per-world permissions when teleporting across worlds: `essentials.worlds.<world>` (when EssentialsX's world teleport or world home permission setting is on) and `essentials.back.into.<world>` for `essentials:back`.

**How to fix it:**
Grant `essentials.worlds.<world>` and `essentials.back.into.<world>` for the destination worlds players should be allowed to enter:

```text
/lp group default permission set essentials.worlds.world_nether true
/lp group default permission set essentials.back.into.world_nether true
```

### Setting a Home Named `"bed"` Fails

**Why this happens:**
`essentials:sethome` rejects the reserved name `"bed"` (capital letters don't matter) as well as names with spaces or special characters outside `[A-Za-z0-9_-]+`.

**How to fix it:**
Pick a different home name (such as `home`, `base`, or `spawn_house`).

## Kit Editor

### Kit Editor Says `"Kit <name> cannot be read, so it was left unchanged."`

**Why this happens:**
EssentialsX could not read the kit's raw item list in `plugins/Essentials/kits.yml` (usually due to a YAML formatting mistake), so the editor refused to overwrite it.

**How to fix it:**
Check `plugins/Essentials/kits.yml` and your server log, fix the broken kit entry, run `/essentials reload`, and try again in `/kiteditor`.

## Reporting an Issue

If you still run into trouble:

1. Run `/xmenu extensions` and `/xmenu extensions info <id>` to check extension status.
2. Run `/xmenu validate` to catch bad `essentials:kit-preview`, `kits:kit-info`, `kits:kit-preview`, or `essentials:state` settings.
3. Open an issue on [GitHub Issues](https://github.com/Xalitoria/xali-menu-ext/issues) with your Paper/Folia, XaliMenu, EssentialsX, and `xali-menu-ext` versions plus any console errors.
