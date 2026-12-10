# XaliMenu extensions

**menu-ext** is a set of [XaliMenu](../menu/README.md) [extensions](../menu/README.md#extensions): jars for plugins that have no
XaliMenu support of their own. An extension adds actions, conditions, catalogs, item sources and item properties for such a plugin
without a change to it and without its author, the way a PlaceholderAPI expansion adds placeholders. Each submodule is one jar for
`plugins/XaliMenu/extensions`. None of them is a plugin.

## Contents

- [Installation](#installation): [Requirements](#requirements), [Modules](#modules),
  [Building and installing](#building-and-installing), [Removal](#removal)
- [Essentials](#essentials): [The extensions](#the-extensions), [Menus](#menus), [Permissions](#permissions)
- [Development](#development): [Adding an extension](#adding-an-extension), [Tests](#tests)
- [See also](#see-also)

## Installation

### Requirements

| Plugin | Needed | Purpose |
|---|---|---|
| XaliMenu 0.8.0 or newer | Yes | Loads the jars and registers each extension's shipped menu folder (`registerMenuFolder`). XaliMenu 0.12.0+ also loads extensions before Brigadier command registration so shipped menu commands register cleanly at startup. |
| The plugin an extension is for | Yes | An extension waits until its plugin has enabled, and is taken away when it is disabled. |

### Modules

| Module | Description |
|---|---|
| `menu-ext/essentials` | `mc.xalitoria.menuext.essentials`: EssentialsX warps, homes, kits and `back` and `afk`, and a kit list, preview and editor. `xali-menu-ext-essentials-<version>.jar`. |

### Building and installing

```console
user $ scripts/xali build menu-ext --jar
```

Copy `build/libs/menu-ext/xali-menu-ext-essentials-<version>.jar` into `plugins/XaliMenu/extensions`. The jar is read at
startup and by `/xmenu extensions reload`, which also reads the menus again.

On first load (once EssentialsX is enabled), each extension automatically writes its default menus into its own folder and
registers them with XaliMenu:

- `plugins/XaliMenu/extensions/kits/menus/` (`kits:kits`, `kits:kitpreview`, `kits:kiteditor`)
- `plugins/XaliMenu/extensions/essentials/menus/` (`essentials:es`, `essentials:esw`, `essentials:esh`, `essentials:esk`)

Files already present in those folders belong to the server admin and are never overwritten. If you previously copied any
of those `.conf` files into `plugins/XaliMenu/menus/` by hand, delete the old copies if you want the shipped menus to own
their commands.

The jar holds only the extension and its default menu files: XaliMenu's API, Paper, EssentialsX and the Kotlin runtime are
on the server, so none of them is shaded. It is compiled against EssentialsX 2.21.2 (`net.essentialsx:EssentialsX` and
`BaseProviders` in the version catalog) and has been run on 2.22.

### Removal

Delete the jar and run `/xmenu extensions reload`. Its registered menu folders are unregistered automatically; delete
`plugins/XaliMenu/extensions/kits` and `plugins/XaliMenu/extensions/essentials` as well if you no longer want the saved
menu files on disk.

## Essentials

### The extensions

One jar holds two extensions, so a server that wants only some of it leaves the menus it does not use out.

| Extension | Needs | Adds |
|---|---|---|
| `essentials` | EssentialsX | Catalogs `essentials:warps`, `homes` and `kits`; conditions `essentials:state` (`is = afk\|god\|vanished\|muted\|jailed`), `home` and `kit`; actions `essentials:warp`, `home`, `sethome`, `delhome`, `kit`, `back` and `afk`; item property `essentials:kit-preview`. |
| `kits` | EssentialsX | Catalogs `kits:kits` and `kits:items`; conditions `kits:authorized`, `exists` and `ready`; actions `kits:claim`, `create`, `add-held`, `import-inventory`, `remove-item`, `give-item`, `set-delay` and `delete`; item source `kits:<kit>/<slot>`; item properties `kits:kit-info`, `kit-preview` and `append-lore`; tab completers `@kits:kits`, `preview`, `preview-usable` and `editor`. |

The actions go through EssentialsX's own rules (permissions, delays, fees, the home limit) and answer in its language. Catalogs and
conditions never use EssentialsX's checks that message the player, so opening a menu says nothing in chat. The kit items shown are the
exact stacks EssentialsX gives, made by its own parser, so a preview cannot differ from a kit.

### Menus

Both extensions ship and register their default menus automatically (`plugins/XaliMenu/extensions/kits/menus/` and
`plugins/XaliMenu/extensions/essentials/menus/`):

| Menu id | Commands | Shows |
|---|---|---|
| `kits:kits` (`kits.conf`) | `/kit`, `/kits` | The kits, each with its status and wait: left click claims, right click previews, shift-click edits (with `essentials.createkit`). A button creates a kit. |
| `kits:kitpreview` (`kitpreview.conf`) | `/kitpreview`, `/showkit`, `/kitshow`, `/preview` | What is in a kit. |
| `kits:kiteditor` (`kiteditor.conf`) | `/kiteditor`, `/editkit`, `/kitedit` | Add the held item or the inventory, remove an item, give it, set the delay, delete the kit. Commands and money lines of the kit are kept when its items change. |
| `essentials:es`, `essentials:esw`, `essentials:esh`, `essentials:esk` | `/xes`, `/xesw`, `/xesh`, `/xesk` | A hub, and the warps, homes and kits as paged menus: examples of the first extension. |

None of them replaces `/ekit`, `/ekits`, `/eshowkit`, `/ecreatekit` or `/edelkit`, so EssentialsX's own commands remain
available under their `e`-prefixed names. XaliMenu says in the log which commands its menus take over.

### Permissions

EssentialsX's own nodes decide: `essentials.kit` and `essentials.kits.<name>` to see and claim, `essentials.showkit` to preview,
`essentials.createkit` to edit and `essentials.delkit` to delete. EssentialsX does not give `essentials.kit` to default players, so
they need it to use `/kit` and `/kits`.

## Development

### Adding an extension

1. Make a directory with the plugin's name, with a `build.gradle.kts` that has `compileOnly` dependencies on the XaliMenu API
   (`libs.xali.menu.api`), the Paper API and the plugin, and add it to `include(...)` in `settings.gradle.kts` here and in the
   workspace's `settings.gradle.kts`.
2. Put `MenuExtension` classes in `kotlin/` (a Kotlin `object`, with `Action { }`, `Catalog { }` and `Condition { }` lambdas) or in
   `java/`. A jar may hold several; each is found by its class.
3. Keep every class of the other plugin out of fields, signatures and constructors of the extension class itself: XaliMenu creates it
   before that plugin has enabled. Put them in a nested or private class that `register` reaches later. The test for `essentials` loads
   the classes where no class of EssentialsX can be found, and fails when this is broken.
4. Call `MenuContext.parse` on text an action reads: the catalog's `{name}` values are not filled in before.

The [extension chapter](../menu/README.md#extensions) of XaliMenu says what a context can register.

### Tests

```console
user $ scripts/xali test menu-ext
```

| Test | Shows |
|---|---|
| `EssentialsExtensionsTest` | Both extensions are created and described with no EssentialsX class available, have different identifiers, register every name and menu folder the menu files use, extract missing shipped menus without overwriting admin edits, and detect earlier manual copies. |

The behavior on a server is in the live tests: `menu/live/setup.sh` with `XM_ESSENTIALS=<EssentialsX jar>` installs the jar (which
ships its own menus), and `node /tmp/xm-live/bot/kits.js` and `bot/essentials.js` drive them (see the
[live tests](../menu/live/README.md#usage); they need `op Tester` for the admin run). The sources of the bots are in
`essentials/live/bot`.

## See also

- [XaliMenu](../menu/README.md), its [extensions](../menu/README.md#extensions) and [`CONTRIBUTING.md`](../menu/CONTRIBUTING.md)
- [Workspace README](../README.md)

## License

Copyright (C) 2026 Xalitoria. Licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`), see [`LICENSE`](LICENSE).
