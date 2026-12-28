<div align="center">

<img src=".github/assets/logo/banner.png" alt="PremiumUUID" width="720">

**Real Mojang UUIDs on offline-mode Paper servers.**<br>
Premium players keep their inventories, stats and permissions.

[![Release](https://img.shields.io/github/v/release/rouri404/premium-uuid?style=plastic&label=release&color=00aa2c)](https://github.com/rouri404/premium-uuid/releases)
[![Modrinth](https://img.shields.io/modrinth/dt/premiumuuid?style=plastic&logo=modrinth&label=downloads&color=00aa2c)](https://modrinth.com/plugin/premiumuuid)
[![Paper](https://img.shields.io/badge/Paper-1.21.1%20%E2%80%93%2026.4.1-00aa2c?style=plastic)](https://premiumuuid.cotoo.dev/reference/compatibility)
[![License](https://img.shields.io/github/license/rouri404/premium-uuid?style=plastic&color=00aa2c)](LICENSE)

<a href="https://modrinth.com/plugin/premiumuuid"><img src=".github/assets/modrinth.png" alt="Download on Modrinth" width="200"></a>

[Documentation](https://premiumuuid.cotoo.dev) · [Releases](https://github.com/rouri404/premium-uuid/releases) · [Português](README.pt.md)

</div>

With `online-mode=false`, every player gets an offline UUID, even those who own Minecraft. PremiumUUID looks up each nickname on the Mojang API at login and, if a premium account exists, gives the player its real UUID.

| `Notch` joins | UUID |
|---------------|------|
| Without the plugin | `b50ad385-829d-3141-a216-7e7d7539ba7f` (offline) |
| With PremiumUUID | `069a79f4-44e9-4726-a5be-fca90e38aaf5` (Mojang) |

> [!CAUTION]
> **PremiumUUID does not verify account ownership.** It only checks that a nickname exists as a premium account. Anyone can join with any premium nickname and get that account's UUID, with full access to its inventory, stats and permissions. **Use it only on private servers where you trust every player.**

## Installation

Requires Paper 1.21.1 or newer and Java 21 or newer.

1. Download the jar from [Modrinth](https://modrinth.com/plugin/premiumuuid) or [GitHub Releases](https://github.com/rouri404/premium-uuid/releases/latest).
2. Put it in your server's `plugins/` folder.
3. Restart the server.

It works out of the box. Installing on a server that already has players? Read [Existing servers](https://premiumuuid.cotoo.dev/guide/existing-server) first: premium players will switch to a new UUID.

## Features

- **Never blocks a login.** If Mojang is slow, down or rate-limiting, an expired cache entry or the offline UUID is used.
- **Persistent cache.** Results are kept on disk with a configurable lifetime, so Mojang is not queried on every join.
- **Per-nickname overrides.** Force the premium check on or off for a single player.
- **Identity-aware bans and whitelist.** The offline and premium UUIDs of a nickname are treated as the same player, and a ban ignores upper and lower case.

## Commands

All commands need the `premiumuuid.admin` permission (default: op). `/puuid` is a shorter alias.

| Command | What it does |
|---------|--------------|
| `/premiumuuid status <nick>` | Shows the cached result and override of a player |
| `/premiumuuid enable <nick>` | Always runs the premium check for that nickname |
| `/premiumuuid disable <nick>` | Never runs it; the player keeps the offline UUID |
| `/premiumuuid reset <nick>` | Removes the override |
| `/premiumuuid clearcache [nick]` | Clears one cache entry, or all of them |
| `/premiumuuid reload` | Reloads `config.yml` |

## Configuration

`plugins/PremiumUUID/config.yml`, with the default values:

```yaml
premium-uuid-enabled: true   # ban and whitelist handling stays active when false

mojang-api:
  timeout-ms: 3000           # limit for a whole lookup

cache:
  file: "uuid-cache.yml"     # changing it requires a restart
  ttl-minutes: 1440          # 24 hours

fallback:
  log-warning: true

logging:
  level: "INFO"              # INFO | DEBUG
```

Every option is explained in the [configuration reference](https://premiumuuid.cotoo.dev/reference/configuration).

## How it works

```mermaid
flowchart LR
    A["Player joins"] --> B{"Premium check on?"}
    B -- "no" --> O["Offline UUID"]
    B -- "yes" --> C{"In cache?"}
    C -- "yes" --> R{"Premium?"}
    C -- "no" --> API["Ask Mojang"]
    API --> R
    R -- "yes" --> P["Mojang UUID"]
    R -- "no" --> O

    style P fill:#00aa2c,stroke:#007b18,color:#fff
    style O fill:#6e7681,stroke:#57606a,color:#fff
```

An override decides the first step; without one, `premium-uuid-enabled` does. The [full flow](https://premiumuuid.cotoo.dev/guide/how-it-works) also covers failures and rate limits.

## Building from source

```bash
./gradlew jar   # Java 21+, output in build/libs/
```

Contributions are welcome: see [CONTRIBUTING.md](CONTRIBUTING.md).

## Partner

Need a server? [RealisticNode](https://realisticnode.com/clients/aff.php?aff=177) offers Minecraft hosting.

*Affiliate link: the project may earn a commission if you buy through it.*

## License

[GNU GPL v3](LICENSE) or later. Copyright (C) 2026 Gabriel Couto.

<sub>Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.</sub>
