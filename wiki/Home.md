# XaliMenu Extensions

**XaliMenu Extensions** (`xali-menu-ext`) provides standalone extension jars for [XaliMenu](https://wiki.xalitoria.com/xali-menu/). Each jar connects XaliMenu to a third-party plugin by adding actions, conditions, catalogs, item sources, item properties, tab completers, and default menus without modifying the target plugin.

> [!IMPORTANT]
> Extension jars are not Paper or Folia plugins. They contain no `plugin.yml` or `paper-plugin.yml` and must be placed in `plugins/XaliMenu/extensions/`, never in `plugins/`.

## How Extensions Work

XaliMenu loads extension jars from `plugins/XaliMenu/extensions/` in the same way PlaceholderAPI loads expansions:

- **Not listed in `/plugins`** — XaliMenu discovers every `MenuExtension` class in each jar and manages its lifecycle directly.
- **Automatic dependency handling** — Each extension declares its `requiredPlugins`. XaliMenu waits until those plugins enable, registers the extension automatically, and unregisters it if a dependency disables.
- **No bundled runtime** — Jars hold only integration code and default `.conf` menus. XaliMenu, Paper/Folia, Kotlin, and the target plugin are already provided by the server.
- **Live reloading** — Run `/xmenu extensions reload` to pick up added, updated, or removed jars. Adding or removing one-word menu commands still requires a server restart.

## Available Extensions

| Module | Jar | Extensions Inside | Target Plugin | Summary |
|---|---|---|---|---|
| `essentials` | `xali-menu-ext-essentials-<version>.jar` | `essentials`, `kits` | [EssentialsX](https://essentialsx.net/) | Single jar providing two extensions: `essentials` (warps, homes, kits, `/back`, `/afk`, player states) and `kits` (kit selector, exact-item kit preview, in-game kit editor). See [EssentialsX Extension](EssentialsX-Extension). |

## Requirements

| Requirement | Version | Notes |
|---|---|---|
| Server | [Paper](https://papermc.io/downloads/paper) or [Folia](https://papermc.io/software/folia) 26.x | Folia servers require a Folia-compatible build of the target plugin. |
| Java | Java 25 | Matches the Paper/Folia 26.x and XaliMenu runtime. |
| [XaliMenu](https://wiki.xalitoria.com/xali-menu/) | 0.8.0+ (0.12.0+ recommended) | 0.8.0+ adds shipped menu folders; 0.12.0+ loads extensions before command registration so shipped menu commands register at startup. |
| Target plugin | Varies | `essentials` requires EssentialsX 2.21.2 or newer (tested on 2.22). |

## Quick Start

1. Download `xali-menu-ext-essentials-<version>.jar` from [Releases](https://github.com/Xalitoria/xali-menu-ext/releases) or follow [building from source](Installation#building-from-source).
2. Confirm XaliMenu and EssentialsX are in `plugins/`, then copy the extension jar into `plugins/XaliMenu/extensions/`.
3. Start the server, or run `/xmenu extensions reload` if the server is already running.

Verify registration as an admin (`xalimenu.admin`):

```text
/xmenu extensions
/xmenu extensions info essentials
/xmenu extensions info kits
```

Test the shipped menus in game:

```text
/kits                # Kit selector (claim, preview, edit, create)
/kitpreview tools    # Exact-item preview of a kit
/xes                 # Compact EssentialsX hub (home, sethome, back, afk, kit)
/xesw                # Paged warps menu
/xesh                # Paged homes menu
```

On first load, missing default `.conf` files are written to `plugins/XaliMenu/extensions/<id>/menus/`.

> [!NOTE]
> EssentialsX does not grant `essentials.kit` to default players. Grant `essentials.kit` and `essentials.kits.<name>` in your permissions plugin if players should use `/kits`.

## Quick Example

Once `xali-menu-ext-essentials-<version>.jar` is loaded, any XaliMenu file can use `essentials:*` and `kits:*` actions, conditions, and catalogs directly:

**File:** `plugins/XaliMenu/menus/warps-quick.conf`
```hocon
title = "&8Server Warps"
size = 27
commands = ["warpsmenu"]
catalog {
    type = "essentials:warps"
    slots = [10, 11, 12, 13, 14, 15, 16]
    template {
        material = "ender_pearl"
        name = "&b{name}"
        lore = ["&7Click to warp to &f{name}&7."]
        click.any.actions = [
            { type = "essentials:warp", warp = "{name}" }
            { type = "close" }
        ]
    }
}
```

## Documentation

| Page | Covers |
|---|---|
| [Installation](Installation) | Requirements, installation, live reloading, customizing shipped menus, updating, and building from source. |
| [EssentialsX Extension](EssentialsX-Extension) | Copy-pasteable HOCON snippets and complete reference for the `essentials` and `kits` extensions. |
| [Development](Development) | Repository layout, adding a submodule, `compileOnly` rules, classloading isolation, shipped menus, and tests. |
| [Troubleshooting](Troubleshooting) | Cause-and-fix recipes for common install, permission, menu, and developer errors. |

## External Resources

- **Web Editor**: [menu.xali.to](https://menu.xali.to) (edit bundled extension menus live)
- **GitHub**: [Xalitoria/xali-menu-ext](https://github.com/Xalitoria/xali-menu-ext) ([Releases](https://github.com/Xalitoria/xali-menu-ext/releases), [Issues](https://github.com/Xalitoria/xali-menu-ext/issues), [License](https://github.com/Xalitoria/xali-menu-ext/blob/main/LICENSE))
- **Documentation**: [XaliMenu Extensions Guide](https://wiki.xalitoria.com/xali-menu/extensions/), [EssentialsX Downloads & Wiki](https://essentialsx.net/wiki/Home.html), [HOCON Specification](https://github.com/lightbend/config/blob/main/HOCON.md)
