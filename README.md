# ECC-2 Core

A plugin to complement Beta Evolutions V2, handling packets and other misc features. This is a complete rewrite of Evolutions Client Control.

This repository holds the **core** plugin only. The RetroMC-specific companion (`ECC-2-RMC`) lives separately.

## Compatibility

ECC-2 is built in two server variants from the same source. Install the one that matches your server:

| Server | Jar | Java |
| --- | --- | --- |
| Project Poseidon V1 (1.x) | `ECC-2-Poseidon-V1-<version>.jar` | 8+ |
| [Project Poseidon V2](https://github.com/RetroMCOrg/Project-Poseidon-V2) (2.x) | `ECC-2-Poseidon-V2-<version>.jar` | 25+ |

Both jars are attached to the same GitHub release for each version. Both register as `ECC-2`. Each jar checks the server at startup and disables itself with a console error if it is on the wrong Poseidon line.

Use the matching RetroBridge and JBans builds on each line (`RetroBridge-Poseidon-V1` and `lmbd-poseidon` on V1).

On Poseidon V1, set `settings.packet-events.enabled` to `true` in `poseidon.yml`. It is off by default, and without it ECC-2 never receives anything from clients (it logs an error at startup).

Poseidon V1 cannot release a packet id, so on V1 the plugin needs a full server restart after being disabled or reloaded.

### BungeePoseidon proxy

ECC-2-Bungee is a separate plugin for a [BungeePoseidon](https://github.com/legacyminecraft/BungeePoseidon) proxy. Its API covers the handshake result (`isBetaEvoClient`, `getClientStatus`) and cookies. The server variants can still run on the backends.

- It registers packets 221 and 222 in the proxy so Beta Evolutions packets reach the backends.
- A Beta Evolutions V2 login is held until the client answers the proxy's handshake (at most 10 s), so the API already works in `LoginEvent` and `PostLoginEvent`.
- Cookie callbacks run on a proxy thread. Start the proxy with `-Decc.debug=true` for debug logging.

## Building

Requires JDK 25 and Maven. The V1 variant compiles with `--release 8` on the same JDK.

```bash
mvn clean install
```

This produces `poseidon-v1/target/ECC-2-Poseidon-V1-<version>.jar`, `poseidon-v2/target/ECC-2-Poseidon-V2-<version>.jar` and `bungee/target/ECC-2-Bungee-<version>.jar`. Build only one variant with `mvn -pl poseidon-v1 package`, `mvn -pl poseidon-v2 package` or `mvn -pl bungee package`.

Layout:

- `common/src/main` - sources and `plugin.yml` shared by both variants. This is not a Maven module; each variant adds it to its build.
- `poseidon-v1` - Poseidon V1 variant: its own server, RetroBridge and JBans dependencies, plus V1-only classes.
- `poseidon-v2` - Poseidon V2 variant: the same for V2.
- `bungee` - BungeePoseidon proxy plugin. It does not use `common`; it shares only `evolutions-core` with the server variants.

A class that has to differ between Poseidon lines goes in both `poseidon-v1/src/main/java` and `poseidon-v2/src/main/java` under the same package and name, and not in `common`. Those are the two packets, the `platform` package (packet registration and sending, priority-annotated listeners, the wrong-server check) and the three Bukkit events ECC-2 fires (`ClientHandshakeEvent`, `ModChannelMessageEvent`, `ModChannelRegistrationEvent`).

On Poseidon V1 those three events are legacy named custom events. A plugin listening for them on V1 must put its `@EventHandler` methods on a listener that implements `com.legacyminecraft.poseidon.event.PoseidonCustomListener`.

Maven coordinates (`org.retromc.evolution`): `ECC-2` is the V2 variant, as before, `ECC-2-V1` is the V1 variant, and `ECC-2-Bungee` is the proxy plugin.

## Dependencies

| Plugin | Requirement | Used for |
| --- | --- | --- |
| Project Poseidon V1 or V2 | Required (server) | Packet registration and the event API |
| RetroBridge | Required (`depend`) | Economy, permissions, auth, vanish and whois integrations |
| LogBlock | Optional (`softdepend`) | `/lba` augmented lookup view |
| JBans | Optional (`softdepend`) | LMBD ban relays and evidence tokens |

Optional plugins are resolved by presence at startup; when one is missing, the feature is skipped and the rest of the plugin runs normally.

## Configuration

Generated at `plugins/ECC-2/config.yml` on first run. Each option is a pair of keys — `.info` describing it and `.value` holding the setting.

Notable options:

- `settings.debug-logging.value` — verbose logging (default `false`)
- `settings.logblock-ar.value` — enables the `/lba` augmented view (default `true`)
- `settings.ping-alias.value` — registers `/ping` as an alias for `/eping` (default `true`)
- `settings.server-info.minimum-client-version.value` — lowest Beta Evolutions version permitted to establish communication

## Commands

| Command | Permission | Description |
| --- | --- | --- |
| `/clientstatus [player]` | `evolutions.clientstatus` | Shows Beta Evolutions client usage and versions |
| `/nametag <color\|clear> [player]` | `evolutions.client.nametag` | Sets a nametag colour |
| `/eping` | — | Shows your ping for Beta Evolutions clients |
| `/lba <parameters>` | `logblock.lookup` | LogBlock augmented lookup view |

## License and Source Access

This repository contains proprietary RetroMC software.

Use of the software is governed by the Evolution Client Control Licence,
Version 2.0. The full terms are
[kept with the other RetroMC licences](https://github.com/retromcorg/.github/blob/main/licenses/Evolution-Client-Control-Licence-2.0.md).

Access to and use of the source code by authorized external developers is
covered by section 5 of that licence.

Repository access does not grant any rights beyond those expressly provided
under those terms.