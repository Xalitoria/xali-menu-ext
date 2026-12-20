# XaliMenu extensions

**menu-ext** is a collection of [XaliMenu](../menu/README.md) [extensions](../menu/README.md#extensions): standalone jars that add XaliMenu actions, conditions, catalogs, item sources, and item properties for plugins that do not support XaliMenu on their own. They work just like PlaceholderAPI expansions—drop the jar into `plugins/XaliMenu/extensions/`, with no changes needed to the target plugin. None of these jars is a Bukkit plugin.

**AI assistance:** We use AI to help write code, tests, and docs. A human carefully reviews and tests everything before release.

> [!WARNING]
> **0.x.x versions can break things:** This project is still on a `0.x.x` version and in active development. Configs, commands, APIs, and saved data can change or break between updates, so always back up your server and check the release notes or recent commits before updating.

## Contents

- [Installation](#installation): [Requirements](#requirements), [Modules](#modules),
  [Building and installing](#building-and-installing), [Removal](#removal)
- [Essentials](#essentials): [What each extension adds](#what-each-extension-adds),
  [Example menu snippet](#example-menu-snippet), [Menus](#menus), [Permissions](#permissions)
- [Development](#development): [Adding an extension](#adding-an-extension), [Tests](#tests)
- [See also](#see-also)
- [License](#license)

## Installation

### Requirements

| Plugin | Needed | Purpose |
|---|---|---|
| XaliMenu (`0.15.1` tested) | Yes | Loads extension jars and registers each extension's shipped menu folder (`registerMenuFolder`, added in `0.8.0`). XaliMenu `0.12.0+` loads extensions early so shipped menu commands register cleanly at startup. |
| Target plugin (such as EssentialsX) | Yes | Each extension waits until its target plugin enables, and unregisters automatically if that plugin disables. |

### Modules

| Module | Description |
|---|---|
| `menu-ext/essentials` | `mc.xalitoria.menuext.essentials`: EssentialsX warps, homes, kits, `/back`, `/afk`, plus a full kit browser, preview, and in-game kit editor. Builds `xali-menu-ext-essentials-<version>.jar`. |

### Building and installing

```console
user $ scripts/xali build menu-ext --jar
```

Copy `build/libs/menu-ext/xali-menu-ext-essentials-<version>.jar` into `plugins/XaliMenu/extensions/`. XaliMenu loads extension jars at startup and whenever you run `/xmenu extensions reload` (which also reloads menus).

On first load (after EssentialsX enables), each extension automatically writes its default menus into its own folder and registers them with XaliMenu:

- `plugins/XaliMenu/extensions/kits/menus/` (`kits:kits`, `kits:kitpreview`, `kits:kiteditor`)
- `plugins/XaliMenu/extensions/essentials/menus/` (`essentials:es`, `essentials:esw`, `essentials:esh`, `essentials:esk`)

Existing files in those folders belong to you and are never overwritten. If you previously copied any of those `.conf` files into `plugins/XaliMenu/menus/` by hand, delete the old copies if you want the shipped menus to own their commands.

The jar contains only the extension code and default menu files—XaliMenu's API, Folia/Paper, EssentialsX, and the Kotlin runtime already live on the server, so none of them are bundled. This module compiles against EssentialsX `2.21.2` (`net.essentialsx:EssentialsX` and `BaseProviders` in the version catalog) and has been tested on `2.22`.

### Removal

Delete the jar from `plugins/XaliMenu/extensions/` and run `/xmenu extensions reload`. XaliMenu unregisters the extension's menu folders automatically. Delete `plugins/XaliMenu/extensions/kits` and `plugins/XaliMenu/extensions/essentials` if you no longer want the saved menu files on disk.

## Essentials

### What each extension adds

One jar provides two separate extensions (`essentials` and `kits`), both requiring EssentialsX. Keeping them separate lets you use only the menus you want. For every setting key and catalog placeholder, see the [EssentialsX Extension Wiki](wiki/EssentialsX-Extension.md).

**`essentials` extension:**

| Category | Names (key settings / placeholders) |
|---|---|
| Catalogs | `essentials:warps` (`{name}`), `essentials:homes` (`{name}`), `essentials:kits` (`{name}`, `{cooldown}`, `{ready}`) |
| Conditions | `essentials:state` (`is = afk\|god\|vanished\|muted\|jailed`), `essentials:home` (`name`), `essentials:kit` (`name`) |
| Actions | `essentials:warp` (`name`), `essentials:home` (`name`), `essentials:sethome` (`name`), `essentials:delhome` (`name`), `essentials:kit` (`name`), `essentials:back`, `essentials:afk` |
| Item properties | `essentials:kit-preview` (`name`) |

**`kits` extension:**

| Category | Names (key settings / placeholders) |
|---|---|
| Catalogs | `kits:kits` (`{name}`, `{delay}`, `{ready}`, `{cooldown}`), `kits:items` (`kit`; `{slot}`, `{material}`, `{amount}`) |
| Conditions | `kits:authorized` (`node`), `kits:exists` (`name`), `kits:ready` (`name`) |
| Actions | `kits:claim` (`kit`), `kits:create` (`kit`), `kits:add-held` (`kit`), `kits:import-inventory` (`kit`), `kits:remove-item` (`kit`, `slot`), `kits:give-item` (`kit`, `slot`), `kits:set-delay` (`kit`, `delay`), `kits:delete` (`kit`) |
| Item sources | `kits:<kit>/<slot>` |
| Item properties | `kits:kit-info` (`kit`), `kits:kit-preview` (`kit`), `kits:append-lore` (`lines`) |
| Tab completers | `@kits:kits`, `@kits:preview`, `@kits:preview-usable`, `@kits:editor` |

All actions follow EssentialsX's own rules (permissions, cooldowns, fees, and home limits) and reply in EssentialsX's language. Catalogs and conditions stay silent so opening a menu never spams chat. Kit previews build items with EssentialsX's own item parser, so what a player previews matches what they receive.

### Example menu snippet

Use extension conditions and actions in any XaliMenu `.conf` file just like built-in types:

```hocon
title = "&8Essentials Hub"
size = 27
items {
    spawn-warp {
        material = "compass"
        slot = 11
        name = "&aTeleport to Spawn"
        click.left.actions = [
            { type = "essentials:warp", name = "spawn" }
            { type = "close" }
        ]
    }
    afk-badge {
        material = "clock"
        slot = 13
        name = "&eYou are currently AFK"
        view.require = [{ condition = { type = "essentials:state", is = "afk" } }]
        click.any.actions = [{ type = "essentials:afk" }]
    }
    starter-kit {
        material = "iron_sword"
        slot = 15
        name = "&bClaim Starter Kit"
        view.require = [{ condition = { type = "kits:authorized", node = "essentials.kits.starter" } }]
        click.left.actions = [
            { type = "kits:claim", kit = "starter" }
            { type = "refresh" }
        ]
    }
}
```

### Menus

Both extensions install and register their default menus automatically (`plugins/XaliMenu/extensions/kits/menus/` and `plugins/XaliMenu/extensions/essentials/menus/`):

| Menu ID | Commands | What it shows |
|---|---|---|
| `kits:kits` (`kits.conf`) | `/kit`, `/kits` | All kits with their status and cooldown. Left-click claims, right-click previews, shift-left-click edits (with `essentials.createkit`), plus a button to create a kit. |
| `kits:kitpreview` (`kitpreview.conf`) | `/kitpreview`, `/showkit`, `/kitshow`, `/preview` | Displays every item inside a kit. |
| `kits:kiteditor` (`kiteditor.conf`) | `/kiteditor`, `/editkit`, `/kitedit` | Add your held item or whole inventory, remove or give items, set the cooldown, or delete the kit. Existing kit commands and money lines are preserved when you edit items. |
| `essentials:es` (`es.conf`) | `/xes` | Quick EssentialsX hub linking warps, homes, kits, `/back`, and AFK toggle. |
| `essentials:esw` (`esw.conf`) | `/xesw` | Paged warp list. |
| `essentials:esh` (`esh.conf`) | `/xesh` | Paged home list with set/delete buttons. |
| `essentials:esk` (`esk.conf`) | `/xesk` | Paged kit list using the `essentials` extension. |

None of these replace `/ekit`, `/ekits`, `/eshowkit`, `/ecreatekit`, or `/edelkit`, so EssentialsX's original commands remain available under their `e`-prefixed names. XaliMenu logs which commands its menus take over at startup.

### Permissions

EssentialsX's standard permission nodes control access:

- `essentials.kit` and `essentials.kits.<name>` — view and claim kits (EssentialsX does not grant `essentials.kit` by default, so give it to players who should use `/kit` and `/kits`)
- `essentials.showkit` — preview kits
- `essentials.createkit` — create and edit kits
- `essentials.delkit` — delete kits
- `essentials.warp`, `essentials.warps.<name>`, `essentials.home`, `essentials.sethome`, `essentials.delhome`, `essentials.back`, and `essentials.afk` — use warp, home, `/back`, and AFK actions in `essentials` menus

## Development

### Adding an extension

1. Create a folder named after the target plugin with a `build.gradle.kts` that declares `compileOnly` dependencies on the XaliMenu API (`libs.xali.menu.api`), the Folia (Paper) API (`libs.folia.api`), and the target plugin. Add it to `include(...)` in both `menu-ext/settings.gradle.kts` and the root workspace `settings.gradle.kts`.
2. Add your `MenuExtension` classes in `kotlin/` (a Kotlin `object` using `Action { }`, `Catalog { }`, and `Condition { }` lambdas) or `java/`. One jar can hold several extensions; XaliMenu discovers each automatically.
3. Keep every class from the target plugin **out** of fields, method signatures, and constructors of your `MenuExtension` class, because XaliMenu creates it before the target plugin enables (otherwise Java throws `NoClassDefFoundError` when EssentialsX is not installed yet). Put target-plugin code in a separate helper class that is loaded only inside `register(...)`. `EssentialsExtensionsTest` loads the extension with EssentialsX absent and fails if this rule is broken.
4. Always call `MenuContext.parse(...)` on text fields read by your actions or conditions so placeholders and `{name}` catalog values are filled in.

See the [Extensions section](../menu/README.md#extensions) of the XaliMenu README for everything `ExtensionContext` can register.

### Tests

```console
user $ scripts/xali test menu-ext
```

| Test | What it checks |
|---|---|
| `EssentialsExtensionsTest` | Both extensions instantiate cleanly without EssentialsX on the classpath, have distinct identifiers, register every type and menu folder used by their `.conf` files, write missing default menus without overwriting admin edits, and flag leftover manual copies. |

For live server testing, run `menu/live/setup.sh` with `XM_ESSENTIALS=<EssentialsX jar>` and drive the menus with `node /tmp/xm-live/bot/kits.js` and `bot/essentials.js` (see [live tests](../menu/live/README.md#usage); run `op Tester` for admin tests). Bot sources live in `essentials/live/bot`.

## See also

- [EssentialsX Extension Wiki](wiki/EssentialsX-Extension.md) — full settings, placeholders, and walkthrough
- [XaliMenu](../menu/README.md), [Extensions](../menu/README.md#extensions), and [`CONTRIBUTING.md`](../menu/CONTRIBUTING.md)
- [Workspace README](../README.md)

## License

Copyright (C) 2026 Xalitoria. Licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`), see [`LICENSE`](LICENSE).
