# Installation

This page covers requirements, installing extension jars, reloading, editing default menus, updating, removing, and building from source.

## Requirements

| Component | Version | Notes |
|---|---|---|
| [Paper](https://papermc.io/downloads/paper) or [Folia](https://papermc.io/software/folia) | `26.2+` | All extensions are Folia-safe. Folia servers need a Folia-compatible build of the target plugin. |
| Java | Java 25 | Required by Paper/Folia `26.2+` and XaliMenu. |
| [XaliMenu](https://wiki.xalitoria.com/xali-menu/) | `0.8.0+` (`0.12.0+` recommended) | `0.8.0+` adds shipped menu folders; `0.12.0+` loads extensions before command registration so commands like `/kit`, `/kits`, `/kitpreview`, and `/kiteditor` register cleanly on startup. |
| Target plugin | Required | Extensions wait until their target plugin enables (like `Essentials`) and unregister automatically if it disables. |

The `essentials` jar requires **EssentialsX 2.21.2** or newer (tested on **2.22**).

## Installing an Extension Jar

> [!WARNING]
> Always put extension jars in `plugins/XaliMenu/extensions/`, never in `plugins/`. Extension jars are not Paper or Folia plugins and will fail to load if placed directly in `plugins/`.

1. Confirm **XaliMenu** and the target plugin (for example **EssentialsX**) are in `plugins/`.
2. Copy the extension jar — such as `xali-menu-ext-essentials-0.2.2.jar` — into `plugins/XaliMenu/extensions/` (create the folder if XaliMenu has not run yet). One `essentials` jar registers both `essentials` and `kits`.
3. Start the server, or run `/xmenu extensions reload` if it is already running.
4. Verify that both extensions are registered (`xalimenu.admin`):

   ```text
   /xmenu extensions
   /xmenu extensions info essentials
   /xmenu extensions info kits
   ```

   **What you see in-game:**

   ```text
   Extensions (2):
   essentials 1.1.0 by xalitoria: registered
   kits 1.1.0 by xalitoria: registered
   ```

   *(The `0.2.2` jar registers extension version `1.1.0` for both `essentials` and `kits`.)*

   If `Essentials` is not installed or enabled yet, the state shows `waiting for Essentials`.

### Default Commands

| Command | Menu | Notes |
|---|---|---|
| `/kit`, `/kits` | `kits:kits` | Kit selector; requires `essentials.kit`. |
| `/kitpreview <kit>`, `/showkit`, `/kitshow`, `/preview` | `kits:kitpreview` | Exact-item kit preview; requires `essentials.showkit` and `essentials.kits.<kit>`. |
| `/kiteditor <kit>`, `/editkit`, `/kitedit` | `kits:kiteditor` | In-game kit editor; requires `essentials.createkit` (plus `essentials.kits.<kit>` to view or modify an existing kit's items). |
| `/xes` | `essentials:es` | Compact 9-slot EssentialsX hub. |
| `/xesw` | `essentials:esw` | Paged warps menu. |
| `/xesh` | `essentials:esh` | Paged homes menu. |
| `/xesk` | `essentials:esk` | Paged kits menu with text-lore item previews. |

## Reloading

| Command | Effect |
|---|---|
| `/xmenu reload [menu]` | Reloads `config.yml`, language files, and `.conf` menus (including edited files in `plugins/XaliMenu/extensions/<id>/menus/`). Does not rescan extension jars. |
| `/xmenu extensions reload` | Unregisters all extensions, rescans `plugins/XaliMenu/extensions/*.jar`, re-registers extensions, and reloads all menus. |

> [!NOTE]
> Adding or removing one-word `commands` entries in a `.conf` menu needs a server restart to update Minecraft's command list. All other menu edits apply right away on `/xmenu reload`.

## Shipped Default Menus

On first load with the target plugin enabled, each extension writes missing default `.conf` files into its own folder and registers them under its namespace:

- `plugins/XaliMenu/extensions/essentials/menus/` — `essentials:es`, `essentials:esw`, `essentials:esh`, `essentials:esk`
- `plugins/XaliMenu/extensions/kits/menus/` — `kits:kits`, `kits:kitpreview`, `kits:kiteditor`

Managing shipped menus:

- **Your edits stay safe** — Extensions only write files that are missing. Existing files are never overwritten on restart or `/xmenu extensions reload`.
- **Editing** — Edit `.conf` files on disk and run `/xmenu reload`, or run `/xmenu edit` to edit them in XaliMenu's web editor (saves straight back to the extension's folder).
- **Resetting a menu** — Delete or rename the `.conf` file in `plugins/XaliMenu/extensions/<id>/menus/` and run `/xmenu extensions reload` to extract a fresh copy.
- **Old manual copies** — If an older setup left `kits.conf`, `kitpreview.conf`, `kiteditor.conf`, or `es*.conf` in `plugins/XaliMenu/menus/`, the extension logs a helpful reminder and leaves those files untouched. Delete the old copies in `plugins/XaliMenu/menus/` if you want the shipped menus to handle those commands.

## Updating

1. Delete the old jar from `plugins/XaliMenu/extensions/`. Leaving two versions of the same jar causes a duplicate identifier error.
2. Copy the new jar into `plugins/XaliMenu/extensions/`.
3. Run `/xmenu extensions reload` or restart the server.

Unloaded extensions keep their old code active for five minutes in the background so players who already have a menu open are not disrupted during a live reload.

## Removing

1. Delete the jar from `plugins/XaliMenu/extensions/`.
2. Run `/xmenu extensions reload` or restart the server. XaliMenu automatically unregisters all actions, conditions, catalogs, custom items, tab completers, and menu folders from that jar.
3. Optionally delete `plugins/XaliMenu/extensions/kits/` and `plugins/XaliMenu/extensions/essentials/` to remove the saved `.conf` files.

## Building from Source

Build `xali-menu-ext` standalone with the included Gradle wrapper. [`settings.gradle.kts`](https://github.com/Xalitoria/xali-menu-ext/blob/main/settings.gradle.kts) checks your local Maven cache (`mavenLocal()`) first, then fetches dependencies and `net.xalitoria.menu:api` from `https://maven.xali.host/releases`:

```bash
git clone https://github.com/Xalitoria/xali-menu-ext.git
cd xali-menu-ext
./gradlew build
```

The built jar is written to `build/libs/xali-menu-ext-essentials-<version>.jar`. Copy it into `plugins/XaliMenu/extensions/`.

## See Also

- [EssentialsX Extension](EssentialsX-Extension) — Custom menu examples and complete reference for `essentials` and `kits`.
- [Troubleshooting](Troubleshooting) — Common installation, permission, and menu issues.
