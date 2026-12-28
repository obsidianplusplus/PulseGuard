# Administrator commands, permissions and panel
[简体中文](../zh-CN/commands.md) · [English](../en/commands.md)

7.1 adds [200 callable operations and selective activation](compute.md). The service starts disabled. Existing 7.0 functionality remains independent.

In game, use `/pulse` or its full alias `/pulseguard`. Most server consoles omit the leading `/`. With no subcommand the default is `status`. Replace `<required>` and `[optional]` arguments without typing the brackets. World names, coordinates and radii each take one argument. Subcommands are case-insensitive. Tab completion helps with loaded world names. The console can use every command below unless marked “player only”.

## Permissions and scope

| Permission | Default | Scope |
| --- | --- | --- |
| `pulseguard.admin` | `op` | Grants every command and Tab completion, including coordinates, reports, chunk loads, self-teleport, terrain generation and decoration edits. Reserve for trusted administrators. |
| `pulseguard.network.bypass` | `false` | Explicitly exempt this player from send-distance tuning. Grants no administrative access and does not affect world simulation distance. |

`observe` governs automatic intervention. Explicit pre-generation, travel and decoration commands still work, including in excluded worlds. Disabling, reloading or changing mode does not undo terrain already generated or persistent decoration edits.

## Status, diagnostics and exports

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse` | Runs `/pulse status`. The first load sample requires 200 valid ticks after startup or reload. |
| `/pulse help` | List command groups. Unknown commands also show help. Tab completion suggests subcommands, kinds and loaded worlds. |
| `/pulse status` | Show mode, band, mean, P95, peak, ticks over 50 ms, denials and misses, world tuning cost, heap and GC, bursts, chunk preparation and generation progress. The tuning timer covers only the world adjustment pass. |
| `/pulse worlds` | List players, chunks, entities, block entities, view and simulation distance per loaded world. Check ownership, conflicts, exclusions and pending restoration. |
| `/pulse history` | Print up to ten recent load samples in chronological order. The 200-tick window advances by 100 ticks, so adjacent samples overlap. |
| `/pulse doctor` | Suggest checks for heap, GC time deltas, chunk loads and generation, isolated spikes and sustained pressure. No changes are applied. |
| `/pulse incidents` | Show the 12 newest incidents from a 32-entry memory buffer. Covers band changes, burst protection and grouped spikes. Nearby slow ticks may share an entry. |
| `/pulse report` | Queue a local HTML export under `plugins/PulseGuard/reports/pulse-<epoch-ms>.html`. One write at a time with a shared 10-second cooldown. Check logs for completion. Review names, coordinates and stack details before sharing. |
| `/pulse core` | Check Core 7.0.0 detection, processed classes, fingerprint mismatches, transformation failures, optimization counts, disabled groups and classes left unchanged by request. Class-load counts cannot establish runtime frequency or time saved. |
| `/pulse engine` | Show how to preview offline changes and whether the server exposes generation-state queries. The in-game command is read-only. Changes use the separate utility. |

Reports snapshot module data on the main thread and write locally in the background. The time series holds up to 360 samples, about 30 minutes at a steady 20 TPS. Compare P95, P99, peak and slow-tick share together to spot stalls that a mean may conceal.

Core options apply at startup. To isolate pathfinding and collision changes, use `-Dpulseguard.core.disable=path,collision,mob` alongside `-javaagent:PulseGuard-Core-7.0.0.jar` before `-jar`. Restart and check `/pulse core`. Neither `/pulse mode observe` nor `/pulse reload` changes loaded classes. See the [eleven groups](config.md) and [installation steps](core.md).

## Locating hotspots and checking chunks

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse hot [kind]` | Rank the ten busiest world, chunk and kind combinations by event count. Uses the preceding 200-tick window, falling back to the live window only when the entire previous window is empty. Omit kind to rank all kinds together. |
| `/pulse inspect` | Player only. Show entity count and the top eight types in the current chunk. Shared three-second cooldown. |
| `/pulse inspect <world> <chunkX> <chunkZ>` | Also available to console. Integer chunk coordinates must each have magnitude at most 1875000. The world, chunk and entities must already be loaded. Inspection does not request a chunk load. |

