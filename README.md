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
- `settings.voip.enabled.value` - runs the voice chat relay (default `false`), see [Voice chat](#voice-chat)

## Commands

| Command | Permission | Description |
| --- | --- | --- |
| `/clientstatus [player]` | `evolutions.clientstatus` | Shows Beta Evolutions client usage and versions |
| `/nametag <color\|clear> [player]` | `evolutions.client.nametag` | Sets a nametag colour |
| `/eping` | — | Shows your ping for Beta Evolutions clients |
| `/lba <parameters>` | `logblock.lookup` | LogBlock augmented lookup view |
| `/transfer <player> <host> [port]` | `evolutions.transfer` | Sends a Beta Evolutions client to another server |
| `/relay <status\|stats\|mute\|unmute>` (alias `/voip`) | `evolutions.relay` | Shows the VOIP relay and voice mutes players |
| `/vparty <invite\|accept\|deny\|leave\|kick\|list>` | - | Manages your VOIP party |

## Voice chat

ECC-2 can run a UDP relay for proximity voice chat between Beta Evolutions clients. It is off by default.

1. Set `settings.voip.enabled.value` to `true`.
2. Set `settings.voip.address.value` to a hostname or IP that players can reach. The default of `localhost` only works for a client on the same machine.
3. Open the UDP port in `settings.voip.port.value` (default `25866`) to players.
4. Give players `evolutions.client.voip.connect` to hear voice chat and `evolutions.client.voip.talk` to speak. Only players with `evolutions.client.voip.connect` (or op, or `evolutions.client.admin`) are told where the relay is.
5. Restart the server.

Voice carries 128 blocks within one world. Members of a `/vparty` hear each other at any distance and across worlds. `/relay mute <player> [10m|2h|1d]` stops a player's voice being relayed, and mutes are kept in `plugins/ECC-2/voip-muted.yml`.

The relay forwards Opus frames without decoding them. A client has to put the one-time code from its offer in every packet, and the position it reports is replaced with the server's when the two are more than 64 blocks apart.

VOIP used to live in ECC-2-RMC. Run it from one plugin only: both would bind the same port, and ECC-2 now owns `/relay` and `/vparty`, so an ECC-2-RMC that still has VOIP loses those commands. When moving over, copy the `settings.voip` values from `plugins/ECC-2-RMC/config.yml` and copy `plugins/ECC-2-RMC/muted.yml` to `plugins/ECC-2/voip-muted.yml`.

## License

This project is licensed under the MIT License. See [LICENSE.md](LICENSE.md).
