# XaliMenu Extensions

**XaliMenu Extensions** holds drop-in add-on jars for [XaliMenu](../menu/README.md). Each extension jar goes into `plugins/XaliMenu/extensions/` (not `plugins/`) and adds plugin-specific actions, conditions, catalogs, and shipped menus.

**AI assistance:** We use AI to help write code, tests, and docs. A human carefully reviews and tests everything before release.

> [!WARNING]
> **0.x.x — Early Development:** XaliMenu Extensions is on `0.2.2` and in active development. Extension keys and shipped menus can change between minor updates. Back up your server and check the release notes or commit log before updating.

## Documentation

Read the full guides on the **[Xalitoria Wiki](https://wiki.xalitoria.com/xali-menu-ext/)**, or browse the Markdown sources in [`wiki/`](wiki/):

- [Home](wiki/Home.md) — overview and quick start
- [Installation](wiki/Installation.md) — installing extension jars into `plugins/XaliMenu/extensions/`
- [EssentialsX Extension](wiki/EssentialsX-Extension.md) — warps, homes, kits, interactive kit preview/editor, and shipped menus (`essentials:*`)
- [Development](wiki/Development.md) — building your own XaliMenu extension with safe third-party class isolation
- [Troubleshooting](wiki/Troubleshooting.md) — common loading and menu issues

## Included Extensions

- **`essentials` (`xali-menu-ext-essentials`):** adds EssentialsX catalogs, actions, conditions, and shipped menus (`essentials:kits`, `essentials:kit-preview`, `essentials:kit-editor`, `essentials:homes`, `essentials:warps`).

## Requirements

- **Server:** Paper or Folia `26.2+` on **Java 25**.
- **Required plugins:** [XaliMenu](../menu/README.md) (`0.8.0+`) and each extension's target plugin (EssentialsX `2.21.2+` for `essentials`).

## Building

From the workspace root (see [`../README.md`](../README.md)):

```console
user $ scripts/xali build menu-ext --jar
```

Copy the built jar from `build/libs/menu-ext/` into `plugins/XaliMenu/extensions/`.

## License

Copyright (C) 2026 Xalitoria. Licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`), see [`LICENSE`](LICENSE).