### The nine hot filters

`telemetry.events` enables the basic event set. Some kinds can also be enabled individually as shown below. Natural and spawner attempts share a pre-spawn listener, so enabling either quota can expose both counts. Event frequency alone cannot establish CPU cost.

| Command | Collection condition | What is counted |
| --- | --- | --- |
| `/pulse hot redstone` | `telemetry.redstone` = `true` | Redstone events at the event block. |
| `/pulse hot piston` | Basic events or `limits.piston` > 0 | Piston extension at the piston. |
| `/pulse hot natural` | Basic events or `limits.natural` > 0 | Natural attempts for `limits.mob-types` at the spawn location. |
| `/pulse hot spawner` | Basic events or `limits.spawner` > 0 | Listed spawner attempts at the spawner. |
| `/pulse hot drops` | `telemetry.drops` = `true` | Item entity spawn events, counted per event. |
| `/pulse hot hopper` | `telemetry.hopper` = `true` | Inventory searches, including those that lead to no transfer. |
| `/pulse hot tnt` | Basic events or `limits.redstone-tnt` > 0 | TNT priming attempts caused by redstone. |
| `/pulse hot chunks` | `telemetry.events` = `true` | Chunk loads, both existing and newly generated. |
| `/pulse hot firework` | Basic events or `limits.dispenser-firework` > 0 | Firework rockets from dispensers. |

### Chunk versus block coordinates

`inspect`, `hot` and `pregen` use chunk X/Z. Divide each block coordinate by 16 and round down. Block `(-1, 70, 160)` lies in chunk `(-1, 10)`. `travel` takes integer block coordinates. Inspection, travel and generation startup first resolve a loaded world name and can also try namespaced keys such as `minecraft:overworld`.

```text
/pulse hot hopper
/pulse inspect world -1 10
```

## Module details and read-only panel

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse chunks` | Show dispatch conditions and load, generation and unload counts from the last 200 ticks. Up to 12 worlds ranked by generation then loads, with pressure score, suggested reduction and high-pressure windows. |
| `/pulse network` | Show idle and high-ping players, controlled send distances, adjustments, conflicts and errors. Investigate other distance plugins if conflicts occur. |
| `/pulse farms` | Show paths, exemptions, suppression, spawn and breeding caps and budget counters. The five busiest cells use chunk X/Z and a block Y range. Density is estimated. |
| `/pulse machines` | Per-family event counts, projected excess, cancellations, misses and a hotspot. Each leader combines this and the previous window. Coordinates identify the cell origin in blocks, with edge length and cooldown. |
| `/pulse drops` | Show stacks checked, potential and actual reductions by source, skipped or incompatible events and item or XP merge and cancellation totals. Savings count stacks, with item quantity preserved. |
| `/pulse panel` | Player only. Open a 36-slot read-only inventory. Hover for previews. A click rechecks permission on the next tick, closes the menu and prints fresh details to chat. No modules are switched on. |
| `/pulse watch` | Player only. Toggle a personal action bar. After warmup it refreshes band, mean, P95, P99 and heap percentage every 100 ticks. Repeat or disconnect to stop. |

### The twelve panel entries

| Slot (zero-based) | Menu label and meaning | Equivalent command |
| --- | --- | --- |
| 10 | 负载概览 · Load overview | `/pulse status` |
| 11 | 诊断建议 · Diagnostic advice | `/pulse doctor` |
| 12 | 世界与视距 · Worlds and distances | `/pulse worlds` |
| 13 | 区块流量 · Chunk flow | `/pulse chunks` |
| 14 | 发送距离 · Send distance | `/pulse network` |
| 15 | 村民与农场 · Villagers and farms | `/pulse farms` |
| 16 | 物品合批 · Drop coalescing | `/pulse drops` |
| 20 | 机器与电路 · Machines and circuits | `/pulse machines` |
| 21 | 区块热点 · Chunk hotspots | `/pulse hot` |
| 22 | 异常记录 · Incidents | `/pulse incidents` |
| 23 | 前后对照 · A/B results | `/pulse bench` |
| 24 | 主线程采样 · Main-thread sampling | `/pulse trace` |

## Mode changes and reloads

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse mode observe` | Temporarily suspend automatic intervention and try to restore owned world and player settings. Enabled monitoring continues. Manual generation keeps running. |
| `/pulse mode adaptive` | Temporarily allow enabled modules to act when eligible. Disabled settings remain off. |
| `/pulse reload` | Read and validate `settings.yml`. Success reinstates the configured mode, rebuilds listeners and sampling, stops tracing, cancels an in-progress trial and restarts history warmup. Existing generation jobs remain but new dispatch pauses for warmup. Failed validation keeps the live configuration. |
| `/pulse profile` | Legacy migration notice pointing to settings.yml and reload. It cannot switch profiles and is excluded from the 25 active top-level commands. |

