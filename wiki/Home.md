# XaliMenu Extensions

**XaliMenu Extensions** (`xali-menu-ext`) provides official drop-in extension jars for [XaliMenu](https://wiki.xalitoria.com/xali-menu/). Each jar connects XaliMenu to a third-party plugin by adding actions, conditions, paged lists, custom items, tab completers, and ready-to-use default menus — without changing the other plugin.

> [!IMPORTANT]
> Extension jars are not Paper or Folia plugins. Always put them in `plugins/XaliMenu/extensions/`, never in `plugins/`.

## Features

- **Drop-in extensions** — Works just like PlaceholderAPI expansions. XaliMenu finds every extension inside `plugins/XaliMenu/extensions/` automatically (they will not appear in `/plugins`).
- **Automatic dependency tracking** — Each extension waits until its target plugin enables (such as EssentialsX), activates automatically, and unregisters cleanly if that plugin disables.
- **Tiny, clean jars** — Extension jars include only integration code and default `.conf` menus, reusing XaliMenu and the server's runtime.
- **Live reloading** — Run `/xmenu extensions reload` to load new, updated, or removed jars. Newly added one-word menu commands run right away, while tab completion and removing previously registered ones still need a server restart.
- **Shipped EssentialsX menus** — Ready-made menus for `/kits`, `/kitpreview`, `/kiteditor`, `/xes`, `/xesw`, `/xesh`, and `/xesk`.

### Available Extensions

| Module | Jar File | Extensions Inside | Target Plugin | Summary |
|---|---|---|---|---|
| `essentials` | `xali-menu-ext-essentials-<version>.jar` | `essentials`, `kits` | [EssentialsX](https://essentialsx.net/) | One jar (jar release `0.2.2`, extension version `1.1.0`) adding two extensions: `essentials` (warps, homes, kits, `/back`, `/afk`, player states) and `kits` (kit selector, exact-item preview, in-game kit editor). See [EssentialsX Extension](EssentialsX-Extension). |

## Requirements

| Requirement | Version | Notes |
|---|---|---|
| Server | [Paper](https://papermc.io/downloads/paper) or [Folia](https://papermc.io/software/folia) `26.2+` | Folia servers need a Folia-compatible build of the target plugin. |
| Java | Java 25 | Matches Paper/Folia `26.2+` and XaliMenu. |
| [XaliMenu](https://wiki.xalitoria.com/xali-menu/) | `0.8.0+` (`0.12.0+` recommended) | `0.8.0+` adds shipped menu folders; `0.12.0+` loads extensions early so shipped commands register at startup. |
| Target plugin | Varies | The `essentials` jar requires EssentialsX `2.21.2` or newer (tested on `2.22`). |

## Quick Start

1. Download `xali-menu-ext-essentials-0.2.2.jar` from [Releases](https://github.com/Xalitoria/xali-menu-ext/releases) or follow [Building from Source](Installation#building-from-source).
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

   *(Jar version `0.2.2` registers extension version `1.1.0` for both `essentials` and `kits`.)*

5. Try the shipped menus in game:

   ```text
   /kits                # Kit selector (claim, preview, edit, create)
   /kitpreview tools    # Exact-item preview of a kit
   /xes                 # Compact EssentialsX hub (home, sethome, back, afk, kit)
   /xesw                # Paged warps menu
   /xesh                # Paged homes menu
   ```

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
- **GitHub**: [Xalitoria/xali-menu-ext](https://github.com/Xalitoria/xali-menu-ext) ([Releases](https://github.com/Xalitoria/xali-menu-ext/releases), [Issues](https://github.com/Xalitoria/xali-menu-ext/issues), [License](https://github.com/Xalitoria/xali-menu-ext/blob/main/LICENSE))
- **Documentation**: [XaliMenu Extensions Guide](https://wiki.xalitoria.com/xali-menu/extensions/), [EssentialsX Downloads & Wiki](https://essentialsx.net/wiki/Home.html), [HOCON Specification](https://github.com/lightbend/config/blob/main/HOCON.md)
