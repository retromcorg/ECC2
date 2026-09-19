# ECC-2 Core

A plugin to complement Beta Evolutions V2, handling packets and other misc features. This is a complete rewrite of Evolutions Client Control.

This repository holds the **core** plugin only. The RetroMC-specific companion (`ECC-2-RMC`) lives separately.

## Building

Requires JDK 25 and Maven.

```bash
mvn clean install
```

The plugin jar is written to `target/ECC-2-<version>.jar`.

## Dependencies

| Plugin | Requirement | Used for |
| --- | --- | --- |
| [Project Poseidon V2](https://github.com/RetroMCOrg/Project-Poseidon-V2) | Required (server) | Packet registration via `ProtocolManager`, modern event API |
| RetroBridge | Required (`depend`) | Economy, permissions, auth, vanish and whois integrations |
| LogBlock | Optional (`softdepend`) | `/lba` augmented lookup view |
| JBans | Optional (`softdepend`) | LMBD ban relays and evidence tokens |

Optional plugins are resolved by presence at startup; when one is missing, the feature is skipped and the rest of the plugin runs normally.

## Configuration

Generated at `plugins/ECC-2/config.yml` on first run. Each option is a pair of keys — `.info` describing it and `.value` holding the setting.

Notable options:

- `settings.debug-logging.value` — verbose logging (default `false`)
- `settings.logblock-ar.value` — enables the `/lba` augmented view (default `true`)
- `settings.server-info.minimum-client-version.value` — lowest Beta Evolutions version permitted to establish communication

## Commands

| Command | Permission | Description |
| --- | --- | --- |
| `/clientstatus [player]` | `evolutions.clientstatus` | Shows Beta Evolutions client usage and versions |
| `/nametag <color\|clear> [player]` | `evolutions.client.nametag` | Sets a nametag colour |
| `/ping` | — | Shows your ping for Beta Evolutions clients |
| `/lba <parameters>` | `logblock.lookup` | LogBlock augmented lookup view |

## License and Source Access

This repository contains proprietary RetroMC software.

Use of the software is governed by [LICENSE.md](LICENSE.md).

Access to and use of the source code by authorized external developers is
additionally governed by the
[SOURCE-ACCESS-ADDENDUM.md](SOURCE-ACCESS-ADDENDUM.md).

Repository access does not grant any rights beyond those expressly provided
under those terms.