Temporary mode changes expire at reload or restart. A mode change cancels an active trial recording. For a persistent change edit `mode` and the desired settings in `settings.yml`, run `/pulse reload`, then verify with `/pulse status` and `/pulse worlds`.

## Slow-stack sampling and A/B comparisons

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse trace` | Defaults to `trace status`. |
| `/pulse trace start [seconds]` | Capture for 10–300 whole seconds of elapsed time, default 60. One session at a time. A worker checks roughly every 25 ms and samples only when the current tick reaches `diagnostics.trace-after-ms`. |
| `/pulse trace status` | Show current or last capture with up to eight leaders. Up to 256 distinct call sites are tracked. One stall can produce multiple samples. Brief stalls may escape sampling. |
| `/pulse trace stop` | End capture early and show results. Export with `report` before starting another capture or reloading. |
| `/pulse bench` | Defaults to `bench status`. |
| `/pulse bench a [seconds]` | Start baseline A. Default 120 seconds, integer range 10–600. Target ticks equal seconds × 20. Completing a new A clears the previous B. |
| `/pulse bench b` | After A completes, record B for the same tick count. Modes and settings stay unchanged. Low TPS can stretch wall time. |
| `/pulse bench status` | Show progress, average online count, mean tick time, P95, P99, slow-tick share and B minus A. A warning appears if the mean player count differs by more than the larger of one player or 15% of A. |
| `/pulse bench cancel` | Cancel only the current recording and retain completed results. One recording can run at a time. |

### A repeatable measurement

Keep the map, player count, route and machine output comparable. Run `/pulse mode observe` and `/pulse bench a 120`. Wait until `/pulse bench status` shows A is complete. Change one condition, wait for load to settle and run `/pulse bench b`. Review `/pulse bench status` and `/pulse report` after B finishes. Record any change to farm output. Negative B-minus-A values indicate lower time or slow-tick share. Repeat with the order reversed to check warm-cache effects.

## Eleven pregeneration operations

One job can run at a time across the server. All five start commands require a loaded world, integer center chunk X/Z and an integer outer radius of 1–128 chunks. The full enclosing square must fit within the world border and game coordinate limits. At radius 8 a square has 289 targets and a disk has 197. Generation writes world data. Back up the world and check disk space first.

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse pregen start <world> <chunkX> <chunkZ> <radius>` | Walk square rings from the center outward. Useful when the spawn area comes first. Query states one at a time where supported and skip loaded or confirmed complete targets. |
| `/pulse pregen region <world> <chunkX> <chunkZ> <radius>` | Group by 32 × 32 chunk region and walk a Hilbert curve within each. When supported, metadata lookahead starts at two and adapts up to eight. Useful for existing terrain and reducing file switches. |
| `/pulse pregen fresh <world> <chunkX> <chunkZ> <radius>` | Use region order and skip state queries while still checking loaded chunks. Intended for mostly new maps. Existing terrain may incur extra load requests. |
| `/pulse pregen circle <world> <chunkX> <chunkZ> <radius>` | Select a disk by chunk-center distance, including the center and outer boundary. Use the same region order and lookahead as `region`. |
| `/pulse pregen ring <world> <chunkX> <chunkZ> <outer> <inner>` | Supply the outer radius first, then the covered inner radius, with `0 ≤ inner < outer`. Follow disk order, skipping the inner disk including its boundary. Inner radius 0 skips only the center chunk. |
| `/pulse pregen status` | Inspect state, traversal, center, radius, excluded inner radius for rings, progress, skips, asynchronous requests, queries, lookahead and fallback. Use `/pulse chunks` for pause reasons. |
| `/pulse pregen pause` | Pause new dispatch and retain in-memory progress. Submitted work can still finish. |
| `/pulse pregen resume` | Clear a manual pause. Load, chunk pressure, heap or player gates can still block dispatch. |
| `/pulse pregen stop` | Stop the job. Wait for pending requests to finish before switching jobs. Generated chunks remain. Use `save` before `stop` to retain a checkpoint. |
| `/pulse pregen save` | Write committed progress from an active or paused job to `plugins/PulseGuard/pregen.checkpoint`. Only the latest manual checkpoint is retained. Save before shutdown. |
| `/pulse pregen restore` | Read the checkpoint when no job or pending request remains. Validate the loaded world by UUID and check borders. Restoration starts paused. Check `status` before `resume`. |

