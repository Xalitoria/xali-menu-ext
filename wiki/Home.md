# XaliMenu Extensions

**XaliMenu Extensions** (`xali-menu-ext`) is the official collection of standalone extension jars for [XaliMenu](https://github.com/Xalitoria/xali-menu/wiki). Each extension integrates a third-party plugin that has no native XaliMenu support—adding actions, conditions, catalogs, item sources, item properties, tab completers, and shipped default menus without modifying the target plugin or requiring its author.

> [!IMPORTANT]
> Extension jars are **not** Paper or Folia plugins. They have no `plugin.yml` or `paper-plugin.yml` and must be placed in `plugins/XaliMenu/extensions/`, never in `plugins/`.

## Why Extensions Live in `plugins/XaliMenu/extensions/`

Just as PlaceholderAPI loads standalone expansion jars from `plugins/PlaceholderAPI/expansions/`, XaliMenu loads extension jars from `plugins/XaliMenu/extensions/`:

- **Zero plugin bloat** — The server does not register, enable, or list extensions in `/plugins`. XaliMenu discovers every `MenuExtension` class in each jar and manages its lifecycle automatically.
- **Automatic dependency waiting** — Each extension declares its `requiredPlugins`. XaliMenu waits until those plugins enable, registers the extension, unregisters it if a dependency disables, and re-registers it if the dependency comes back.
- **Shared runtime** — Extension jars contain only the integration code and bundled default `.conf` menus. XaliMenu's API, Paper/Folia API, the Kotlin runtime, and the target plugin are already on the server and are never shaded.
- **Live extension reloading** — Add, update, or remove extension jars and apply changes with `/xmenu extensions reload` without restarting the server (adding or removing registered one-word menu commands still requires a restart).

## Available Extensions

| Module | Jar | Extensions Inside | Target Plugin | Summary |
|---|---|---|---|---|
| `essentials` | `xali-menu-ext-essentials-<version>.jar` | `essentials`, `kits` | [EssentialsX](https://essentialsx.net/) | Warps, homes, kits, `back`, and `afk` catalogs/actions/conditions (`essentials`), plus a full kit selector, exact-item kit preview, and in-game kit editor (`kits`). See [EssentialsX Extension](EssentialsX-Extension). |

## Requirements

| Requirement | Version | Notes |
|---|---|---|
| Server | Paper or Folia 26.x | Use a Folia-compatible build of the target plugin when running Folia. |
| Java | Java 25 | Matches the Paper/Folia 26.x and XaliMenu runtime. |
| XaliMenu | 0.8.0+ (0.12.0+ recommended) | 0.8.0+ supports `registerMenuFolder` for shipped extension menus; 0.12.0+ loads extensions before Brigadier command registration so shipped menu commands register cleanly at startup. |
| Target plugin | Varies by extension | For `essentials`, EssentialsX 2.21.2 or newer (tested on 2.22). |

## Quick Start

1. Download `xali-menu-ext-essentials-<version>.jar` from [Releases](https://github.com/Xalitoria/xali-menu-ext/releases) (or [build from source](Installation#building-from-source)).
2. Place the jar in `plugins/XaliMenu/extensions/` (create the folder if XaliMenu has not started yet).
3. Ensure XaliMenu and the target plugin (for example, EssentialsX) are installed in `plugins/`.
4. Start the server, or run `/xmenu extensions reload` if XaliMenu is already running.
5. Verify the extension loaded with `/xmenu extensions` and inspect what it registered with `/xmenu extensions info kits` or `/xmenu extensions info essentials`.

On first load, shipped default menus are extracted automatically into `plugins/XaliMenu/extensions/<identifier>/menus/` and registered under the extension's namespace.

## Wiki Pages

- [Installation](Installation) — Version requirements, installing into `plugins/XaliMenu/extensions/`, reloading, customizing shipped menus, updating/removing, and building from source.
- [EssentialsX Extension](EssentialsX-Extension) — Complete reference for both the `essentials` and `kits` extensions: every catalog, action, condition, item source, item property, tab completer, permission, and bundled menu with real HOCON examples.
- [Development](Development) — Repository layout, adding a new extension submodule, `compileOnly` and classloading isolation rules, bundling default menus with `registerMenuFolder`, and running unit and live bot tests.
- [Troubleshooting](Troubleshooting) — Solutions for common setup issues including installing in `plugins/`, missing target plugins, `NoClassDefFoundError` errors, version mismatches, menu command/namespace collisions, and kit permissions.
