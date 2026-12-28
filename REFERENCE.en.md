# PulseGuard 7.1.0 · Command and settings reference

[简体中文](REFERENCE.md) · [English](REFERENCE.en.md)　/　[Wiki HTML](Wiki.html#en/commands) · [Wiki Markdown](wiki/en/commands.md)

[Paper performance toolkit](README.en.md) · [Operator handbook](OPERATIONS.en.md) · [Technical handbook](TECHNICAL.en.md) · [200 compute operations](COMPUTE.en.md) · [Release notes](CHANGELOG.en.md)

<a id="pg-toc"></a>

## Contents

1. [Administrator commands, permissions and panel](#pg-commands)
2. [Complete settings.yml reference](#pg-settings)
3. [Configuration and migration](#pg-config)

<a id="pg-commands"></a>

## Administrator commands, permissions and panel

7.1 adds [200 callable operations and selective activation](wiki/en/compute.md). The service starts disabled. Existing 7.0 functionality remains independent.

In game, use `/pulse` or its full alias `/pulseguard`. Most server consoles omit the leading `/`. With no subcommand the default is `status`. Replace `<required>` and `[optional]` arguments without typing the brackets. World names, coordinates and radii each take one argument. Subcommands are case-insensitive. Tab completion helps with loaded world names. The console can use every command below unless marked “player only”.

### Permissions and scope

| Permission | Default | Scope |
| --- | --- | --- |
| `pulseguard.admin` | `op` | Grants every command and Tab completion, including coordinates, reports, chunk loads, self-teleport, terrain generation and decoration edits. Reserve for trusted administrators. |
| `pulseguard.network.bypass` | `false` | Explicitly exempt this player from send-distance tuning. Grants no administrative access and does not affect world simulation distance. |

`observe` governs automatic intervention. Explicit pre-generation, travel and decoration commands still work, including in excluded worlds. Disabling, reloading or changing mode does not undo terrain already generated or persistent decoration edits.

### Status, diagnostics and exports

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

Core options apply at startup. To isolate pathfinding and collision changes, use `-Dpulseguard.core.disable=path,collision,mob` alongside `-javaagent:PulseGuard-Core-7.0.0.jar` before `-jar`. Restart and check `/pulse core`. Neither `/pulse mode observe` nor `/pulse reload` changes loaded classes. See the [eleven groups](#pg-config) and [installation steps](wiki/en/core.md).

### Locating hotspots and checking chunks

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse hot [kind]` | Rank the ten busiest world, chunk and kind combinations by event count. Uses the preceding 200-tick window, falling back to the live window only when the entire previous window is empty. Omit kind to rank all kinds together. |
| `/pulse inspect` | Player only. Show entity count and the top eight types in the current chunk. Shared three-second cooldown. |
| `/pulse inspect <world> <chunkX> <chunkZ>` | Also available to console. Integer chunk coordinates must each have magnitude at most 1875000. The world, chunk and entities must already be loaded. Inspection does not request a chunk load. |

#### The nine hot filters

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

#### Chunk versus block coordinates

`inspect`, `hot` and `pregen` use chunk X/Z. Divide each block coordinate by 16 and round down. Block `(-1, 70, 160)` lies in chunk `(-1, 10)`. `travel` takes integer block coordinates. Inspection, travel and generation startup first resolve a loaded world name and can also try namespaced keys such as `minecraft:overworld`.

```text
/pulse hot hopper
/pulse inspect world -1 10
```

### Module details and read-only panel

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse chunks` | Show dispatch conditions and load, generation and unload counts from the last 200 ticks. Up to 12 worlds ranked by generation then loads, with pressure score, suggested reduction and high-pressure windows. |
| `/pulse network` | Show idle and high-ping players, controlled send distances, adjustments, conflicts and errors. Investigate other distance plugins if conflicts occur. |
| `/pulse farms` | Show paths, exemptions, suppression, spawn and breeding caps and budget counters. The five busiest cells use chunk X/Z and a block Y range. Density is estimated. |
| `/pulse machines` | Per-family event counts, projected excess, cancellations, misses and a hotspot. Each leader combines this and the previous window. Coordinates identify the cell origin in blocks, with edge length and cooldown. |
| `/pulse drops` | Show stacks checked, potential and actual reductions by source, skipped or incompatible events and item or XP merge and cancellation totals. Savings count stacks, with item quantity preserved. |
| `/pulse panel` | Player only. Open a 36-slot read-only inventory. Hover for previews. A click rechecks permission on the next tick, closes the menu and prints fresh details to chat. No modules are switched on. |
| `/pulse watch` | Player only. Toggle a personal action bar. After warmup it refreshes band, mean, P95, P99 and heap percentage every 100 ticks. Repeat or disconnect to stop. |

#### The twelve panel entries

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

### Mode changes and reloads

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse mode observe` | Temporarily suspend automatic intervention and try to restore owned world and player settings. Enabled monitoring continues. Manual generation keeps running. |
| `/pulse mode adaptive` | Temporarily allow enabled modules to act when eligible. Disabled settings remain off. |
| `/pulse reload` | Read and validate `settings.yml`. Success reinstates the configured mode, rebuilds listeners and sampling, stops tracing, cancels an in-progress trial and restarts history warmup. Existing generation jobs remain but new dispatch pauses for warmup. Failed validation keeps the live configuration. |
| `/pulse profile` | Legacy migration notice pointing to settings.yml and reload. It cannot switch profiles and is excluded from the 25 active top-level commands. |

Temporary mode changes expire at reload or restart. A mode change cancels an active trial recording. For a persistent change edit `mode` and the desired settings in `settings.yml`, run `/pulse reload`, then verify with `/pulse status` and `/pulse worlds`.

### Slow-stack sampling and A/B comparisons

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

#### A repeatable measurement

Keep the map, player count, route and machine output comparable. Run `/pulse mode observe` and `/pulse bench a 120`. Wait until `/pulse bench status` shows A is complete. Change one condition, wait for load to settle and run `/pulse bench b`. Review `/pulse bench status` and `/pulse report` after B finishes. Record any change to farm output. Negative B-minus-A values indicate lower time or slow-tick share. Repeat with the order reversed to check warm-cache effects.

### Eleven pregeneration operations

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

After `/pulse pregen circle world 0 0 4` finishes, run `/pulse pregen ring world 0 0 8 4` to add only the 148 outer targets. This skips any holes in the inner disk. If coverage is uncertain, use `/pulse pregen circle world 0 0 8`. Both shapes support checkpoints. See [coverage and checkpoint formats](wiki/en/chunks.md).

#### Waiting, skipping and fallback

For example, `/pulse pregen region world 0 0 8` centers a job on chunk `(0, 0)`. Dispatch requires completed warmup, NORMAL load, mean at or below recovery, P95 below busy, 40 consecutive valid ticks below busy, no burst and passing chunk, heap and player checks. World unload or a border change that excludes the area ends the job.

Generation requests are serial with a four-tick interval after submission. Only status queries can overlap. Progress commits in traversal order. Planning uses a soft 250-microsecond budget and processes up to eight positions per tick. Failed state queries or queries still unfinished at the 100-tick deadline fall back to loaded checks and asynchronous requests. Progress includes skips and can exceed actual new terrain generated.

### Travel to existing terrain and static decorations

| Command | Behavior, defaults and limits |
| --- | --- |
| `/pulse travel <world> <blockX> <feetY> <blockZ>` | Player only, self only. Use integer block coordinates with Y at the feet. Request existing chunks only. Success centers the player on the block with orientation preserved. |
| `/pulse decor preview` | Player only. Inspect armor stands in the current loaded chunk, reporting eligible stands, existing ownership, conflicts and failures. |
| `/pulse decor freeze` | Player only. Persist a recovery marker and stop ticking eligible armor stands tagged `pulse.static` in this chunk. Record the world and chunk. |
| `/pulse decor thaw` | Player only. Resume ticking for matching UUIDs owned by this plugin in the current chunk. Already active stands only lose their marker. The original tag may be absent. Conflicting markers are skipped. |

#### Why travel can be canceled

For `/pulse travel world -1 70 160`, X/Z must lie in `[-29999984, 29999984)` and the block center must fit the world border. Y must exceed the world minimum and be below the world maximum minus one. Feet and head need air above a listed stable full block such as stone, dirt or oak planks. No alternative landing spot is searched.

Each player can have one pending trip, with at most 32 trips globally. Chunk preparation supports 32 distinct in-flight reads, 64 waiters per target and a 200-tick timeout. Stay in place while waiting. Movement, changing worlds, reconnecting, death, permission loss or target unload aborts travel. At commit time the player must be awake, without a vehicle or passengers, at most two blocks tall and one block wide.

The full floor allowlist is `STONE`, `GRANITE`, `DIORITE`, `ANDESITE`, `GRASS_BLOCK`, `DIRT`, `COARSE_DIRT`, `PODZOL`, `COBBLESTONE`, `STONE_BRICKS`, `SMOOTH_STONE`, `DEEPSLATE`, `COBBLED_DEEPSLATE`, `END_STONE`, `NETHERRACK`, `BLACKSTONE`, `OBSIDIAN`, `BRICKS`, `BEDROCK`, `OAK_PLANKS`, `SPRUCE_PLANKS`, `BIRCH_PLANKS`, `ACACIA_PLANKS`, `JUNGLE_PLANKS`, `DARK_OAK_PLANKS`, `MANGROVE_PLANKS`, `CHERRY_PLANKS`, `BAMBOO_PLANKS`, `WARPED_PLANKS`, `CRIMSON_PLANKS`, `PALE_OAK_PLANKS`.

#### Checking decoration edits

Add the scoreboard tag `pulse.static` only to decorative stands that need no animation or logic updates. They must be valid, alive, persistent, ticking, invulnerable markers with gravity off. Vehicles, passengers, leashes, swimming, gliding, motion, fall distance, fire or visual fire, freezing, water, lava, bubble columns and potion effects disqualify them. Preview first and freeze in the same chunk. Before uninstalling, revisit every modified chunk and run `thaw`. Inspect UUID conflicts from copied entities separately.

### Offline utility at the server root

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

[Contents](#pg-toc) · [Read this page](wiki/en/commands.md)

---

<a id="pg-settings"></a>

## Complete settings.yml reference

Defaults come from the bundled `plugins/PulseGuard/settings.yml`. A dot in a path indicates a nested YAML section. Edit the existing file and keep unused keys in place. Disabled modules also undergo validation. Indent with spaces, leave numbers and Booleans unquoted and quote the machine action `'off'`. Both endpoints are inclusive unless an open interval or strict comparison is shown. A period of 20 server ticks is about one second only at 20 TPS.

### File and runtime state

An existing `settings.yml` takes precedence. When it is missing, the plugin writes defaults or migrates the old `config.yml` and optional `advanced.yml`, leaving the originals untouched. Migration requires `config.yml` if `advanced.yml` exists. After migration the legacy files are ignored. Back up your settings and run `/pulse reload`. Validation failure keeps the running configuration intact. On initial load it disables the plugin. Existing files do not automatically receive every new key.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `mode` | `adaptive` | Text `adaptive, observe` | Mode after startup or reload. `adaptive` permits enabled modules to act. `observe` limits automatic work to measurement and estimates. Use `/pulse mode observe` for a temporary test. |
| `excluded-worlds` | `[]` | String list | Case-sensitive nonblank world names. `[]` excludes none. Use `[world_event, world_build]` to exempt event maps from automatic intervention and hotspot collection. Explicit admin operations can still access them. |

### Load detection and recovery

Warmup takes 200 valid ticks. Every 100 ticks the governor evaluates the mean and 95th percentile (P95) of the last 200 ticks. A change requires consecutive qualifying checks and moves only one band at a time. R, B and C are recovery, busy and critical thresholds in milliseconds, with `0 < R < B < C ≤ 1000`.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `load.recover-ms` | `32` | Number `(0,1000] ms` | R. BUSY recovers when mean ≤ R and P95 < B. Generation also needs mean ≤ R. Very low values delay recovery. |
| `load.busy-ms` | `41` | Number `(0,1000] ms` | B. NORMAL rises if P95 ≥ B and either mean ≥ B or P95 ≥ C. Check baseline P95 before lowering. |
| `load.critical-ms` | `52` | Number `(0,1000] ms` | C. BUSY rises if P95 ≥ C and either mean ≥ C or P95 ≥ 1.5 × C. CRITICAL steps down if mean < B and P95 < C. Tune from peak traffic. |
| `load.enter-checks` | `2` | Integer `1…60` | Qualifying checks to move up. Increase to ignore short peaks at the cost of a slower response. |
| `load.exit-checks` | `4` | Integer `1…120` | Qualifying checks to move down. Increase to reduce oscillation. Higher values prolong distance reductions. |

### World distances and spawning

Occupied worlds are evaluated every 200 ticks. Each distance moves by at most one chunk per pass. Targets subtract global and local reductions from the captured baseline, bounded by the baseline and floors. Empty worlds move back toward baseline. External edits yield control to the other owner. Pending restoration failures are retried every 1,200 ticks while running.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `distance.view` | `false` | Boolean `true, false` | Allow world view distance to shrink, reducing surrounding chunk work. Leave off if another plugin owns it. |
| `distance.simulation` | `false` | Boolean `true, false` | Allow a smaller simulation radius. Distant farms and entities can stop ticking. Exempt worlds that depend on them. |
| `distance.min-view` | `6` | Integer `2…32` | World view floor in chunks. Effective simulation distance also constrains it. The floor cannot raise baseline view. Start with acceptable visibility. |
| `distance.min-simulation` | `5` | Integer `2…32` | Simulation floor in chunks, capped by baseline. Allow a margin for the far edge of player-operated farms. |
| `distance.busy-reduction` | `1` | Integer `0…30` | Chunks below baseline in BUSY. Set to 0 to leave reductions to local pressure or CRITICAL. |
| `distance.critical-reduction` | `3` | Integer `busy-reduction…30` | Total CRITICAL reduction in chunks relative to baseline, replacing the BUSY value. Must be at least the BUSY reduction. Check both floors. |
| `monster-pacing.enabled` | `false` | Boolean `true, false` | Lengthen the natural monster spawn attempt interval. Nonpositive intervals are preserved. Leave off to retain farm yields. |
| `monster-pacing.busy-factor` | `2` | Integer `1…20` | BUSY interval multiplier. Use 1 for baseline. Growth stops at 1,200 ticks and longer original intervals stay intact. |
| `monster-pacing.critical-factor` | `3` | Integer `busy-factor…20` | Independent CRITICAL multiplier, at least the BUSY factor. Compare hourly yields before keeping it. |

### Chunk hotspots and severe overload protection

Hotspots use separate 200-tick windows. Each world and chunk has counts per event kind. Capacity is shared across worlds. The first five `limits` accept 0 to disable. A nonzero cap can enable its own counter. Only `adaptive` at CRITICAL or during a burst can cancel attempts beyond the quota. Earlier attempts in the same window count. Check `/pulse hot` peaks before accepting gameplay changes.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `telemetry.events` | `false` | Boolean `true, false` | Count loads, listed natural and spawner attempts, piston extensions, redstone TNT priming and dispenser rockets. Disable after hotspot analysis. |
| `telemetry.max-chunks` | `8192` | Integer `128…65536` | Distinct world/chunk pairs per window. New entries beyond capacity pass uncounted. Increase only if misses keep growing in `/pulse status`. |
| `telemetry.redstone` | `false` | Boolean `true, false` | Record redstone events for `hot redstone`. Enable while investigating circuits. Power levels stay unchanged. |
| `telemetry.drops` | `false` | Boolean `true, false` | Track item spawns for `hot drops`. Enable to locate item sources independently of coalescing. |
| `telemetry.hopper` | `false` | Boolean `true, false` | Count hopper inventory searches. Sampling can be costly on dense arrays. Enable briefly. |
| `limits.natural` | `0` | Integer `0…10000000` | Cap listed natural attempts by spawn chunk. Excess attempts can abort spawning early. Leave at 0 for natural spawning. |
| `limits.spawner` | `0` | Integer `0…10000000` | Cap listed attempts by spawner chunk. Nearby spawners share the quota. Measure combined output. |
| `limits.piston` | `0` | Integer `0…10000000` | Cap piston extensions only. Timed machines may desynchronize. Avoid stacking this with local piston enforcement. |
| `limits.redstone-tnt` | `0` | Integer `0…10000000` | Cap TNT primed by redstone only. Test demolition systems on a copy for missed ignitions. |
| `limits.dispenser-firework` | `0` | Integer `0…10000000` | Cap firework rockets from dispensers only. Exempt display worlds. |
| `limits.mob-types` | `[ZOMBIE, SKELETON, SPIDER, CREEPER, CAVE_SPIDER, BLAZE]` | String list | Use case-sensitive Bukkit `EntityType` names available on this server. Types share a quota per source and also affect idle paths. List only intended types. |
| `limits.idle-path-gap` | `0` | Integer `0…100` | Minimum ticks between permitted paths per listed idle mob. 0 disables. Exempts entity targets, names, leashes, riders, passengers and tameable mobs. Check wandering behavior. |

### Chunk pressure and pre-generation gates

Each participating world has a pressure score of 0–4. One or more triggers in a 200-tick window add one point. Every two quiet windows remove one. A score of 2 recommends one extra chunk of reduction and 4 recommends two, with 30 as the total cap. A score of at least 2 in any world pauses pre-generation dispatch independently of distance tuning. Check `/pulse chunks` for the reason.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `chunks.adaptive` | `false` | Boolean `true, false` | Apply local pressure to enabled view or simulation adjustments. Leave off for observation and pre-generation protection alone. |
| `chunks.loaded-limit` | `0` | Integer `0…5000000` | Loaded chunk count per world that adds pressure when reached. 0 disables this trigger. Place above the typical peak. |
| `chunks.world-limits` | `{}` | Map | Map world names to integers from 0 to 5000000 to override `loaded-limit`. In `{world: 12000, lobby: 0}`, lobby opts out of this trigger. |
| `chunks.loads-per-window` | `1800` | Integer `0…1000000` | Per-world loads per 200 ticks. The live sum across participating worlds also pauses dispatch when reached. 0 disables. Allow for routine teleports. |
| `chunks.new-per-window` | `240` | Integer `0…1000000` | Per-world new chunks per 200 ticks. The live sum also pauses dispatch at the threshold. 0 disables. Watch this during exploration. |
| `chunks.heap-percent` | `88` | Integer `50…100` | Heap use at or above this percentage pauses dispatch. A world also gains pressure if loads minus unloads exceed 64 in the same window. Allow headroom above post-GC usage. |
| `chunks.pregen-max-players` | `0` | Integer `0…100000` | Dispatch pauses only above this server-wide online count. Equality is allowed. 0 removes the condition. Use a low positive value for quiet periods. |

### Per-player send distance

Only the radius sent to a client changes. Each check can lower it by up to two chunks, subject to world and client settings. Known external player overrides, excluded worlds, bypass permission, flight, gliding and riding are exempt. The plugin attempts restoration when the player no longer qualifies.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `network.enabled` | `false` | Boolean `true, false` | Enable player checks and send-distance adjustments. Leave off if a plugin already manages per-player distances. |
| `network.idle-seconds` | `240` | Integer `30…86400` | Idle seconds reported by Paper. Applies at every band and takes precedence over latency. Align with your AFK policy. |
| `network.idle-send` | `4` | Integer `2…32` | AFK send cap in chunks. A smaller cap can cause more resends when activity resumes. |
| `network.high-ping-ms` | `220` | Integer `50…5000` | At BUSY or CRITICAL, ping at or above this many ms adds 1 point and at or below 80% removes 1. Score spans 0–5 and acts at 3. Normal latency checks reset it. Allow for distant players. |
| `network.high-ping-send` | `7` | Integer `2…32` | Send cap in chunks for sustained latency. It can reduce chunk traffic while round-trip latency stays unchanged. |
| `network.batch` | `12` | Integer `1…128` | Players checked per five ticks, with at least 60 ticks between checks of one player. Measure batch cost before increasing on large servers. |

### Bursts, incidents and sampling

The burst window runs independently after the first 200 ticks. During a burst, pre-generation pauses and the event caps, farm, machine and drop modules evaluate at CRITICAL. World distances, spawn pacing and player latency checks retain the global band. In `observe`, automatic intervention remains disabled.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `diagnostics.burst-ms` | `125` | Integer `0…2000` | A tick taking at least this many ms counts as a hit. 0 disables burst detection. Keep above routine durations. |
| `diagnostics.burst-ticks` | `8` | Integer `3…20` | Required hits in a rolling 20-tick window. They need not be consecutive. Increase for fewer false alarms. |
| `diagnostics.burst-hold` | `80` | Integer `10…600` | Ticks to hold protection after hits subside. Longer holds reduce oscillation and delay generation recovery. |
| `diagnostics.spike-ms` | `120` | Integer `50…10000` | Slow tick threshold in ms. Spikes are grouped over 100 ticks. Set for noticeable stalls. Diagnostic only. |
| `diagnostics.trace-after-ms` | `75` | Integer `50…2000` | During `/pulse trace start`, allow stack capture once the current main-thread tick reaches this duration in ms. Lower values add sampling opportunities and overhead. |
| `diagnostics.log-alerts` | `true` | Boolean `true, false` | Log global band changes. Disable after diagnosis while retaining incident history. |

### Farm activity and pathfinding

Each cell spans 16 × 16 × 16 blocks. Villagers and livestock are tracked separately. A 512-bit map per cell estimates distinct active UUIDs. The larger estimate from two adjacent 100-tick windows is used. Bitmap collisions and inactive animals can lead to undercounts. Avoid using the estimate as a census. Intervention requires `adaptive`, severe load and sufficient density. Repeat path checks require the same adult, the same target block and no entity target. Trading, sleeping, love mode, damage protection, names, tags and custom persistent data are among the exemptions.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `farm.enabled` | `false` | Boolean `true, false` | Enable event-based activity estimates and farm protection. Inspect `/pulse farms` in observe mode first. |
| `farm.villager-density` | `16` | Integer `2…256` | Active villagers per cell to classify as dense. Compare with ordinary trading hall activity. |
| `farm.livestock-density` | `24` | Integer `2…256` | Combined active cows, pigs, chickens and sheep per cell. Account for all four in mixed pens. |
| `farm.villager-repeat-ticks` | `6` | Integer `0…40` | Repeat path gap in ticks for dense villagers. 0 disables. Verify workstation and bed access. |
| `farm.livestock-repeat-ticks` | `8` | Integer `0…40` | Repeat path gap in ticks for dense livestock. 0 disables. Check movement and feeding response. |
| `farm.interaction-grace` | `120` | Integer `20…1200` | Exemption in ticks after a player interacts or a mob takes damage. Extend for frequently tended pens. |
| `farm.breeding-limit` | `0` | Integer `0…10000` | Eligible births per group and cell per 100 ticks at the mother’s position. Known breeders and attributed breeding causes are exempt. 0 disables. Check automated breeders. |
| `farm.natural-limit` | `0` | Integer `0…10000` | Natural livestock spawns per cell per 100 ticks. 0 disables. The scope and stage differ from `limits.natural`. Avoid restricting the same mob twice. |
| `farm.spawner-limit` | `0` | Integer `0…10000` | Livestock spawner quota per cell per 100 ticks at the spawned mob’s position. 0 disables. Check spawners sharing a landing area. |
| `farm.max-sections` | `2048` | Integer `64…16384` | Cell record limit per table. New locations pass through if full and the oldest entry is still active. Higher limits cost memory. |
| `farm.max-events-per-tick` | `1200` | Integer `16…50000` | Maximum budgeted events admitted per tick. Excess events pass through. Check misses and timing before raising. |
| `farm.budget-micros` | `450` | Integer `50…10000` | Soft budget in microseconds per tick. An in-progress event can overrun, then later work is skipped. Keep well below the tick budget. |

### Local machine budgets

Each enabled family uses a token bucket per world and 3D cell. `side` is the cell edge in blocks. `rate` is the refill per 20 ticks, prorated by elapsed ticks. `burst` is the maximum immediate allowance at full capacity. Each event consumes one token. Nearby machines in the same cell share an allowance. Unknown keys in `machines` and its family sections fail validation.

`'off'` disables the family. `observe` counts projected excess and lets events pass. `critical` allows cancellation at severe load. `busy` allows it in both BUSY and CRITICAL. Cancellation also requires global `adaptive`. Redstone, hoppers and fluids support observation or off only. Compare projected excess with actual cancellations in `/pulse machines`.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `machines.capacity` | `1024` | Integer `64, 128, 256, 512, 1024, 2048, 4096, 8192` | Slots per enabled family. Powers of two only. When all four candidate slots are occupied, a new cell passes untracked. Raise if misses are high. |
| `machines.cooldown-ticks` | `20` | Integer `1…100` | Base cooldown after three excesses in the same cell within 20 ticks. Recurrence can increase this to 2×, 4× and 8×. Backoff resets 100 ticks after cooldown ends. Observe timed circuits first. |

#### Pistons

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `machines.piston.action` | `'off'` | Text `'off', observe, critical, busy` | Extensions only. Cancellation can break timing. Test full cycles. |
| `machines.piston.side` | `8` | Integer `1, 2, 4, 8, 16` | Cell edge in blocks. Size cells to separate adjacent piston banks. |
| `machines.piston.rate` | `12` | Integer `1…100000` | Refill per cell per 20 ticks. Calibrate against extensions over full cycles. |
| `machines.piston.burst` | `18` | Integer `1…100000` | Full capacity per cell. Allow for simultaneous pushes. |

#### Dispensing

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `machines.dispenser.action` | `'off'` | Text `'off', observe, critical, busy` | Acts at `BlockPreDispenseEvent`, broader than the rocket cap. Test consumption and trigger order. |
| `machines.dispenser.side` | `8` | Integer `1, 2, 4, 8, 16` | Cell edge in blocks. Size cells to isolate adjacent arrays. |
| `machines.dispenser.rate` | `16` | Integer `1…100000` | Refill per cell per 20 ticks. Calibrate against sustained dispensing. |
| `machines.dispenser.burst` | `24` | Integer `1…100000` | Full capacity per cell. Allow for synchronized dispensers. |

#### Note blocks

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `machines.note.action` | `'off'` | Text `'off', observe, critical, busy` | Tracks note playback. Cancellation drops notes. Prefer observation for music circuits. |
| `machines.note.side` | `16` | Integer `1, 2, 4, 8, 16` | Cell edge in blocks. Size cells to separate neighboring circuits. |
| `machines.note.rate` | `48` | Integer `1…100000` | Refill per cell per 20 ticks. Calibrate against sustained note density. |
| `machines.note.burst` | `96` | Integer `1…100000` | Full capacity per cell. Allow for simultaneous notes. |

#### Bells

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `machines.bell.action` | `'off'` | Text `'off', observe, critical, busy` | Counts rings without a triggering entity. Observe first because cancellations can affect village responses. |
| `machines.bell.side` | `1` | Integer `1, 2, 4, 8, 16` | Cell edge in blocks. Size cells to measure each bell separately. |
| `machines.bell.rate` | `6` | Integer `1…100000` | Refill per cell per 20 ticks. Calibrate against routine rings without an entity. |
| `machines.bell.burst` | `12` | Integer `1…100000` | Full capacity per cell. Allow for simultaneous rings. |

#### Redstone power

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `machines.redstone.action` | `'off'` | Text `'off', observe` | Observe current changes without rewriting power. Use to investigate fast clocks. |
| `machines.redstone.side` | `1` | Integer `1, 2, 4, 8, 16` | Cell edge in blocks. Size cells to locate individual signal sources. |
| `machines.redstone.rate` | `24` | Integer `1…100000` | Simulated refill per cell per 20 ticks. Calibrate against transitions per clock cycle. |
| `machines.redstone.burst` | `32` | Integer `1…100000` | Simulated capacity per cell. Allow for same-tick transitions. |

#### Hoppers

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `machines.hopper.action` | `'off'` | Text `'off', observe` | Observe inventory lookups only. Counts cannot establish successful transfers. Enable briefly. |
| `machines.hopper.side` | `8` | Integer `1, 2, 4, 8, 16` | Cell edge in blocks. Size cells to group hopper arrays. |
| `machines.hopper.rate` | `250` | Integer `1…100000` | Simulated refill per cell per 20 ticks. Calibrate against sustained lookup volume. |
| `machines.hopper.burst` | `500` | Integer `1…100000` | Simulated capacity per cell. Allow for whole-row lookups. |

#### Fluids

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `machines.fluid.action` | `'off'` | Text `'off', observe` | Observe the origin of water and lava flow events. Enable during diagnosis. Flow remains unchanged. |
| `machines.fluid.side` | `8` | Integer `1, 2, 4, 8, 16` | Cell edge in blocks. Size cells to separate adjacent channels. |
| `machines.fluid.rate` | `140` | Integer `1…100000` | Simulated refill per cell per 20 ticks. Calibrate against sustained flow events. |
| `machines.fluid.burst` | `280` | Integer `1…100000` | Simulated capacity per cell. Allow for updates during release. |

### Coalescing drops in one event

A candidate event needs at least two partial stacks that match both the source allowlist and default item data. Only matching items are packed together. Total item quantity stays the same, while entity count, scatter and pickup timing can change. The module does not scan the ground across events. Test quantities and ownership per source alongside custom loot or auto-pickup plugins.

| Path | Default | Type and range | Effect and tuning advice |
| --- | --- | --- | --- |
| `drops.enabled` | `false` | Boolean `true, false` | Master switch including merge statistics. Enable in `observe` first and inspect `/pulse drops` for estimates. |
| `drops.activate-at` | `BUSY` | Text `NORMAL, BUSY, CRITICAL` | Minimum effective band for coalescing in `adaptive`. NORMAL permits it at every band. Use CRITICAL for severe load only. |
| `drops.mob-loot` | `true` | Boolean `true, false` | Pack allowlisted loot from ordinary mobs, excluding players and named, tagged or persistent-data mobs. Disable for custom loot. |
| `drops.block-break` | `true` | Boolean `true, false` | Pack eligible mining or crop drops still pending in their origin block. Verify custom ores and pickup logic. |
| `drops.harvest` | `true` | Boolean `true, false` | Cover player harvesting of sweet and glow berries. Check hand harvest yields. |
| `drops.shearing` | `true` | Boolean `true, false` | Pack plain wool from player and dispenser shearing. Verify yields by color and collection point. |
| `drops.merge-stats` | `true` | Boolean `true, false` | Count vanilla item and XP orb merge events and cancellations. XP values and Mending are untouched. Disable for packing alone. |
| `drops.max-event-stacks` | `32` | Integer `2…64` | Maximum original stack count per event. Larger events pass untouched. Size for typical drop lists. |
| `drops.max-tick-stacks` | `256` | Integer `max-event-stacks…4096` | Stack checks shared across all worlds per tick. Must cover one maximum event. If the remainder is insufficient, the whole event passes. Check main-thread cost before raising. |

#### Full drop allowlists

These built-in checks are independent of `limits.mob-types`. A source stack must fit entirely into earlier matching stacks. Three ordinary stacks of 40 with a maximum of 64 can become 64 and 56 in the same event by distributing the third stack across the first two. Custom items, full stacks and unrelated items remain untouched.

| Check | Allowed values |
| --- | --- |
| Mob types | `ZOMBIE`, `HUSK`, `DROWNED`, `SKELETON`, `STRAY`, `BOGGED`, `SPIDER`, `CAVE_SPIDER`, `CREEPER`, `SLIME`, `MAGMA_CUBE`, `BLAZE`, `ENDERMAN`, `WITCH`, `GUARDIAN`, `ZOMBIFIED_PIGLIN`, `CHICKEN`, `COW`, `PIG`, `SHEEP`, `RABBIT`, `COD`, `SALMON`, `SQUID`, `GLOW_SQUID` |
| Mob drops | `ROTTEN_FLESH`, `BONE`, `ARROW`, `GUNPOWDER`, `STRING`, `SPIDER_EYE`, `SLIME_BALL`, `MAGMA_CREAM`, `BLAZE_ROD`, `ENDER_PEARL`, `REDSTONE`, `GLOWSTONE_DUST`, `GLASS_BOTTLE`, `STICK`, `SUGAR`, `GOLD_NUGGET`, `PRISMARINE_SHARD`, `PRISMARINE_CRYSTALS`, `FEATHER`, `LEATHER`, `RABBIT_HIDE`, `BEEF`, `COOKED_BEEF`, `PORKCHOP`, `COOKED_PORKCHOP`, `MUTTON`, `COOKED_MUTTON`, `CHICKEN`, `COOKED_CHICKEN`, `RABBIT`, `COOKED_RABBIT`, `COD`, `COOKED_COD`, `SALMON`, `COOKED_SALMON`, `INK_SAC`, `GLOW_INK_SAC` |
| Blocks, plus all blocks ending in `_ORE` | `WHEAT`, `CARROTS`, `POTATOES`, `BEETROOTS`, `NETHER_WART`, `COCOA`, `MELON`, `GLOWSTONE`, `SEA_LANTERN`, `CLAY`, `AMETHYST_CLUSTER`, `GRAVEL`, `BOOKSHELF`, `NETHER_GOLD_ORE`, `NETHER_QUARTZ_ORE`, `GILDED_BLACKSTONE` |
| Block drops | `WHEAT`, `WHEAT_SEEDS`, `CARROT`, `POTATO`, `BEETROOT`, `BEETROOT_SEEDS`, `NETHER_WART`, `COCOA_BEANS`, `MELON_SLICE`, `GLOWSTONE_DUST`, `PRISMARINE_CRYSTALS`, `CLAY_BALL`, `AMETHYST_SHARD`, `FLINT`, `BOOK`, `GOLD_NUGGET`, `QUARTZ`, `REDSTONE`, `LAPIS_LAZULI`, `COAL`, `DIAMOND`, `EMERALD`, `RAW_COPPER`, `RAW_IRON`, `RAW_GOLD` |
| Hand harvest from sweet berry bushes or cave vines | `SWEET_BERRIES`, `GLOW_BERRIES` |
| Player or dispenser shearing on sheep | Material name ends in `_WOOL` |

[Contents](#pg-toc) · [Read this page](wiki/en/settings.md)

---

<a id="pg-config"></a>

## Configuration and migration

7.1 adds [200 callable operations and selective activation](wiki/en/compute.md). The service starts disabled. Existing 7.0 functionality remains independent.

Version 7 stores plugin settings in `plugins/PulseGuard/settings.yml`. Enable features individually, save and use `/pulse reload`. There is no profile selection step. Field names and command arguments are the same in both languages.

Four groups are new in 7.0. Check the [catalog](wiki/en/directions.md) when isolating a subsystem. Earlier item sensing belongs to `ai`, full neighbor ranking to `mob`. Use `-Dpulseguard.core.disable=ai,mob` to isolate both. Earlier integer encoding uses `packet`, new tracking differences use `network`. The groups are independent.

### Upgrading

| Existing files | First load |
|---|---|
| Fresh installation | Creates a commented settings.yml. Distances, entities, items and machines keep their existing behavior |
| 1.0 with config.yml only | Preserves basic settings and telemetry. New network, farm and drop controls stay off |
| 2.0 or 3.0 with both old files | Expands the effective legacy settings and writes a new file. Old files stay unchanged |
| Existing settings.yml | Takes precedence. Editing the old files has no effect. Do not add profile to the new file |

Back up the plugin directory and test migration on a staging copy. Settings from an active legacy preset such as dense may still affect gameplay. If advanced.yml exists alone, the old profile name is invalid or validation fails, read the log and restore a complete backup. The legacy `/pulse profile` command only prints a migration notice.

### Common switches

| Key | Fresh default | Function |
|---|---|---|
| mode | adaptive | Allow enabled controls to react to load. Use observe to suspend automatic interventions |
| excluded-worlds | [] | Case-sensitive world exclusions for automatic controls and hotspots |
| telemetry.events | false | Track chunk loads, natural and spawner attempts, pistons, redstone TNT and dispenser fireworks |
| telemetry.redstone / drops / hopper | false | Independent redstone, item and hopper lookup telemetry |
| distance.view / simulation | false | Dynamic world distances. Can affect farms and loaded areas |
| chunks.adaptive | false | Additional local reductions where distance changes are enabled |
| network.enabled | false | Optional per-player send distance |
| monster-pacing.enabled | false | Increase the interval between natural monster spawn attempts |
| farm.enabled / drops.enabled | false | Dense-area path protection and same-event basic loot batching |
| action under machines | 'off' | Set each machine independently. Quote the off value |
| Numeric limits | 0 | Per-chunk limits and repeated path intervals |

### Disk and ring pregeneration

Choose the shape with each command. No YAML keys are needed. `/pulse pregen circle world 0 0 8` checks the entire radius-8 disk. If the inner radius of 4 is fully covered, `/pulse pregen ring world 0 0 8 4` checks only the 148 outer targets. The inner radius must be smaller than the outer radius. Both use chunk coordinates. See [coordinates, shapes and recovery](wiki/en/chunks.md).

All five job types check these conditions even with `chunks.adaptive` off. Manual jobs can continue in `observe` mode. Use `/pulse pregen pause` to suspend them.

| Setting | Default | When new requests pause |
|---|---|---|
| `chunks.pregen-max-players` | 0 | Online players exceed a positive limit. Zero disables the player count check |
| `chunks.heap-percent` | 88 | Heap use reaches the threshold |
| `chunks.loads-per-window` | 1,800 | Loads across monitored worlds reach the threshold in the current 200-tick window |
| `chunks.new-per-window` | 240 | Newly generated chunks reach the threshold in the same window |

Warmup, bursts and sustained chunk pressure can also pause dispatch. Check `/pulse chunks` for the reason and the [settings reference](#pg-settings) for ranges and validation.

### Eleven Core startup exclusions

The plugin works independently. [Core 7.0.0](wiki/en/core.md) attempts all matching changes by default. To isolate a conflict, add `-Dpulseguard.core.disable=group` before `-jar` in your existing launch command. Use commas for multiple groups. This example also excludes mob because that group changes both pathfinding and collision checks.

~~~sh
java -Dpulseguard.core.disable=path,collision,mob -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

| Group | Core feature |
|---|---|
| `ai` | Entity AI |
| `path` | Pathfinding |
| `collision` | Collision |
| `hopper` | Hoppers |
| `wire` | Redstone |
| `chunk` | Chunks |
| `packet` | Outgoing packets |
| `mob` | [Neighbors, attributes, collisions, paths and hoppers](wiki/en/mob7.md) |
| `world` | [Terrain, sky light, sections, fluids and structures](wiki/en/world7.md) |
| `network` | [Tracking, packets, NBT and identifiers](wiki/en/network7.md), independent of `network.enabled` |
| `foundation` | [Spatial, text, inventory, ticks, maps and weights](wiki/en/foundation7.md) |

- Matching an excluded group preserves the **entire original class**, including any other sites in it. Generic optimizations in other classes can still run. Disabling `chunk` leaves manual pregeneration available. Disabling `packet` leaves `network.enabled` unchanged.
- An unknown group leaves Core inactive for the launch. Check the log and `/pulse core` for disabled groups, retained classes, fingerprint mismatches and errors.
- Restart fully after changing exclusions. Remove `-Dpulseguard.core.disable=…` to restore defaults. To turn Core off completely, also remove `-javaagent:PulseGuard-Core-7.0.0.jar`. Plugin reloads and mode changes leave startup switches untouched.

### Checking redstone activity alone

Change redstone to true in the existing telemetry section. The snippet is only part of the file. Avoid duplicate top-level keys.

~~~yaml
telemetry:
  events: false
  max-chunks: 8192
  redstone: true
  drops: false
  hopper: false
~~~

Run `/pulse reload`, wait 200 ticks and use `/pulse hot redstone`. Set the value back to false and reload afterwards. A nonzero individual limit registers the events it needs even with telemetry.events off. If you only enable machine observations, use `/pulse machines`.

### Temporary pause and rollback

- `/pulse mode observe` suspends automatic controls and attempts to return distances. `/pulse mode adaptive` resumes enabled controls. Neither command persists across restarts. Cancelled events cannot be replayed.
- Reload starts a new warmup, clears current counters, stops stack sampling and cancels incomplete comparisons. Pregeneration continues independently. Invalid changes are rejected.
- Remove Core startup options and restart to disable it. Pregeneration, decor edits and offline settings have separate controls. See [Uninstallation](wiki/en/faq.md).

[Contents](#pg-toc) · [Read this page](wiki/en/config.md)

---
