# Installation

This guide covers requirements, installing extension jars into XaliMenu, reloading, customizing shipped default menus, updating/removing extensions, and building from source.

## Requirements

| Component | Required | Details |
|---|---|---|
| Paper or Folia | 26.x | All XaliMenu extensions run on the player's region thread where required and are Folia-safe. When running Folia, the target plugin (such as EssentialsX) must also be a Folia-compatible build. |
| Java | 25 | Required by Paper/Folia 26.x and XaliMenu. |
| XaliMenu | 0.8.0+ (0.12.0+ recommended) | XaliMenu 0.8.0+ adds `ExtensionContext.registerMenuFolder` for shipped extension menus. XaliMenu 0.12.0+ loads extensions before Brigadier command registration so shipped menu commands (`/kit`, `/kits`, `/kitpreview`, `/kiteditor`, etc.) register cleanly at startup. |
| Target plugin | Yes | Each extension waits until its required plugin enables (for example, `Essentials` for `menu-ext/essentials`) and automatically unregisters if that plugin disables. |

For the `essentials` module, the jar is compiled against EssentialsX 2.21.2 (`net.essentialsx:EssentialsX` and `net.essentialsx:BaseProviders`) and tested on EssentialsX 2.22.

## Installing an Extension Jar

> [!WARNING]
> Place extension jars in `plugins/XaliMenu/extensions/`, **not** in `plugins/`. An extension jar has no `plugin.yml` or `paper-plugin.yml`, so Paper/Folia will reject or ignore it if dropped into `plugins/`.

1. Confirm that XaliMenu and the extension's target plugin are installed in `plugins/`.
2. Copy the extension jar—for example, `xali-menu-ext-essentials-0.2.1.jar`—into:

   ```text
   plugins/XaliMenu/extensions/
   ```

3. Start the server. If the server is already running, load the jar live:

   ```text
   /xmenu extensions reload
   ```

4. Verify that the extensions registered cleanly:

   ```text
   /xmenu extensions
   /xmenu extensions info essentials
   /xmenu extensions info kits
   ```

Both commands require the `xalimenu.admin` permission. An active extension appears with state `registered`; if its target plugin is not enabled yet, it appears as `waiting for [<Plugin>]`.

## Reloading Extensions vs. Reloading Menus

XaliMenu separates menu reloads from extension reloads:

| Command | What It Reloads |
|---|---|
| `/xmenu reload [menu]` | Re-reads `config.yml`, language files, and `.conf` menu files (including edited extension menus in `plugins/XaliMenu/extensions/<id>/menus/`). Leaves extension jars untouched. |
| `/xmenu extensions reload` | Unregisters all extensions, rescans every `.jar` in `plugins/XaliMenu/extensions/`, re-registers extensions, and reloads all menus. |

> [!NOTE]
> Adding or removing one-word `commands` entries (such as `kit` or `kiteditor`) requires a server restart for Brigadier command registration to update cleanly. All other menu edits reload live with `/xmenu reload`.

## Shipped Default Menus and Customization

On first load (once the target plugin is enabled), each extension automatically writes its missing default `.conf` files into its own `menus/` folder and registers that folder with XaliMenu under its namespace:

- `plugins/XaliMenu/extensions/essentials/menus/` — `essentials:es`, `essentials:esw`, `essentials:esh`, `essentials:esk`
- `plugins/XaliMenu/extensions/kits/menus/` — `kits:kits`, `kits:kitpreview`, `kits:kiteditor`

Files written to disk belong to the server administrator:

- **Edits are never overwritten** — The extension only writes files that are missing. Existing files stay untouched across restarts and `/xmenu extensions reload`.
- **Edit on disk or in the web editor** — Edit `.conf` files directly in `plugins/XaliMenu/extensions/<identifier>/menus/` and run `/xmenu reload`, or run `/xmenu edit` to modify namespaced extension menus in XaliMenu's web editor (which saves directly back into the extension's folder while preserving the header comment).
- **Restore a default menu** — Delete or rename the customized `.conf` file in `plugins/XaliMenu/extensions/<identifier>/menus/` and run `/xmenu extensions reload`; the extension extracts a fresh copy of the missing file automatically.
- **Migrating from earlier manual copies** — If you previously copied `kits.conf`, `kitpreview.conf`, `kiteditor.conf`, or `es*.conf` into `plugins/XaliMenu/menus/`, the extension logs an informational notice on startup and leaves your old files untouched. Remove the old copies from `plugins/XaliMenu/menus/` if you want the shipped namespaced menus to own their commands.

## Updating an Extension

1. Delete the older version of the jar from `plugins/XaliMenu/extensions/`. Do not keep two versions of the same extension jar in the folder, or XaliMenu will reject the duplicate identifier.
2. Copy the new jar into `plugins/XaliMenu/extensions/`.
3. Run `/xmenu extensions reload` or restart the server.

XaliMenu closes unloaded extension classloaders five minutes after retirement so players who have a menu open during a live reload are not interrupted.

## Removing an Extension

1. Delete the jar from `plugins/XaliMenu/extensions/`.
2. Run `/xmenu extensions reload` (or restart the server). XaliMenu automatically unregisters all actions, conditions, catalogs, item sources, item properties, tab completers, and menu folders belonging to that extension.
3. Optionally delete the saved menu folders (`plugins/XaliMenu/extensions/kits/` and `plugins/XaliMenu/extensions/essentials/`) if you no longer want the `.conf` files on disk.

## Building from Source

### Inside the Xali Workspace

From the root of the Xali multi-repo workspace, build the extension jars with `scripts/xali`:

```console
user $ scripts/xali build menu-ext --jar
```

Or invoke Gradle directly from the workspace root:

```console
user $ ./gradlew :menu-ext:build
```

The built jar lands in `build/libs/menu-ext/xali-menu-ext-essentials-<version>.jar` (and the newest copy is synced to `build/dist/`).

### Standalone Repository Build

You can build `xali-menu-ext` standalone outside the workspace. Its [`settings.gradle.kts`](https://github.com/Xalitoria/xali-menu-ext/blob/main/settings.gradle.kts) resolves the `mc.xalitoria.conventions` plugin, `mc.xalitoria:xali-catalog`, and `net.xalitoria.menu:api` from `https://maven.xali.host/releases` (and `mavenLocal()` as a fallback):

```console
user $ git clone https://github.com/Xalitoria/xali-menu-ext.git
user $ cd xali-menu-ext
user $ ./gradlew build
```

The jar is created at `essentials/build/libs/essentials-<version>.jar`. Copy it into `plugins/XaliMenu/extensions/`.

## Next Steps

- Explore all catalogs, actions, conditions, item properties, completers, and shipped menus in [EssentialsX Extension](EssentialsX-Extension).
- Run into a problem loading an extension or opening a menu? Check [Troubleshooting](Troubleshooting).
