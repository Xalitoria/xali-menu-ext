# Installation

This page covers requirements, installing extension jars, reloading, customizing default menus, updating, removing, and building from source.

## Requirements

| Component | Version | Notes |
|---|---|---|
| [Paper](https://papermc.io/downloads/paper) or [Folia](https://papermc.io/software/folia) | 26.x | All extensions are Folia-safe. Folia servers require a Folia-compatible build of the target plugin. |
| Java | 25 | Required by Paper/Folia 26.x and XaliMenu. |
| [XaliMenu](https://wiki.xalitoria.com/xali-menu/) | 0.8.0+ (0.12.0+ recommended) | 0.8.0+ adds `ExtensionContext.registerMenuFolder`; 0.12.0+ loads extensions before Brigadier command registration so commands (`/kit`, `/kits`, `/kitpreview`, `/kiteditor`) register cleanly at startup. |
| Target plugin | Required | Extensions wait until their target plugin enables (such as `Essentials`) and unregister automatically if it disables. |

The `essentials` jar is compiled against EssentialsX 2.21.2 (`net.essentialsx:EssentialsX` and `net.essentialsx:BaseProviders`) and tested on EssentialsX 2.22.

## Installing an Extension Jar

> [!WARNING]
> Place extension jars in `plugins/XaliMenu/extensions/`, never in `plugins/`. Extension jars have no `plugin.yml` or `paper-plugin.yml` and will be rejected or ignored by Paper/Folia in `plugins/`.

1. Confirm XaliMenu and the target plugin (for example, EssentialsX) are installed in `plugins/`.
2. Copy the extension jar—such as `xali-menu-ext-essentials-0.2.1.jar`—into `plugins/XaliMenu/extensions/` (create the directory if XaliMenu has not started yet). The single `essentials` jar registers both the `essentials` and `kits` extensions.
3. Start the server, or run `/xmenu extensions reload` if the server is already running.

Verify the state of installed extensions (`xalimenu.admin`):

```text
/xmenu extensions
/xmenu extensions info essentials
/xmenu extensions info kits
```

Active extensions show state `registered`. If the target plugin has not enabled yet, the state shows `waiting for [Essentials]`.

### Default Commands

| Command | Menu | Notes |
|---|---|---|
| `/kit`, `/kits` | `kits:kits` | Kit selector; requires `essentials.kit`. |
| `/kitpreview <kit>`, `/showkit`, `/kitshow`, `/preview` | `kits:kitpreview` | Exact-item kit preview; requires `essentials.showkit`. |
| `/kiteditor <kit>`, `/editkit`, `/kitedit` | `kits:kiteditor` | In-game kit editor; requires `essentials.createkit`. |
| `/xes` | `essentials:es` | Compact 9-slot EssentialsX hub. |
| `/xesw` | `essentials:esw` | Paged warps list. |
| `/xesh` | `essentials:esh` | Paged homes list. |
| `/xesk` | `essentials:esk` | Paged kits list with text-lore preview. |

## Reloading

| Command | Effect |
|---|---|
| `/xmenu reload [menu]` | Reloads `config.yml`, language files, and `.conf` menus (including edited files in `plugins/XaliMenu/extensions/<id>/menus/`). Does not rescan extension jars. |
| `/xmenu extensions reload` | Unregisters all extensions, rescans `plugins/XaliMenu/extensions/*.jar`, re-registers extensions, and reloads all menus. |

> [!NOTE]
> Adding or removing one-word `commands` entries in a `.conf` menu requires a server restart for Brigadier command registration to update. All other menu edits apply immediately on `/xmenu reload`.

## Shipped Default Menus

On first load with the target plugin enabled, each extension writes missing default `.conf` files into its own directory and registers them under its namespace:

- `plugins/XaliMenu/extensions/essentials/menus/` — `essentials:es`, `essentials:esw`, `essentials:esh`, `essentials:esk`
- `plugins/XaliMenu/extensions/kits/menus/` — `kits:kits`, `kits:kitpreview`, `kits:kiteditor`

Managing these files:

- **Existing files are never overwritten** — Extensions only extract files that do not exist. Edits persist across restarts and `/xmenu extensions reload`.
- **Editing** — Edit `.conf` files on disk and run `/xmenu reload`, or run `/xmenu edit` to modify namespaced menus in XaliMenu's web editor (saves back to the extension's folder and preserves the header comment).
- **Resetting a menu** — Delete or rename the `.conf` file in `plugins/XaliMenu/extensions/<id>/menus/` and run `/xmenu extensions reload` to extract a fresh default copy.
- **Migrating old manual copies** — If earlier setups left `kits.conf`, `kitpreview.conf`, `kiteditor.conf`, or `es*.conf` in `plugins/XaliMenu/menus/`, the extension logs a notice on startup and leaves those files untouched. Remove the old copies from `plugins/XaliMenu/menus/` if the shipped menus should handle those commands.

## Updating

1. Delete the old jar from `plugins/XaliMenu/extensions/`. Keeping two versions of the same jar causes a duplicate identifier error.
2. Copy the new jar into `plugins/XaliMenu/extensions/`.
3. Run `/xmenu extensions reload` or restart the server.

Unloaded extension classloaders remain open for five minutes after retirement so players with an open menu are not interrupted during a live reload.

## Removing

1. Delete the jar from `plugins/XaliMenu/extensions/`.
2. Run `/xmenu extensions reload` or restart the server. XaliMenu unregisters all actions, conditions, catalogs, item sources, item properties, tab completers, and menu folders belonging to that jar.
3. Optionally remove `plugins/XaliMenu/extensions/kits/` and `plugins/XaliMenu/extensions/essentials/` to delete the saved `.conf` files.

## Building from Source

Build `xali-menu-ext` standalone with the included Gradle wrapper. [`settings.gradle.kts`](https://github.com/Xalitoria/xali-menu-ext/blob/main/settings.gradle.kts) resolves the build plugin, version catalog, and `net.xalitoria.menu:api` from `https://maven.xali.host/releases` (falling back to `mavenLocal()`):

```console
user $ git clone https://github.com/Xalitoria/xali-menu-ext.git
user $ cd xali-menu-ext
user $ ./gradlew build
```

The built jar is written to `essentials/build/libs/essentials-<version>.jar`. Copy it into `plugins/XaliMenu/extensions/`.

## See Also

- [EssentialsX Extension](EssentialsX-Extension) — Custom HOCON snippets and full reference for `essentials` and `kits`.
- [Troubleshooting](Troubleshooting) — Common installation, permission, and menu issues.
