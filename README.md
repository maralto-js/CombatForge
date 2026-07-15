# CombatForge

<div align="center">

**Level-based combat scaling & XP engine for Minecraft RPG servers**

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Minecraft](https://img.shields.io/badge/Minecraft-1.21-62B47A?style=for-the-badge&logo=minecraft&logoColor=white)
![Paper](https://img.shields.io/badge/Paper-API-blue?style=for-the-badge)
![License](https://img.shields.io/badge/License-MIT-green?style=for-the-badge)

</div>

---

## What is it?

CombatForge scales **damage and XP by level**. A level 50 mob hits a level 30 player harder than
it hits a level 60 one, and the XP it drops follows the same logic. It works with **any** RPG
plugin — or with none at all.

Free and open source (MIT). No paywall, no phone-home, no telemetry sent anywhere.

---

## Features

- **Level-based damage scaling** — mob→player and player→mob, with configurable clamps.
- **Level-based XP** — `base × clamp(ratio) × elite × damage-share`, configurable per mob.
- **Universal XP delivery** — MMOCore API, any console command, vanilla XP, or nothing.
- **Universal level source** — any PlaceholderAPI placeholder for players; MythicMobs, PDC
  (LevelledMobs), name tags, or a vanilla table for mobs.
- **Anti-farm** — sliding-window diminishing returns per mob type.
- **Overlevel penalty** — stops high-level players from farming starter zones.
- **Player ranking** — all-time kills and XP leaderboard, with PlaceholderAPI placeholders.
- **Daily telemetry** — `/combatforge top` plus a CSV snapshot; warns when one mob dominates XP.
- **Developer API** — a cancellable `CombatXpGainEvent` other plugins can hook.
- **Per-world toggle** — disable everything in lobbies and hubs.
- **Languages** — English, Portuguese and Spanish out of the box.

---

## Requirements

| Dependency | Required | Purpose |
|---|---|---|
| Paper 1.21+ | **Yes** | Base API |
| Java 21 | **Yes** | Compile and runtime |
| PlaceholderAPI | No | Reads player level; exposes CombatForge placeholders |
| MMOCore | No | Player levels and XP delivery via its API |
| MythicMobs | No | Custom mob levels and per-mob XP |
| LevelledMobs | No | Mob levels via PersistentDataContainer |

**Nothing is mandatory beyond Paper and Java.** Without an RPG plugin, every player is treated as
`level.player-default` and you can still use vanilla XP.

---

## Download

Grab the latest jar from [**Releases**](../../releases), or straight from the
[`dist/`](dist) folder in this repo.

## Installation

1. Drop the `.jar` into `plugins/`
2. Start the server
3. Edit `plugins/CombatForge/config.yml` and `plugins/CombatForge/mobs.yml`
4. Run `/combatforge reload`

---

## Configuration

### Level source

CombatForge never invents levels — it reads them from somewhere you choose.

```yaml
level:
  player-placeholder: "%mmocore_level%"   # any PAPI placeholder; "" to disable
  player-default: 1                        # fallback when the placeholder fails
  mob-nametag-pattern: "(?i)(?:lvl?|level)\\.?\\s*(\\d+)"
  read-mob-pdc: true                       # LevelledMobs and similar
```

Mob level resolution order: **MythicMobs → PDC `level` key → name tag → vanilla table**.

### XP delivery

```yaml
xp-delivery:
  mode: mmocore        # mmocore | command | vanilla | none
  give-command: "mmocore admin exp give {player} main {xp}"
```

| Mode | Behaviour |
|---|---|
| `mmocore` | MMOCore API (fastest), falls back to `give-command` |
| `command` | Runs `give-command` in console — works with **any** plugin |
| `vanilla` | Vanilla Minecraft XP |
| `none` | No delivery (telemetry and floating text only) |

Example for AureliumSkills:

```yaml
xp-delivery:
  mode: command
  give-command: "aureliumskills addxp {player} fighting {xp}"
```

### Other blocks

```yaml
language: en           # en | pt | es
worlds:
  disabled: [lobby]    # CombatForge does nothing in these worlds
anti-farm:
  enabled: true
  window-seconds: 600
  dr-decrement: 0.05   # -5% XP per repeated kill of the same mob type
  dr-floor: 0.20       # never below 20%
```

Per-mob base XP, elite multipliers and caps live in `mobs.yml`.

---

## Commands

All commands require `combatforge.admin` (default: OP).

| Command | Description |
|---|---|
| `/combatforge reload` | Reloads `config.yml` and `mobs.yml` |
| `/combatforge status [reset]` | Metrics: uptime, hits, XP, caches |
| `/combatforge debug <on\|off>` | Toggles combat debug logging |
| `/combatforge top [xp\|kills]` | Today's top mobs by XP or kills |
| `/combatforge ranking [xp\|kills]` | All-time player ranking |
| `/combatforge simulate <mobLv> <playerLv>` | Simulates damage and XP for two levels |

Alias: `/cforge`

---

## PlaceholderAPI

| Placeholder | Returns |
|---|---|
| `%combatforge_kills_today%` / `%combatforge_xp_today%` | Server totals for today |
| `%combatforge_top_mob%` / `%combatforge_top_mob_xp%` | Mob with the most XP today |
| `%combatforge_total_kills%` / `%combatforge_total_xp%` | Totals since startup |
| `%combatforge_player_kills%` / `%combatforge_player_xp%` | Current player, all-time |
| `%combatforge_rank_kills%` / `%combatforge_rank_xp%` | Current player's rank |
| `%combatforge_top_kills_name_N%` / `%combatforge_top_kills_value_N%` | Nth player by kills |
| `%combatforge_top_xp_name_N%` / `%combatforge_top_xp_value_N%` | Nth player by XP |

`N` is 1–10. Kills are credited to the player who dealt the most damage to the mob; XP is split by
damage share.

---

## Developer API

`CombatXpGainEvent` fires before XP is delivered. It is cancellable and the amount is mutable —
use it for weekend boosts, arena vetoes, or custom multipliers.

```java
@EventHandler
public void onCombatXp(CombatXpGainEvent event) {
    if (isWeekend()) {
        event.setXp(event.getXp() * 2);
    }
    if (isInArena(event.getPlayer())) {
        event.setCancelled(true);
    }
}
```

Available getters: `getPlayer()`, `getMobId()`, `getMobLevel()`, `getPlayerLevel()`, `getXp()`.

---

## Building

Requires JDK 21 and Maven:

```bash
mvn clean package
```

The jar lands in `target/CombatForge-<version>.jar`. Run the tests with `mvn test`.

---

## Spread the word

CombatForge is free for everyone — no paywall, no license key, no strings attached.

If it helps your server, the only thing I ask in return is that you **share it**: star the repo,
mention it to other server owners, or drop a credit in your `/plugins` list or Discord. That's what
keeps a free project alive and lets more people find it.

Found a bug or have an idea? Open an [issue](../../issues) — feedback counts as spreading the word too.

## License

[MIT](LICENSE) — free to use, modify and redistribute, including on commercial servers.
Attribution is appreciated but not required.