After `/pulse pregen circle world 0 0 4` finishes, run `/pulse pregen ring world 0 0 8 4` to add only the 148 outer targets. This skips any holes in the inner disk. If coverage is uncertain, use `/pulse pregen circle world 0 0 8`. Both shapes support checkpoints. See [coverage and checkpoint formats](chunks.md).

### Waiting, skipping and fallback

For example, `/pulse pregen region world 0 0 8` centers a job on chunk `(0, 0)`. Dispatch requires completed warmup, NORMAL load, mean at or below recovery, P95 below busy, 40 consecutive valid ticks below busy, no burst and passing chunk, heap and player checks. World unload or a border change that excludes the area ends the job.

Generation requests are serial with a four-tick interval after submission. Only status queries can overlap. Progress commits in traversal order. Planning uses a soft 250-microsecond budget and processes up to eight positions per tick. Failed state queries or queries still unfinished at the 100-tick deadline fall back to loaded checks and asynchronous requests. Progress includes skips and can exceed actual new terrain generated.

## Travel to existing terrain and static decorations

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse travel <world> <blockX> <feetY> <blockZ>` | Player only, self only. Use integer block coordinates with Y at the feet. Request existing chunks only. Success centers the player on the block with orientation preserved. |
| `/pulse decor preview` | Player only. Inspect armor stands in the current loaded chunk, reporting eligible stands, existing ownership, conflicts and failures. |
| `/pulse decor freeze` | Player only. Persist a recovery marker and stop ticking eligible armor stands tagged `pulse.static` in this chunk. Record the world and chunk. |
| `/pulse decor thaw` | Player only. Resume ticking for matching UUIDs owned by this plugin in the current chunk. Already active stands only lose their marker. The original tag may be absent. Conflicting markers are skipped. |

### Why travel can be canceled

For `/pulse travel world -1 70 160`, X/Z must lie in `[-29999984, 29999984)` and the block center must fit the world border. Y must exceed the world minimum and be below the world maximum minus one. Feet and head need air above a listed stable full block such as stone, dirt or oak planks. No alternative landing spot is searched.

Each player can have one pending trip, with at most 32 trips globally. Chunk preparation supports 32 distinct in-flight reads, 64 waiters per target and a 200-tick timeout. Stay in place while waiting. Movement, changing worlds, reconnecting, death, permission loss or target unload aborts travel. At commit time the player must be awake, without a vehicle or passengers, at most two blocks tall and one block wide.

The full floor allowlist is `STONE`, `GRANITE`, `DIORITE`, `ANDESITE`, `GRASS_BLOCK`, `DIRT`, `COARSE_DIRT`, `PODZOL`, `COBBLESTONE`, `STONE_BRICKS`, `SMOOTH_STONE`, `DEEPSLATE`, `COBBLED_DEEPSLATE`, `END_STONE`, `NETHERRACK`, `BLACKSTONE`, `OBSIDIAN`, `BRICKS`, `BEDROCK`, `OAK_PLANKS`, `SPRUCE_PLANKS`, `BIRCH_PLANKS`, `ACACIA_PLANKS`, `JUNGLE_PLANKS`, `DARK_OAK_PLANKS`, `MANGROVE_PLANKS`, `CHERRY_PLANKS`, `BAMBOO_PLANKS`, `WARPED_PLANKS`, `CRIMSON_PLANKS`, `PALE_OAK_PLANKS`.

### Checking decoration edits

Add the scoreboard tag `pulse.static` only to decorative stands that need no animation or logic updates. They must be valid, alive, persistent, ticking, invulnerable markers with gravity off. Vehicles, passengers, leashes, swimming, gliding, motion, fall distance, fire or visual fire, freezing, water, lava, bubble columns and potion effects disqualify them. Preview first and freeze in the same chunk. Before uninstalling, revisit every modified chunk and run `thaw`. Inspect UUID conflicts from copied entities separately.

## Offline utility at the server root

Run these in a system terminal. Substitute the actual JAR path. `plan` is read-only. Stop the server and back it up before changes. `--offline` is your confirmation that it has stopped. Each `apply` or `undo` takes one lower-case option. The last two examples apply and reverse a change. Use them separately as needed.

```text
java -jar plugins/PulseGuard-7.1.0.jar plan
java -jar plugins/PulseGuard-7.1.0.jar regions world/region --offline
java -jar plugins/PulseGuard-7.1.0.jar apply lz4 --offline
java -jar plugins/PulseGuard-7.1.0.jar undo lz4 --offline
```

`regions <directory> --offline` samples region metadata read-only. Use a relative path of at most 12 components under the server root ending in `region`, `entities` or `poi`. Links and traversal components are rejected. It examines up to 4,096 directory entries and 64 candidate region files, skipping files larger than 512 MiB. Results show codecs, external references and unreferenced sectors. Those sectors may be reused by future writes, so avoid treating them as reclaimable space.

| Option | Target field | Allowed change | What to verify |
| --- | --- | --- | --- |
| `lz4` | `region-file-compression` | `deflate → lz4` | Affects subsequent region writes. Check map tools and disk capacity. |
| `explosions` | `environment.optimize-explosions` | `false → true` | Enable explosion query optimization. Test chain reactions and check per-world overrides. |
| `cache` | `misc.region-file-cache-size` | `256 → 512` | Increase the region file cache. Watch open handles and memory. |
| `send` | `chunk-loading-advanced.auto-config-send-distance` | `false → true` | Negotiate send range against client distance. Check for other distance managers. |
| `transport` | `use-native-transport` | `false → true` | Allow native networking on supported platforms. |
| `threshold` | `network-compression-threshold` | `256 → 512` | Skip compression for 256–511 byte packets, potentially increasing traffic. |
| `compression` | `misc.compression-level` | `default → 1` | Lower network compression. Compare CPU time and outbound traffic. |
| `palette` | `misc.use-map-color-cache` | `false → true` | Cache map color lookups. Check startup cost and memory. Legacy layouts use `settings` in `bukkit.yml`. |
| `usercache` | `players.save-user-cache-on-stop-only` | `false → true` | Reduce name and UUID cache writes. A crash may lose new cache entries. Legacy layouts use `settings` in `spigot.yml`. |

Check the target file and current value with `plan`. Do not force changes over custom values or missing or duplicate keys. Retain `.pulseguard-<option>.undo` at the server root after applying a change. Undo requires that record and a matching current field. Keep separate configuration and world backups because the record covers one field only.
