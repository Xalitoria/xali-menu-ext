# XaliMenu Extensions

**XaliMenu Extensions** (`xali-menu-ext`) gives you ready-made extension jars for [XaliMenu](https://wiki.xalitoria.com/xali-menu/). Drop a jar into your extensions folder to connect XaliMenu to plugins like EssentialsX — adding warp menus, home menus, kit selectors, previews, and an in-game kit editor without touching the other plugin.

## XaliMenu Words Used in This Wiki

- **Catalog** — A live list (like your homes or server warps) that fills menu pages automatically.
- **Condition** — A yes/no check (like "does the player have a home?" or "is this kit ready?").
- **Action** — What happens when a player clicks a button (like warping or claiming a kit).
- **Item property** — Extra info added to a menu item (like automatic kit lore lines).
- **Item source** — A custom icon or item pulled from another plugin (like an exact item inside a kit).
- **Tab completer** — Command suggestions that appear when players press Tab.

> [!IMPORTANT]
> Extension jars are not Paper or Folia plugins. Always put them in `plugins/XaliMenu/extensions/`, never in `plugins/`.

## Features

- **Drop-in extensions** — Works just like PlaceholderAPI expansions. XaliMenu finds every extension inside `plugins/XaliMenu/extensions/` automatically (they will not show up in `/plugins`).
- **Automatic plugin waiting** — Each extension waits until its target plugin enables (such as EssentialsX), turns on automatically, and unloads cleanly if that plugin disables.
- **Tiny, clean jars** — Extension jars include only connector code and default `.conf` menus, reusing XaliMenu and the server runtime.
- **Live reloading** — Run `/xmenu extensions reload` to load new, updated, or removed jars. New one-word commands work right away, while tab completion and removed commands need a server restart.
- **Shipped EssentialsX menus** — Ready-made menus for `/kits`, `/kitpreview`, `/kiteditor`, `/xes`, `/xesw`, `/xesh`, and `/xesk`.

### Available Extensions

| Module | Jar File | Extensions Inside | Target Plugin | Summary |
|---|---|---|---|---|
| `essentials` | `xali-menu-ext-essentials-<version>.jar` | `essentials`, `kits` | [EssentialsX](https://essentialsx.net/) | One jar adding two extensions: `essentials` (warps, homes, kits, `/back`, `/afk`, player states) and `kits` (kit selector, exact-item preview, in-game kit editor). See [EssentialsX Extension](EssentialsX-Extension). |

## Requirements

| Requirement | Version | Notes |
|---|---|---|
| Server | [Paper](https://papermc.io/downloads/paper) or [Folia](https://papermc.io/software/folia) `26.2+` | Folia servers need a Folia-compatible build of the target plugin. |
| Java | Java 25 | Matches Paper/Folia `26.2+` and XaliMenu. |
| [XaliMenu](https://wiki.xalitoria.com/xali-menu/) | `0.8.0+` (`0.12.0+` recommended) | `0.8.0+` adds shipped menu folders; `0.12.0+` loads extensions early so shipped commands register at startup. |
| Target plugin | Varies | The `essentials` jar requires EssentialsX `2.21.2` or newer (tested on `2.22`). |

## Quick Start

1. Download `xali-menu-ext-essentials-<version>.jar` from [Releases](https://github.com/Xalitoria/xali-menu-ext/releases) or follow [Building from Source](Installation#building-from-source).
2. Make sure XaliMenu and EssentialsX are in `plugins/`, then copy the extension jar into `plugins/XaliMenu/extensions/`.
3. Start the server, or run `/xmenu extensions reload` if it is already running.
4. Confirm both extensions loaded (`xalimenu.admin`):

   ```text
   /xmenu extensions
   ```

   **What you see in-game:**

   ```text
   Extensions (2):
   essentials 1.1.0 by xalitoria: registered
   kits 1.1.0 by xalitoria: registered
   ```

   *(The jar's download release version and the extension version shown here — `1.1.0` — are numbered separately, so seeing different numbers is normal.)*

5. Try the shipped menus in game:

   - Open the kit selector (claim, preview, edit, create): `/kits`
   - Preview the exact items inside a kit: `/kitpreview tools`
   - Open the compact EssentialsX hub (home, sethome, back, afk, kit): `/xes`
   - Open the paged warps menu: `/xesw`
   - Open the paged homes menu: `/xesh`

On first load, missing default `.conf` files are created in `plugins/XaliMenu/extensions/<id>/menus/`.

> [!NOTE]
> EssentialsX does not grant `essentials.kit` to default players. Grant `essentials.kit`, `essentials.kits.<name>`, and `essentials.showkit` in your permissions plugin so players can use `/kits` and `/kitpreview`.

### Quick Custom Warp Menu Example

Once `xali-menu-ext-essentials-<version>.jar` is loaded, any XaliMenu file can use `essentials:*` and `kits:*` catalogs, actions, and conditions:

**File:** `plugins/XaliMenu/menus/warps-quick.conf`
```hocon
title = "&8Server Warps &7({page}/{pages})"  # Title with page counter
size = 27                                     # 3-row chest
commands = ["warpsmenu"]                      # Opens with /warpsmenu

pages {
    catalog { type = "essentials:warps" }     # Lists warps the player can use
    slots = [10, 11, 12, 13, 14, 15, 16]      # Middle-row slots for warps
    item {
        material = "ender_pearl"
        name = "&b{name}"
        lore = [
            "&7World: &f{world}"
            "&7Click to warp to &f{name}&7."
        ]
        click.any.actions = [
            { type = "essentials:warp", name = "{name}" }
            { type = "close" }
        ]
    }
}
```

**What players see:**

```text
+-------------------------------------+
| Server Warps (1/1)                  |
| [ ] [ ] [ ] [ ] [ ] [ ] [ ] [ ] [ ] |
| [ ] [P] [P] [P] [ ] [ ] [ ] [ ] [ ] |
| [ ] [ ] [ ] [ ] [ ] [ ] [ ] [ ] [ ] |
+-------------------------------------+
Hovering an Ender Pearl [P]:
spawn
World: world
Click to warp to spawn.
```

## Documentation

| Page | Covers |
|---|---|
| [Installation](Installation) | Requirements, installing jars, reloading, editing shipped menus, updating, and building from source. |
| [EssentialsX Extension](EssentialsX-Extension) | Ready-to-use menu examples and complete reference for `essentials` and `kits`. |
| [Development](Development) | Project layout, adding a submodule, `compileOnly` rules, classloading isolation, shipped menus, and tests. |
| [Troubleshooting](Troubleshooting) | Clear fixes for common install, permission, menu, and developer errors. |

## External Resources

- **Web Editor**: [menu.xali.to](https://menu.xali.to) (edit bundled extension menus live)
- **License**: GPL-3.0-or-later ([`LICENSE`](https://github.com/Xalitoria/xali-menu-ext/blob/main/LICENSE))
- **GitHub**: [Xalitoria/xali-menu-ext](https://github.com/Xalitoria/xali-menu-ext) ([Releases](https://github.com/Xalitoria/xali-menu-ext/releases), [Issues](https://github.com/Xalitoria/xali-menu-ext/issues))
- **Documentation**: [XaliMenu Extensions Guide](https://wiki.xalitoria.com/xali-menu/extensions/), [EssentialsX Downloads & Wiki](https://essentialsx.net/wiki/Home.html), [HOCON Specification](https://github.com/lightbend/config/blob/main/HOCON.md)
