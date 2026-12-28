# PulseGuard 7.1.0 · Operator handbook

[简体中文](OPERATIONS.md) · [English](OPERATIONS.en.md)　/　[Wiki HTML](Wiki.html#en/home) · [Wiki Markdown](wiki/en/home.md)

[Paper performance toolkit](README.en.md) · [Command and settings reference](REFERENCE.en.md) · [Technical handbook](TECHNICAL.en.md) · [200 compute operations](COMPUTE.en.md) · [Release notes](CHANGELOG.en.md)

<a id="pg-toc"></a>

## Contents

1. [Getting started](#pg-home)
2. [200 compute operations in 7.1](#pg-compute)
3. [51 server optimizations introduced in 7.0](#pg-directions)
4. [Complete feature catalog](#pg-features)
5. [Core internals](#pg-core)
6. [Server operator's validation guide](#pg-fieldguide)
7. [Chunk pregeneration](#pg-chunks)
8. [Chunk preparation and travel](#pg-travel)
9. [Native settings, region sampling and static decorations](#pg-tools)
10. [Optional automatic controls and vanilla behavior](#pg-gameplay)
11. [Administration and performance diagnosis](#pg-admin)
12. [Troubleshooting and removal](#pg-faq)

<a id="pg-home"></a>

## Getting started

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent.

PulseGuard 7.1.0 targets standard Paper servers. The plugin prepares selected terrain, skips complete chunks and shares reads for the same destination. Optional Core optimizes entity decisions, path reconstruction, collisions, hoppers, redstone, section conversion and packet encoding. A fresh install retains gameplay timing.

Start with [51 changes in 7.0](#pg-directions), then see [entities and paths](wiki/en/mob7.md), [terrain and light](wiki/en/world7.md), [tracking and packets](wiki/en/network7.md) or [common methods](wiki/en/foundation7.md). P01–P03, P05 and P06 run in the plugin. Another 46 changes require [Core](#pg-core).

Start with the [feature catalog](#pg-features) or [twelve practical cases](#pg-fieldguide). Find [commands and permissions](wiki/en/commands.md), [all 98 settings](wiki/en/settings.md) and [every Core site](wiki/en/sites.md). Check the [release notes](wiki/en/changelog.md) before upgrading.

### First launch

1. Back up worlds and configuration, stop the server and remove older PulseGuard JARs. Put only `PulseGuard-7.1.0.jar` in `plugins/`. Keep Core outside this directory.
2. Start Paper as usual. Run `/pulse status` or open `/pulse panel` in game. Fresh defaults preserve distances, simulation, spawning, redstone, hoppers and items.
3. After an upgrade, review `plugins/PulseGuard/settings.yml`. Existing installations retain their effective settings. See [Configuration and migration](wiki/en/config.md).
4. To reduce temporary objects in server code, follow the [Core instructions](#pg-core) on a staging server and add the JVM startup option. The plugin never installs Core automatically.

### Pick a starting point

| Workload | First step | Page |
|---|---|---|
| Many nearby drops or long paths | Inspect sensing and path reconstruction | [AI and paths](wiki/en/brainpaths.md) |
| Dense collisions or complex blocks | Distinguish ray, sweep and nearest-point queries | [Collision geometry](wiki/en/collision.md) |
| Sorters or stepped dust | Reduce container and conductor queries while preserving timing | [Hoppers and dust](wiki/en/hopperwire.md) |
| Section conversion or packet CPU | Separate I/O waits, palette work and protocol writes | [Chunks and packets](wiki/en/networkio.md) |
| Filling gaps or opening new areas | Region order, lookahead and checkpoints | [Pregeneration](#pg-chunks) |
| Concurrent travel to the same location | Share pending reads | [Travel and API](#pg-travel) |
| Costly saves, explosions or galleries | Test individual Paper settings or opt in static decor | [Native tools](#pg-tools) |
| Dense farms, drops or machines | Decide which behavior changes are acceptable before enabling features | [Optional controls](#pg-gameplay) |
| Unknown lag | Review slow ticks and stacks, then compare equivalent workloads | [Operations](#pg-admin) |

### Supported environments

Targets standard main-thread Paper from 1.21.11 to 26.4.1. Eight specific builds across seven versions were checked. On other builds Core still validates every class fingerprint. No client installation is required. Folia is outside the supported scope. See [Compatibility and verification](wiki/en/compatibility.md).

### Using this guide

Switch between English and Chinese at the top. The offline HTML includes search, section links, light and dark themes, and code copying. Press `/` to focus search and `Esc` to close an overlay. Language selection is for documentation. In-game messages remain in Chinese. See [Troubleshooting](#pg-faq) or [Build and verification](wiki/en/build.md).

Review the [allocation experiments](wiki/en/performance.md) or explore [open-source and commercial research](wiki/en/research.md) to distinguish implemented techniques from candidates.

[Contents](#pg-toc) · [Read this page](wiki/en/home.md)

---

<a id="pg-compute"></a>

## 200 compute operations in 7.1

**All 200 start disabled.** The main plugin exposes `ComputeEngine`. A consuming plugin replaces its own scans, sorts, planning or encoding with selected methods. Only an explicit caller using verified, enabled operations changes that workload. Servers without callers can leave the service off. No new Paper methods are patched automatically.

| Group | Count | Examples |
|---|---|---|
| [E001–E050 Entities](wiki/en/entityops.md) | 50 | Shared routes, memory filters, targeting, villages and trading |
| [W001–W050 Worlds](wiki/en/worldops.md) | 50 | Chunk demand, dependencies, palettes, structures and lighting previews |
| [N001–N050 Networking](wiki/en/networkops.md) | 50 | Codecs, audience differences, NBT, registries, recipes and interfaces |
| [M001–M050 Machines](wiki/en/machineops.md) | 50 | Transfers, ingredient matching, steady circuits, collision batches and fluids |

Three-digit IDs identify the 7.1 service. Two-digit IDs like M02 refer to [previously integrated 7.0 changes](#pg-directions). Counts remain separate. The service needs no Core. The startup agent remains at 7.0.0. Related class and method names in Paper 26.4.1 #90 are context only.

### Trying the four example integrations

1. Keep backups of your world, plugins and settings. Stop a staging copy, replace the main plugin with `plugins/PulseGuard-7.1.0.jar` and leave `PulseGuard-Checks-7.1.0.jar` in the server root. The verifier executes the supplied JAR. Use only trusted project artifacts.
2. Optionally copy `examples/PulseGuardComputeExample.jar` into `plugins` on staging. The player command `/pgsnapshot` requires `pgexample.snapshot`, defaulting to OP. Record fallback output before enabling the service.
3. Run this command offline from the server root using the server's Java version. It checks all 200 operations. Only after success does it print an argument for the requested IDs.

~~~sh
java -ea -Xmx384m -jar PulseGuard-Checks-7.1.0.jar plugins/PulseGuard-7.1.0.jar M002,E017,W003,N014
~~~

4. Put the complete printed `-Dpulseguard.compute=…` before `-jar`. Restart and confirm four operations registered. Repeat on stable inputs. M002 estimates space for an extra stack, E017 finds the nearest players by mode, W003 finds complete neighborhoods of loaded chunks and N014 selects nearby players. The example checks world and visibility, moves no items and forces no chunk loads. The remaining 196 require explicit consumers.
5. Replace the final argument with a comma-separated list of uppercase IDs or `all`. Start with the IDs your plugin uses. The verification value binds the exact JAR, Java feature release and selection. Generate a fresh value after any change. Stale, malformed or duplicate selections leave the service off while the plugin continues to run. This checks configuration freshness, not authenticity. If a loader rewrites the JAR, check the actual file and [mapping documentation](https://docs.papermc.io/paper/dev/userdev/).
6. Never retain old arguments after failed verification. Remove the compute argument and restart to disable. Old service references reject subsequent calls. `/pulse reload` does not toggle it. Core has its [own rollback](#pg-core).

### Integration for plugin authors

Use the main JAR as a compile-only dependency and declare `depend: [PulseGuard]`, or isolate optional access behind a bridge like `examples/ComputeExample.java`. Do not bundle service classes. The example below requires reciprocal graph edges. Rebuild after obstacle changes.

~~~java
ComputeEngine api = Bukkit.getServicesManager().load(ComputeEngine.class);
if (api == null || !api.available("E001")) return fallback.get();
try {
    return api.routeIslands(links);
} catch (IllegalStateException disabled) {
    return fallback.get();
}
~~~

- Read the service and world on the main thread and process stable snapshots. Keep callbacks pure. Callers own output buffers. Stage encoded writes and commit only after success to prevent duplicate sends.
- Planning models use limited inputs. Combat, trajectory, fluid, furnace and circuit previews must preserve real events, permissions and world updates. Revalidate state before acting. Never use unbounded player input as array sizes or search limits.
- Compare item totals, event order, packet bytes and P95/P99 MSPT. No multiplayer load test has been run.

### Isolated comparisons

JDK 25.0.5.1, fixed 384 MiB heap. Three processes, six warmup rounds and eleven alternating measurements each. Median of process medians including allocation and checksums. Excludes snapshot collection and service lookup. See `evidence/compute/world-*.txt` for readings.

| Scenario | Reference ns/op | Kernel ns/op |
|---|---|---|
| W001 · 192² chunks, 4 requests | 101,321.9 | 107,268.8 |
| W001 · Same area, 512 requests | 349,903.1 | 85,396.9 |
| W012 · 16,384 silent snapshot writes | 641,516.7 | 67,400.0 |
| W029 · 96² grid, 128 targets | 1,612,837.5 | 186,987.5 |

**Sparse W001 was slower** because the grid scan outweighed the saving. Use W012 only where intermediate writes are unobservable. Never coalesce redstone events with it. The remaining 197 operations have no individual timings. See [build and replay](wiki/en/build.md) and [previous measurements](wiki/en/performance.md).

[Contents](#pg-toc) · [Read this page](wiki/en/compute.md)

---

<a id="pg-directions"></a>

## 51 server optimizations introduced in 7.0

Counted by distinct work avoided. Existing 6.0 features, monitoring, rate limits, switches and repeated applications of a technique are excluded. Five run in the plugin. Another 46 use [Core](#pg-core). Offline P04 and eight conditional Core changes appear separately at the end, keeping their original identifiers for traceability.

| Checked builds | Plugin | Core | Total | Difference |
|---|---|---|---|---|
| A–D · 1.21.11 – 26.2 | 5 | 45 | 50 | W12 unavailable |
| E–H · 26.3 – 26.4.1 | 5 | 46 | 51 | W12 included |

The totals describe available techniques. Actual use depends on gameplay, configuration, class loading and exclusions. P01 requires drop processing, P02 regional pregeneration, P03 shared reads, P05 a decoration command and P06 player view management. See the [build matrix](wiki/en/compatibility.md) and [measurements](wiki/en/performance.md).

### Entities, paths, collisions and hoppers · 13

[How it works and how to roll back](wiki/en/mob7.md) · `mob`

| ID | Area | Change |
|---|---|---|
| M01 | Sensing | Start visibility sets small and grow as needed to reduce empty slots per mob |
| M02 | Sensing | Precompute distances for stable merge ranking of all nearby candidates |
| M03 | Attributes | Sanitize the base directly when all modifier sets are empty |
| M04 | Paths | Resolve stateless path result comparators once on demand |
| M05 | Paths | Release stale open-set references so old node chains can be collected |
| M06 | Paths | Classify neighbor hazards using a lookup table |
| M07 | Paths | Bind collision callbacks once per evaluator |
| M08 | Voxels | Fill contiguous bit ranges when constructing solid boxes |
| M09 | Voxels | Find occupied column limits by jumping over clear bits |
| M10 | Motion | Compute projected vectors without intermediate vector objects |
| M11 | Hoppers | Walk contiguous slots directly for standard inventories |
| M12 | Hoppers | Fuse intake translation and intersection tests |
| M13 | Items | Reject mismatched materials before expensive merge checks |

### Worlds, sections and structures · 9

[How it works and how to roll back](wiki/en/world7.md) · `world`

| ID | Area | Change |
|---|---|---|
| W01 | Biomes | Reuse coordinate prefixes across eight biome corners |
| W02 | Climate | Specialize the seven climate axes in distance calculations |
| W05 | Sections | Avoid counter maintenance for unchanged block states |
| W07 | Fluids | Store nearby hole decisions in bits for one spread operation |
| W08 | Block states | Use the property index to find its successor |
| W09 | Structures | Check membership directly in the immutable piece list |
| W10 | Structures | Accumulate a structure envelope in one pass |
| W11 | Templates | Return existing classified template entries directly |
| W12 | Heightmaps | Track unresolved heights by bit mask on builds E–H |

### Packets, NBT and identifiers · 12

[How it works and how to roll back](wiki/en/network7.md) · `network`

| ID | Area | Change |
|---|---|---|
| N03 | Packets | Write short ASCII strings directly into the output buffer |
| N04 | Packets | Encode enum sets directly into the wire mask |
| N05 | NBT | Reuse a traversal-local map entry cursor |
| N06 | NBT | Copy immutable scalar elements as a batch into an independent list |
| N07 | NBT | Resolve child lists and compounds without extra wrappers |
| N08 | SNBT | Check bare key grammar in one pass |
| N09 | SNBT | Append quoted values directly to the output builder |
| N10 | Buffers | Read complete ranges by absolute index without duplicate views |
| N11 | Identifiers | Reuse short identifier strings within each instance |
| N12 | Localization | Fuse language key concatenation to avoid intermediate strings |
| N13 | NBT | Emit anonymous compound wrappers inline for mixed lists |
| N14 | NBT | Remove primitive elements by copying two slices |

### Shared calculations, scheduling, maps and data structures · 12

[How it works and how to roll back](wiki/en/foundation7.md) · `foundation`

| ID | Area | Change |
|---|---|---|
| F01 | Volume scans | Advance the cursor by carry instead of dividing at every position |
| F02 | Coordinates | Reuse aligned bits when converting packed blocks to sections |
| F03 | Rotation | Bypass floating remainder for angles already in range |
| F04 | Sizing | Compute bit lengths and capacity bounds using leading zeros |
| F05 | Colors | Average four channels in parallel without cross-channel carries |
| F06 | Formatting | Prefilter formatting markers before creating a matcher |
| F08 | Text filtering | Allocate on first rejection and append accepted runs |
| F10 | Deque | Use bounded index wrapping and two contiguous copies on growth |
| F11 | Tick lookups | Avoid allocating a probe when the scheduled index is empty |
| F12 | Tick saves | Serialize zero or one queued tick without sorting and retain pending records |
| F13 | Maps | Copy dirty pixels by row or one contiguous full-width span |
| F14 | Random choice | Search cumulative bounds in large weighted tables without changing tickets |

### Plugin · 5

[How it works and how to roll back](#pg-features)

| ID | Area | Change |
|---|---|---|
| P01 | Drops | Index open recipients by material and rank live positions with bit counts |
| P02 | Pregeneration | Share full tile order and store only clipped boundary coordinates |
| P03 | Chunk reads | Reclaim cancelled waiter slots and skip world resolution for abandoned reads |
| P05 | Decorations | Reuse bubble-column checks for overlapping armor stands within one batch |
| P06 | Player views | Retain indexed queue nodes instead of removing and reinserting UUIDs on rotation |

### Changes excluded from the 51

| Identifier | Purpose | Reason for exclusion |
|---|---|---|
| P04 | [Offline region survey](#pg-tools) reads record headers in physical sector order | Runs offline, outside the server loop |
| W03, W04 | [Sky sources](wiki/en/world7.md) bulk fill and maximum | `ChunkAccess.initializeLightSources` immediately returns at both endpoints. This does not establish an improvement to the live lighting engine |
| W06 | [Palette counting](wiki/en/world7.md) | No caller on older builds. The newer biome path differs from ordinary section recounting |
| N01, N02 | [View differences and rectangles](wiki/en/network7.md) | No caller found for N01. On F–H, only a same-name internal reference was found for N02. No packet reduction for player movement is established |
| F07 | [Multiline text](wiki/en/foundation7.md) | No standard server caller found |
| F09 | [Dynamic list clearing](wiki/en/foundation7.md) | Requires a specific dynamic list. Common chests have fixed slots. Routine clearing of a qualifying list is unconfirmed |
| F15 | [Entity type buckets](wiki/en/foundation7.md) | The legacy manager differs from the Paper entity index. Routine use during entity changes is unconfirmed |

All eight builds were inspected for references by name, including inheritance and interface dispatch. `evidence/core/*.callers.tsv` shows potential direct caller counts and examples. Static references cannot prove runtime reachability, fast-path conditions or significant load. F06 may only run when reading a server code of conduct. F14 needs at least 128 weighted entries. Choose measurements that reflect actual workloads.

[Contents](#pg-toc) · [Read this page](wiki/en/directions.md)

---

<a id="pg-features"></a>

## Complete feature catalog

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent.

**Check how a feature is activated.** A fresh plugin installation samples load and chunk traffic, displays status and exposes on-demand services. Pre-generation, travel and decor edits require commands. Core needs a JVM argument. The nine native settings require individual offline changes and a restart. There is no global profile to select.

### Five changes in the 7.0 plugin

See [all 51 additions](#pg-directions). These five use existing workflows without additional scheduled jobs or new configuration switches.

| ID | Trigger | Saving and limits |
|---|---|---|
| P01 | [Drop estimation or merging](#pg-gameplay) | Track only open recipients. For eight or more stacks, group by material hash then verify material and similarity. Bit counts locate survivors after deletion. Retain encounter order, whole donors and rollback. Merging starts disabled |
| P02 | [Region-based pregeneration](#pg-chunks) | Share full 32×32 Hilbert tiles and keep short local coordinates only at the boundary. Cumulative lengths support random checkpoint access. Skip complete tiles outside the circle or in its hole. Small tasks may contain only boundary tiles |
| P03 | [Shared reads](#pg-travel) | Reclaim completed and cancelled waiter slots. If all clients abandon the request, skip world and border resolution at completion. Paper still owns the read and later callers may join |
| P05 | [Static decorations](#pg-tools) | Reuse the bubble-column check for matching positions within one command. Evaluate the remaining state per stand. No cross-command block cache |
| P06 | [Player view distances](#pg-gameplay) | Rotate existing online nodes without creating entries, removing UUIDs or reinserting them. Preserve order, batch sizes and cooldowns |

P04 is an additional [offline region survey](#pg-tools) change. Validate location records, sort disordered offsets by physical sector and read each five-byte header in order. Adjacent intervals detect overlaps. In the 1,024-record interleaved fixture, backward seeks dropped from 511 to zero and total distance between start offsets fell from 523,776 to 1,023 sectors. The byte count was unchanged. Disk latency was not measured.

### Seven areas retained from 6.0

Groups identify Core behavior for troubleshooting. Pregeneration is a plugin command. Shared techniques appear once even when they touch several methods or versions.

| Area | Technique | Work avoided | Server retains |
|---|---|---|---|
| [Entity AI](wiki/en/brainpaths.md) | Order drops by distance and encounter index with a heap, stop at the first visible item | Repeated distances and finishing the sort | Eligibility, ties, line of sight and cadence |
| Entity AI | Single activity lookup in Brain | Presence check followed by a second lookup | Memories and schedules |
| [Paths](wiki/en/brainpaths.md) | Append then reverse | Shifting all earlier nodes for each insertion | A*, goals, costs and reachability |
| [Collision](wiki/en/collision.md) | Lazy ray projections | Arithmetic for rejected planes | Hit boundaries and face precedence |
| Collision | Stop boolean sweeps at the first hit | Finding the closest point for a yes/no answer | Full hit queries keep their result |
| Collision | Accumulate nearest point numerically | Temporary vectors for losing candidates | Shape and tie rules |
| [Hoppers](wiki/en/hopperwire.md) | Decide a mixed inventory as soon as full and empty slots are seen | Reading the remaining slots | Empty, full and stack limits |
| Hoppers | Skip cooldown-only emptiness scan for known receiving containers | A redundant receiver pass | Insertions, cooldowns, loot and events |
| [Dust](wiki/en/hopperwire.md) | Reuse conductor result, defer upper position | Duplicate decisions and unused coordinates | Attenuation and neighbor order |
| Dust | Reuse the four connection sides | Decoding the same shape twice | Dots, crosses and slopes |
| [Chunk loading](#pg-chunks) | Disk and ring pregeneration | Requests and probes outside the selection | Terrain and dependent neighbor loads |
| [Chunk data](wiki/en/networkio.md) | Constant-shift unpacking | Per-lane loop work for common widths | Storage layout and tail bounds |
| Chunk data | Call-local ID translations | Repeated palette lookups in mixed blocks | Registration order and identity |
| [Packets](wiki/en/networkio.md) | Group variable-length integer writes | Repeated calls for a single value | Bytes and packet boundaries |
| Packets | Count VarLong length from the top bit | Repeated length tests | Signed representation |
| Packets | Reuse exact-width bitset bytes | A redundant allocation and copy | Width checks and padding |

[Isolate a group](#pg-core) · [Method timings](wiki/en/performance.md) · [Research](wiki/en/research.md)

### Workloads and optimizations

| Workload | Work saved | Enable with | Verify |
|---|---|---|---|
| Redstone, pistons, fire, leaves, vibration, ores, fluids | Repeated enum array copies | Core | Allocation, update order and machine throughput |
| Rails, scaffolding, fluid spread, neighbor signals, selected structures | Reuse horizontal order without repeated iterator construction | Core | Flow direction, rail shape and same-seed generation |
| Dense entity movement through blocks | Skip empty inside-block events at 23 classes | Core | Protection vetoes, pressure plates, bubbles, portals and hoppers |
| Mobs and XP | Skip unobserved path, natural spawn, orb merge, wool regrowth and panda sit event setup | Core | Spawns, XP, wool and listener behavior |
| Villagers, sleep and equipment | Remove the Stream pipeline in three short-circuit queries for common lists | Core | Golem checks, night skip and enchantment slots |
| Styles, colors, chunk tickets, boxes, generation steps and vectors used as keys | Remove varargs arrays and boxing in specific hash methods | Core, build dependent | Hash equality, profiles and temporary objects |
| Holes in existing terrain | Region grouping, Hilbert order, loaded and complete skips, lookahead from 1 to 8 | `pregen region` | Skips, actual loads and I/O latency |
| New territory | Keep region locality and omit per-target status probes | `pregen fresh` | Generation rate, file size and P99 |
| Center-out expansion | Square rings, pauses under load, bounded in-flight work, manual checkpoints and recovery | `pregen start` | Contiguous progress. All five launch modes support pause and stop |
| Several users traveling to one cold chunk | Coalesce pending reads, return loaded hits and request existing chunks only | `travel` or `ChunkBroker.prepare` | Submissions, joins, waiting, destination and permission |
| Tagged stationary exhibits | Freeze ticking on eligible armor stands in the operator's current chunk | `decor preview / freeze / thaw` | Animation, persistence and restoration |
| Plugin memory | No farm index or 8192 path slots with farms off. No chunk heat table for idle path control alone | Automatic | Listener inventory and retained heap |
| Selective events | Subscribe to requested drops only. Omit breeding intervention at zero and the spawn intervention when both limits are zero | Automatic | Farm density still observes arrivals and paths. Disabling merge stats frees the XP listener |

Each mechanism is described once even if it applies in several classes. The [site audit](wiki/en/sites.md) lists exact classes and methods. Third-party teleports remain separate. Worker threads do not directly edit worlds.

### Native server features

| Group | Independent options | Conditions and cost |
|---|---|---|
| Storage | `lz4`, `cache` | Chunk compression or repeated file opens. Allow disk space or more handles respectively |
| Explosions | `explosions` | Entity queries during bursts. Check chains and protected regions |
| Chunk sending | `send` | Follow client needs. Less distant terrain sent to low-distance clients |
| Network | `transport`, `threshold`, `compression` | Native transport, higher small-packet threshold, lower compression level. Platform or bandwidth constraints apply |
| Image maps | `palette` | Repeated nearest-color lookups. Cache memory and warm-up |
| Player profiles | `usercache` | Defer name cache saves to normal shutdown. Crashes can lose cache updates |
| Read-only checks | `plan`, `regions` | Preview settings or sample region headers, usage, gaps and anomalies. No compaction or repair |

Use `apply` or `undo` for one change at a time. See the [offline tools](#pg-tools).

### Independent options affecting gameplay

| Feature | Switch | Behavior |
|---|---|---|
| World distances | `distance.view`, `distance.simulation` | Change view and simulation separately one step at a time. Yield to conflicting edits |
| Local pressure | `chunks.adaptive` | Additional reduction for enabled distances based on loads, generation, resident chunks and memory. Per-world thresholds |
| Player send radius | `network.enabled` | Batch idle and persistent latency checks. Exempt flying, gliding, riding, permission and conflicting overrides |
| Monster pacing | `monster-pacing.enabled` | Increase positive MONSTER spawn intervals per world |
| Chunk limits | `limits.natural / spawner / piston / redstone-tnt / dispenser-firework` | Natural spawns, spawners, piston extension, redstone TNT ignition and dispenser fireworks |
| Idle paths | `limits.idle-path-gap` | Suppress frequent requests per configured mob type. May change movement |
| Dense farms | `farm.enabled` | Estimate activity of villagers and grouped livestock by section, check repeat destinations. Separate breeding, natural and spawner limits |
| Local machines | `machines.*.action` | Observe or intervene on pistons, dispensing, notes and bells without entities. Redstone, hopper searches and fluids are observation-only |
| Same-event drops | `drops.enabled` | Mob loot, block breaks, berries, player and dispenser shearing. Only plain allowlisted items. Scatter may change |
| Item and XP merge statistics | `drops.merge-stats` | Count vanilla merges and vetoes under the drops module. No active XP merging or ground item cleanup |

Interventions start disabled. A true child setting remains subject to its parent module. See [gameplay](#pg-gameplay) and [all settings](wiki/en/settings.md) for observation, burst handling, recovery and defaults.

### Built-in administration

- `status / history / doctor / incidents` show averages, percentiles, heap and GC, historical windows, spikes and diagnostic advice.
- `worlds / chunks / network / machines / farms / drops` show scope, pressure, conflicts, exemptions, bypass counts and actual interventions.
- `hot / inspect` expose nine hotspot filters and a loaded-chunk inspection. Hotspots require the corresponding source. They cannot measure CPU directly.
- `panel / watch` provide twelve read-only menu entries and a personal action bar. `trace` samples slow stacks. `bench` records A/B rounds. `report` exports local HTML.
- `core / engine` show transformed sites and offline tool guidance. `mode / reload / help` pause and resume controls, reload settings and display help.

The [command reference](wiki/en/commands.md) includes aliases, parameters, permissions, console restrictions and migration. The [field guide](#pg-fieldguide) starts from server symptoms.

[Contents](#pg-toc) · [Read this page](wiki/en/features.md)

---

<a id="pg-core"></a>

## Core internals

Core is an optional startup component. It uses the [JVM class transformation API](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/ClassFileTransformer.html) to modify selected class bytes in memory at first load. Paper files, saves and game assets stay intact. Test on a staging copy with your normal plugin set.

Four groups are new in 7.0. Check the [catalog](#pg-directions) when isolating a subsystem. Earlier item sensing belongs to `ai`, full neighbor ranking to `mob`. Use `-Dpulseguard.core.disable=ai,mob` to isolate both. Earlier integer encoding uses `packet`, new tracking differences use `network`. The groups are independent.

### Install and roll back

1. Stop the server. Place `PulseGuard-Core-7.0.0.jar` next to the Paper JAR in the server root. Keep the plugin in `plugins/`.
2. Add the agent argument before `-jar` in the existing Java command. Keep the existing memory, GC and launch options. Replace `paper.jar` with the server file name.
3. Look for `[PulseGuard Core 7.0.0]` in the startup log and run `/pulse core` in game. If your host restricts JVM arguments, use the plugin alone.
4. To roll back, stop Paper, remove the `-javaagent` option and restart. Remove the option before moving the file or the JVM may fail to start. Reloading the plugin cannot undo class changes.

~~~sh
java -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

### Exclude a group at startup

With Core installed, all matching groups participate by default. Keep a single `settings.yml`. For an isolation run, change the JVM arguments and replay the same machine and inputs. This example excludes hoppers and redstone.

~~~sh
java -Dpulseguard.core.disable=hopper,wire -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

| Group | Use when checking |
|---|---|
| `ai` | [Item targets and activity requirements](wiki/en/brainpaths.md) |
| `path` | [Path node order and reachability](wiki/en/brainpaths.md) |
| `collision` | [Rays, sweeps and nearest points](wiki/en/collision.md) |
| `hopper` | [Slot classification and receivers](wiki/en/hopperwire.md) |
| `wire` | [Conduction and dust connections](wiki/en/hopperwire.md) |
| `chunk` | [Section unpacking and palette translation](wiki/en/networkio.md). Plugin pregeneration remains available |
| `packet` | [Variable-length numbers and fixed bitsets](wiki/en/networkio.md). Offline compression settings remain unchanged |
| `mob` | [Neighbors, attributes, collisions, paths and hoppers](wiki/en/mob7.md) |
| `world` | [Terrain, sky light, sections, fluids and structures](wiki/en/world7.md) |
| `network` | [Tracking, packets, NBT and identifiers](wiki/en/network7.md), independent of `network.enabled` |
| `foundation` | [Spatial, text, inventory, ticks, maps and weights](wiki/en/foundation7.md) |

Use comma-separated, case-insensitive names. Each matching class stays entirely original, including other transformations in that class. This avoids emitting an unchecked combination. `/pulse core` distinguishes opt-outs from mismatched fingerprints. Unknown names prevent Core registration for that startup. The plugin works independently. Remove the property and restart to restore the groups. `/pulse reload` cannot change loaded classes.

### Shared transformations and their limits

| Kind | Work in the original call | What still runs |
|---|---|---|
| `enum` | A fresh array from each `values()` | A class-local constant resolves at first use. The loop body keeps its original order |
| `plane` | Horizontal iterator creation, hasNext and next | Index the server's own direction order. Preserve continue and early exit |
| `event` | Bukkit wrappers, locations and event objects with no recipients | Read the current handler list on every call and use the original dispatch with any listener |
| `scalar` | Varargs array and potential primitive boxing for `Objects.hash` | Read all fields first, then preserve hashing order and integer overflow |
| `stream` | Construct a direct Stream pipeline for anyMatch | Iterate recognized lists with the original predicate, returning on first match. Other lists keep stream dispatch |

### Enums and horizontal neighbors

Public `Direction.values()`, `EquipmentSlot.values()` and similar calls still produce independent copies. Only reviewed read-only loops qualify. Escaping arrays and extra uses of the array slot disqualify the site. [JVM dynamic constants](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/invoke/ConstantBootstraps.html) reuse the resolved result. See [Lithium's discussion of enum allocation](https://github.com/CaffeineMC/lithium/wiki/Configuration-File/de76c83afc3440e38c1573385be69f4a64079bc3).

The horizontal pass uses [Guava Iterables.toArray](https://guava.dev/releases/33.4.8-jre/api/docs/com/google/common/collect/Iterables.html) to read `Direction.Plane.HORIZONTAL` in server order without assuming compass order. It replaces the local iterator and matching stack map entries, advancing the index before entering the body. Fluid slope, redstone, rail, scaffolding, sugar cane, vine, AI and world generation decisions remain in the original code. On 26.4.1 #90, 36 of 56 horizontal iterator calls passed all checks.

### Which events can skip construction

| Event | Trigger | Preserved behavior |
|---|---|---|
| `EntityInsideBlockEvent` | Entry logic in 23 block classes including hoppers, webs, pressure plates, bubble columns, rails and portals | Original effects, teleportation, damage and subsequent work |
| `EntityPathfindEvent` | Before path creation | Border and path algorithm |
| `PreCreatureSpawnEvent` | Natural spawn precheck | Spawn rules, cancellation and abort |
| `ExperienceOrbMergeEvent` | XP orb merge attempt | Original amounts, conditions and merge |
| `SheepRegrowWoolEvent` | Sheep regrowing wool after eating | Original regrowth |
| `EntityToggleSitEvent` | A panda sits down | Original state change. Other animal branches stay intact |

Core reads the length of `HandlerList.getRegisteredListeners()` every time. Even a single statistics listener keeps the original path active. Farm path controls, spawn telemetry and merge statistics can therefore reduce the benefit. Tools observing construction outside Bukkit's handler list may observe a difference. The pass leaves hopper transfers, redstone updates, chunk ticks, spawning rates and AI frequency intact.

### Object hashing and list queries

The whole method must match a reviewed `Objects.hash(fields…)` shape. All fields are read into locals before the fold starts at 1 and multiplies by 31 before adding each field hash. Nulls, NaNs, signed zero and overflow retain their semantics. A reference hash that mutates a later field still sees the original argument snapshot used for this computation. No hash is cached. See [site coverage](wiki/en/sites.md) and the [Java Objects reference](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Objects.html).

Golem sensing, deep sleep and enchantment slots replace just the direct `anyMatch`. The original lambda, captured slot, order and short circuit stay intact. The sleep method still uses its separate filter and count. Known lists include ArrayList, Arrays.asList, selected List.of and Guava immutable lists, and fastutil ObjectArrayList. The list must remain stable during evaluation. Other implementations retain their original Stream.

### Fingerprints, counters and troubleshooting

- Core verifies class name, input SHA-256 and output SHA-256 on first load. Unknown input or transformation error leaves the original class. There is no dynamic attachment or retransformation. A subsequent transformer can invalidate the reviewed result.
- `/pulse core` reports submitted classes with site counts and startup exclusions. Some classes may load later. Skips include same-name variants from other versions or third-party edits. These counts cannot measure invocations or time saved.
- Compare redstone order, fluid spread, protection vetoes, item counts and XP on identical fixtures. Remove the argument and restart on verification or linkage errors. See [verification](wiki/en/compatibility.md), [measurements](wiki/en/performance.md) and [troubleshooting](#pg-faq).

[Contents](#pg-toc) · [Read this page](wiki/en/core.md)

---

<a id="pg-fieldguide"></a>

## Server operator's validation guide

Start with a problem you can reproduce. Change one thing at a time and measure what players actually accomplish. Count items delivered by a sorter or time how long terrain takes to appear on a flight route. A lower average MSPT cannot justify lost items, slower arrivals or a broken protection rule.

### Establish a repeatable baseline

1. Copy the world, settings and plugins to an isolated test server. Keep an untouched backup. Fix the Paper build, Java arguments, player count, route, time of day and machine input. Use separate ports and storage so test plugins cannot write to production databases.
2. The in-game commands below require `pulseguard.admin`. Substitute your actual `world`, coordinates and UUIDs. Record `/pulse status`, `/pulse worlds` and `/pulse core`. After startup or a reload, wait at least 200 valid ticks and let the workload stabilize. `/pulse reload` reads plugin settings. A successful reload restarts warmup and cancels a trial in progress.
3. With the current settings, run `/pulse bench a 120` and repeat the planned workload. Confirm completion with `/pulse bench status`. Run `/pulse report` and wait for the log to confirm the write. The argument 120 gives 2,400 valid ticks. At low TPS this takes longer, so record elapsed time too.
4. Within the same server process, wait for A to finish, change one condition and let it take effect. Run `/pulse bench b` and repeat the workload. Read B − A and average player counts in `/pulse bench`. Mean, P95 and P99 are in milliseconds. The difference in the share of ticks over 50 ms is in percentage points. The command leaves the mode unchanged. Repeat a trial interrupted by a mode change, reload or large population shift.
5. **For changes requiring a restart**, run `/pulse bench a 120` separately on each boot and label the two exported reports. A previous process's A cannot be used for B. Compare cold loads and warm-cache repeats separately. Reverse the test order if possible. Record the result as inconclusive if the apparent gain is smaller than the variation between repeats.

Run `plan`, `regions`, `apply` and `undo` from the server root. Before using `--offline`, make a backup, shut down cleanly and disable automatic restarts. The flag records your confirmation. The tool cannot check for running servers or stop them. Test only changes offered by `plan`. Skip existing custom values and settings already at the proposed value.

### 01　Everyone freezes briefly despite a healthy average

1. Run `/pulse history`, `/pulse incidents` and `/pulse doctor`. Note the wall-clock time of the stall and what players were doing. Check `/pulse chunks` for matching bursts of terrain generation or repeated loads.
2. Before reproducing the issue, run `/pulse trace start 60`. Repeat the action, check `/pulse trace status` and save the evidence with `/pulse report`. Sampling uses real time. By default it checks the main thread only once a tick has run for at least 75 ms. A single long stall may yield multiple samples.
3. **Check** whether the same call site keeps appearing. If so, test that workload next. For an empty trace, check spike duration and sampling times before ruling out networking or storage. Keep sampling conditions equal between trials.
4. **Stop** with `/pulse trace stop` if sampling itself raises P99. Repeat without sampling. Run a fixed pulse sequence through a machine and compare inputs and outputs to rule out a stopped machine or departing players as the reason for recovery.

### 02　Elytra flights slow down over new terrain

1. Fix the starting point, speed and route on a world copy. Use `/pulse chunks` to distinguish new chunks from loads. Check API availability with `/pulse engine`. For a fully generated route, start with section 04 or 05.
2. Take another identical starting copy. During a quiet period, run `/pulse pregen region world 0 0 8`. The center and radius use **chunk coordinates**. The example covers 17 × 17 targets and must fit entirely inside the border. For an almost empty map use `/pulse pregen fresh world 0 0 8` instead. Choose one command.
3. **Check** `/pulse pregen status` and `/pulse chunks`. Load-related waits are expected. Skips for loaded chunks and fully generated status do not submit additional load requests. After completion, restart as in the baseline and fly the same route. Compare new chunks, time to visible terrain, P99, file growth, generated structures and terrain seams.
4. **Stop** with `/pulse pregen pause` if spikes worsen, players are affected or free disk space gets low. Use `/pulse pregen save` to resume later or `/pulse pregen stop` to abandon the task. Submitted work can still finish. Restore the original copy to undo generated terrain. Observation mode leaves manual tasks running.

### 03　Several administrators teleport to one base slowly

1. Pick a safe, already generated destination that is currently unloaded. Verify full ground, air at foot and head height, border and elevation. Record the chunk preparation counters in `/pulse status`.
2. Have two administrators run `/pulse travel world -310 90 509` in game at nearly the same time. Stay still while waiting. These are **block coordinates** in chunk (-20, 31). Read `/pulse status` again after arriving.
3. **Check** for coalesced requests if the first read was still pending. An already loaded target increases memory hits. Verify each arrival time, position, facing direction and teleport protection. Separately test moving while a request is still pending and confirm cancellation.
4. **Stop** using this command and return to the previous workflow if timeouts or rejections increase, another plugin changes destinations unexpectedly or permission checks differ. Coalescing counts cannot establish the number of physical disk reads saved. Vanilla `/tp` and plugins outside the API do not join these requests.

### 04　Storage gets busy during saves or repeated region crossings

1. Record save time, disk traffic, open handles and CPU along one route. After shutdown use the actual world directory in the following commands. The second samples headers only.

```sh
java -jar plugins/PulseGuard-7.1.0.jar plan
java -jar plugins/PulseGuard-7.1.0.jar regions world/region --offline
```

2. If compression is expensive, Deflate records are common and your map tools are compatible, test `java -jar plugins/PulseGuard-7.1.0.jar apply lz4 --offline`. If repeated opens dominate and handle limits permit, separately test `java -jar plugins/PulseGuard-7.1.0.jar apply cache --offline`.
3. **Check** the same number of chunk edits and a clean save. After restart verify blocks, containers, entities and backup readability. LZ4 gradually affects newly written records. Compare save latency against disk growth, or file open and close counts against resident memory. Unreferenced sectors in the sample cannot be counted as reclaimable capacity.
4. **Revert** if space runs out quickly, handles approach the limit, loading fails or latency increases. Stop the server and run `java -jar plugins/PulseGuard-7.1.0.jar undo lz4 --offline`. Replace `lz4` with `cache` for the file cache trial. Undoing LZ4 affects future writes only. Use the original backup if you need the previous format throughout.

### 05　Networking threads run hot and old terrain appears slowly

1. Use `/pulse network` and `/pulse worlds` to identify existing distance management. Fix client view distances, route and proxy chain. Record time until all terrain appears, networking CPU, outgoing traffic and latency. Rule out new terrain generation first.
2. Run `java -jar plugins/PulseGuard-7.1.0.jar plan` from the server root. Evaluate `send` first for clients with low view distances receiving excess chunks. If many 256–511 byte packets consume compression CPU and bandwidth is available, separately test `java -jar plugins/PulseGuard-7.1.0.jar apply threshold --offline`. If compression of larger packets dominates, run a different trial replacing `threshold` with `compression`.
3. **Check** both sides of any proxy independently. Test reconnects, world changes, quick turns and missing chunks after arrival. Verify simulation distance and farm output from the same position. Lower networking CPU still counts as a regression if outgoing traffic queues or terrain arrives later.
4. **Revert** after shutdown with `java -jar plugins/PulseGuard-7.1.0.jar undo threshold --offline`, substituting the option actually applied. Keep existing settings if bandwidth is already saturated.

### 06　A busy redstone array must keep precise timing

1. On a copy enable only `telemetry.redstone`. Keep `limits.piston` at 0 and machine actions off. Run `/pulse reload`. After a stable cycle use `/pulse hot redstone` to locate the chunk, then `/pulse inspect world -20 31` on the loaded target. Substitute the coordinates you found.
2. Keep listeners identical for both trials. Feed the same pulse sequence to copies with and without the [Core startup argument](#pg-core). Use `/pulse core` to check loading and horizontal traversal changes. Horizontal traversal reuses the existing direction order. Site counts cannot predict speedup.
3. **Check** piston extension and retraction order, observer pulses, comparator output, items delivered by the sorter and P99 in four orientations. Compare each orientation with its own baseline. Hotspot rankings identify where events occurred.
4. **Revert** if timing changes, items disappear or slow ticks increase. Stop the server, remove `-javaagent:PulseGuard-Core-7.0.0.jar` and restart to verify. Restore the original `telemetry.redstone` value and run `/pulse reload` after diagnosis to remove ongoing listener cost.

### 07　Crowds of entities cross pressure plates, webs or bubble columns

1. Fix entity types, counts, direction and speed. First test the original plugin combination. Record pressure plate activation and release, web slowdown, bubble column movement and existing protection rules for the interactions.
2. After enabling Core check `/pulse core` and repeat on the same course. The `EntityInsideBlockEvent` shortcut applies only with an empty listener list. If your test server has listeners for this event, keep them and compare callbacks and existing cancellation outcomes. Leave production protections enabled.
3. **Check** positions, movement, trigger order and protection results. To investigate the case without listeners, take another isolated copy and compare Core on and off within that copy. Keep the cost of removed plugins separate from any Core gain.
4. **Revert** immediately for missed triggers, ignored cancellations or unexpected positions. Remove the Core startup argument and restart. Record the blocks, entities, plugin combination and route required to reproduce the issue.

### 08　A trading hall and iron farm use too much CPU

1. Check settings and entities with `/pulse farms`, `/pulse worlds` and an on-site `/pulse inspect`. Keep `farm.enabled` off and `limits.idle-path-gap` at 0. Fix player position, simulation distance, villager count, beds and workstations. Record iron output over multiple matching periods.
2. With Core off and on, record `/pulse core` and `/pulse bench a 120` separately. Nearby golem checks can end on the first qualifying entity. The optimization reduces stream overhead on supported lists while preserving the predicate, short-circuit result and AI frequency.
3. **Check** conditions with a golem nearby and with none nearby. Verify work, sleep, return to schedule, golem spawn locations and longer-term output. A short tick sample cannot represent daily output. Also test sleeping through the night with the same player count and enchantment effects in matching equipment slots.
4. **Revert** for reproducible behavior differences or sustained increases in CPU and tail latency. Stop the server, remove the Core argument and restart. Restore comparable village state before retesting to account for villager memories and random variation.

### 09　Wool item entities pile up during shearing

1. On a copy set `mode` to `observe`, turn on `drops.enabled` and `drops.shearing`, temporarily set `drops.activate-at` to `NORMAL` and disable other drop sources and unrelated automatic controls so the mode change affects this test alone. Run `/pulse reload`. Test hand shearing and dispenser shearing with the same numbers and colors of sheep.
2. Read `/pulse drops` and complete trial A. If there are consistently no removable stacks, end the test. Otherwise run `/pulse mode adaptive` and wait until `/pulse drops` indicates active processing before trial B. Compare counter changes for candidates, actual reductions, budget skips and incompatibilities.
3. **Check** actual wool of each color, hopper collection, wool landing outside the collection area and pickup plugin behavior. Repeat to account for random yields. Combining eligible stacks within one event can change scatter and item entity counts.
4. **Revert** immediately with `/pulse mode observe` if collection drops, pickup rules fail or checks cost more than they save. Restore the original settings and run `/pulse reload`. Reverting leaves previously combined stacks intact.

### 10　A lobby contains many static armor stands

1. Visit the display as an administrator. Use `/pulse inspect` to verify the chunk. Record the location and UUIDs of displays you manage. Use `/tag <UUID> add pulse.static` only for stands meeting the [static display requirements](#pg-tools). Vanilla tag permission is also required.
2. Run `/pulse decor preview`. If counts match the inventory and there are no conflicts, run `/pulse decor freeze` and preview again. The operation applies to every eligible stand in that chunk. Exclude animated models, NPCs and machinery.
3. **Check** ownership, equipment and appearance after re-entering the chunk and after a clean restart. Compare server tick costs with the same player count and positions. Clients still render the stands, so client FPS alone cannot establish a server benefit.
4. **Revert** for unexpected behavior, repurposing or before uninstalling. Visit every affected chunk and run `/pulse decor thaw` followed by `/pulse decor preview`. Confirm zero owned stands, conflicts and failures before optionally running `/tag <UUID> remove pulse.static`. Visit moved stands at their new locations. Removing the tag or plugin alone leaves stands frozen.

### 11　Repeated image map refreshes consume CPU

1. Confirm the image plugin calls the server's map color matching API. Keep originals with gradients and transparent regions. Fix resolution, viewer count and refresh count. Measure the first render, later refreshes and heap separately.
2. Run `java -jar plugins/PulseGuard-7.1.0.jar plan`. Only if `palette` is offered, stop the server and run `java -jar plugins/PulseGuard-7.1.0.jar apply palette --offline`. If already enabled, check whether the image plugin converts colors itself.
3. **Check** palette colors, transparent regions, text edges and refresh order. Time first cache construction separately from repeated rendering. The lookup table itself takes about 16 MiB, with extra loading and construction costs.
4. **Revert** after shutdown with `java -jar plugins/PulseGuard-7.1.0.jar undo palette --offline` if only memory grows, GC increases or images change unexpectedly. Generated cache files remain.

### 12　Login waves repeatedly write the player name cache

1. Confirm that frequent writes actually target `usercache.json`. Separately record time waiting on authentication, player saves and permission databases. Use the same authorized accounts to measure initial login, repeat login and clean shutdown.
2. Run `java -jar plugins/PulseGuard-7.1.0.jar plan`. If repeating profile lookups after an abnormal exit is acceptable, shut down and run `java -jar plugins/PulseGuard-7.1.0.jar apply usercache --offline`. Start normally, run the test, shut down cleanly and restart to check.
3. **Check** whether runtime writes decrease and shutdown remains acceptable. Verify names and UUIDs, inventories, whitelist and permissions. This changes when profile data is cached on disk. Authentication and access control should stay intact.
4. **Revert** after shutdown with `java -jar plugins/PulseGuard-7.1.0.jar undo usercache --offline` if shutdown slows, forced restarts are common or another component is the bottleneck. A crash can lose new cache records. Undo cannot recover lost entries. Never simulate a crash on production.

### Keep an auditable record

Fill in one row per trial. Keep reports local and check world names, coordinates, plugin class names and other sensitive details before sharing.

| Trial and single change | Copy, players and input | Mean, P95, P99 and slow tick share | CPU, memory, network or disk | Completion time and vanilla behavior | Decision or rollback |
|---|---|---|---|---|---|
| A baseline | Record | Record | Record | Record | Keep report |
| B one change | Record | Record | Record | Record | Keep, revert or retest |

Retain only reproducible improvements. Check whether gains in one area cost more CPU, memory, bandwidth, storage or waiting time elsewhere. If results conflict, restore the previous settings and keep both reports, reproduction steps and observed differences.

[Home](#pg-home) · [Administration and diagnosis](#pg-admin) · [Native tools](#pg-tools) · [Core](#pg-core)

[Contents](#pg-toc) · [Read this page](wiki/en/fieldguide.md)

---

<a id="pg-chunks"></a>

## Chunk pregeneration

Back up the world and try a small area before opening a new region to players. Pregeneration starts only on an administrator's request. Normal exploration never starts a job. To visit an existing destination, see [Chunk preparation and travel](#pg-travel).

Regional jobs share the traversal order of complete tiles. For a square at (0,0) with radius 128, 64 full tiles cover all but 513 of 66,049 targets. Only those 513 need individual short coordinates. A small directory and shared order table are also required. P02 reduces index construction and retained storage with the same order, checkpoints and coverage.

### Check coordinates first

These commands require `pulseguard.admin`. This example checks API support, starts a radius-8 job centered on chunk (0, 0) in a loaded world called `world`, and displays its progress.

```text
/pulse engine
/pulse pregen region world 0 0 8
/pulse pregen status
```

**Use chunk coordinates.** Divide block X and Z by 16 and round each down. Block (-310, 509) is in chunk (-20, 31). The outer radius must be an integer from 1 through 128. For every shape the entire enclosing square, including the full width of edge chunks, must fit inside the world border and game coordinate limits.

| Outer radius in chunks | Square targets | Disk targets | Ring targets with half-radius hole |
|---|---|---|---|
| 8 | 289 | 197 | 148 |
| 32 | 4,225 | 3,209 | 2,412 |
| 128 | 66,049 | 51,433 | 38,580 |

A square contains `(2 × outer radius + 1)²` targets. The table counts only the positions selected by the plugin. A generator may create neighboring terrain it needs. Reserve disk space and test third-party generators on a world copy. Stopping does not undo chunks already written.

### Choose a traversal

Only one job can run at a time. Pick one command for the job. All five are available with the plugin alone. The startup flag `-Dpulseguard.core.disable=chunk` applies only to [Core](#pg-core) chunk changes.

| Command | Best fit | Traversal and checks |
|---|---|---|
| `/pulse pregen region world 0 0 8` | Filling holes or extending an existing map | Region order with adaptive lookahead when async generation status is available |
| `/pulse pregen fresh world 0 0 8` | Mostly ungenerated terrain | Region order without the extra generation status query |
| `/pulse pregen start world 0 0 8` | Expanding from the center or continuing an older job | Square rings with at most one pending status query |
| `/pulse pregen circle world 0 0 8` | Circular play area or uncertain inner coverage | Process only the disk, using the same state queries as `region` |
| `/pulse pregen ring world 0 0 8 4` | Extending a complete radius-4 disk to radius 8 | Supply outer radius first, then the already covered inner radius. Process only the difference between the two disks |

All five check for loaded targets first. `fresh` uses normal chunk loading and does not erase existing terrain.

### How it saves work

#### Omit unneeded targets before querying Paper

`circle` computes `d² = dx² + dz²` from integer offsets between chunk centers and keeps `d² ≤ outer²`. The extra condition for `ring` is `d² > inner²`. The outer boundary is included and the inner boundary is skipped. The inner radius must be an integer from 0 through the outer radius minus one. A value of 0 skips just the center chunk. The square rings used by `start` still cover all four corners.

The plugin clips the traversal before it schedules checks or loads. It counts the points in each disk row by row once, subtracts the inner count for a ring, and allocates space for the resulting target count. For example, complete the 49 targets in `/pulse pregen circle world 0 0 4`, then use `/pulse pregen ring world 0 0 8 4`. The second job skips the 49 covered targets and the 92 outside the larger disk, leaving 148 targets. **Use a full `circle` if the inner area may have gaps.** This cuts direct checks and requests. Actual writes and elapsed time depend on generation and nearby terrain.

`ShapeWalkTest` independently checks counts for every outer radius from 1 to 128 and every valid inner radius. It also samples region order across negative coordinates, boundary cases and checkpoint recovery.

#### Keep nearby requests in the same region

`region`, `fresh`, `circle` and `ring` group chunks into 32×32 regions. Inside a region they follow a Hilbert curve and omit every position outside the requested shape. This reduces transitions between region files. The deterministic order also lets a checkpoint store a single progress position instead of a full queue.

#### Check in parallel and commit in order

When Paper provides `World.getChunkGenerationStateAsync`, `region`, `circle` and `ring` start with a window of 2 positions. A streak of complete results as long as the window doubles its size. An incomplete result halves it. The size stays between 1 and 8. Results that finish early cannot advance progress past an unresolved position.

- Loaded targets count as complete. Otherwise, only an explicit `GENERATED` status lets the job skip loading the chunk.
- For missing, partial, outdated or unknown states, the job checks again in case nearby generation loaded the target, then requests `getChunkAtAsync(x, z, true)` if needed.
- Paper versions without the status API use loaded checks and normal async loads. If a query fails or remains unfinished 100 ticks after submission, this job stops issuing new status queries and processes buffered results in order. The server thread never blocks on a status result.

#### Leave room in each tick

A tick starts at most 8 new status queries and confirms at most 8 targets. The dispatch loop has a soft budget of 250 microseconds. An individual API call already in progress can take longer. Only one actual load or generation request may be pending, with at least 4 ticks between submissions. Lookahead reduces time spent waiting for successive checks. Creating new terrain still requires normal world generation.

In `ProbeWindowTest`, a simulated area had 289 fully generated targets. Every query returned on the next tick, with a fixed clock to remove real CPU time from the experiment. The job took 41 simulated ticks, peaked at 8 new queries in one tick and requested zero chunk loads. This checks scheduling and bounds. It does not predict disk latency.

### Pause, save and restore

| Action | Command | Effect |
|---|---|---|
| Pause | `/pulse pregen pause` | Stop dispatching new work. An outstanding request can still complete |
| Save | `/pulse pregen save` | Replace the previous manual checkpoint in `plugins/PulseGuard/pregen.checkpoint` with the active job's contiguous progress |
| Stop | `/pulse pregen stop` | Drop future work and let Paper finish requests it already received. Wait for the current request to drain before starting another job |
| Restore | `/pulse pregen restore` | Check the world UUID and border, then restore in a paused state |
| Resume | `/pulse pregen resume` | Clear the manual pause and wait for load conditions to allow dispatch |

Before a planned shutdown, pause, check progress and save. After restart, run `restore`, `status` and `resume` in that order. The `PG6D` checkpoint stores the world UUID, center, outer radius, consecutive completed count and inner radius marker. A disk uses `-1` to include the center. A ring uses `0` or a positive radius for the excluded disk. Existing `PG2` square rings, `PG3R` square regions and `PG3F` fresh maps retain their traversal order. Unconfirmed positions are checked again. Saving and resuming are manual. Discard old progress after restoring, replacing or resetting a world.

### Verify the job

1. Use `/pulse pregen status` to compare processed targets, loaded skips, fully generated skips, async load submissions and buffered positions. After restore, total progress includes the checkpoint. Other counters cover the current run.
2. If progress stalls, check `/pulse chunks` for the reason. The default warmup lasts 200 ticks. The scheduler checks rolling average and P95 tick times and waits for recent slow ticks, bursts, heap usage and chunk pressure to subside. In `settings.yml`, `chunks.pregen-max-players` set to 0 disables the player count check. Manual jobs can still run while observing. Use `pause` to suspend them.
3. A world unload, a border that no longer contains the task, or an actual load failure ends the job. Resolve the cause, then restore a valid checkpoint or start checking the same area again.
4. Compare runs on identical world copies, holding player counts, cache conditions and generator settings steady. Check coverage, actual loads, elapsed time and P99. Skip counts alone cannot predict a TPS gain.

[Home](#pg-home) · [Configuration](wiki/en/config.md)

[Contents](#pg-toc) · [Read this page](wiki/en/chunks.md)

---

<a id="pg-travel"></a>

## Chunk preparation and travel

When several administrators travel to the same established outpost, PulseGuard shares the pending read for their destination chunk. Other plugins can opt into this API. Vanilla `/tp`, existing travel commands from other plugins and [pregeneration](#pg-chunks) keep their own behavior.

P03 reclaims completed or cancelled slots before rejecting a 65th caller. An abandoned read remains available to later callers. If nobody is waiting at completion or timeout, world, chunk and border resolution can be skipped. The cap of 64 live waiters remains unchanged.

### Travel to an existing location

Run this command in the game as a player with `pulseguard.admin`. The example places your feet at Y 90 in the center of the destination block. Substitute coordinates you have already checked.

```text
/pulse travel world -310 90 509
```

- Supply a loaded world name and three integer **block coordinates**. A namespaced world key also works. The command can only move the player running it.
- Stand still while waiting. Each tick checks your session, permission, life state, world and position. Moving, disconnecting, dying or losing permission cancels travel. Looking around is fine. Leaving and returning to the same spot within a single tick may go undetected.
- The target chunk must already exist. The read uses `gen=false`. If the target is unavailable, the command stops without searching for an alternative. After arrival, ordinary view distance rules may still cause nearby chunks to load or generate.

#### Landing checks

The feet and head blocks must be air. The floor must be on the list of accepted solid surfaces, including stone, dirt, obsidian and common planks. Magma, slabs, liquids and unlisted surfaces are rejected. The entire destination block must fit inside the world border at a valid height. Travel also stops if you are asleep, riding, carrying passengers, taller than 2 blocks or wider than 1 block.

After confirming the chunk is still loaded, the main thread calls the native teleport once in that same check. It preserves current orientation and uses the `COMMAND` cause. Other plugins can still cancel or alter the teleport event. These checks cannot rule out nearby hostile mobs, traps or later changes.

### How reads are shared

The key combines the world UUID, chunk X and chunk Z. Matching coordinates in different worlds are independent. If a read is already underway, each new caller gets a separate result for that read. With no pending read, a loaded chunk returns `READY` immediately. Only the remaining cases require an async read from Paper.

| Limit | Behavior |
|---|---|
| 32 distinct pending destinations | Existing groups can still accept callers up to their own limit |
| 64 callers per destination | Includes the first caller. A cancelled waiter's slot is released when the group ends |
| 200 ticks from the first submission | Later callers share the original deadline. After timeout the underlying read may still finish |
| 32 pending administrator trips | Each player can have at most 1 pending trip |

PulseGuard holds no permanent chunk cache or plugin loading tickets. `READY` describes the instant of the check. World unload and plugin shutdown clear the relevant requests without forcibly cancelling work owned by Paper.

### Integrate another plugin

#### Declare a dependency

Add the PulseGuard JAR as a compile-only dependency. For example, add `compileOnly files('libs/PulseGuard-7.1.0.jar')` to the calling project's Gradle `dependencies` block. Let the server load PulseGuard as a separate plugin at runtime. Keep its classes out of your own JAR. Declare the load order in your plugin's `plugin.yml`.

```yaml
depend: [PulseGuard]
```

#### Request a chunk on the main thread

Place this method in the calling plugin's `JavaPlugin` subclass. Call it from the Paper main thread. It converts block coordinates to chunk coordinates with arithmetic shifts, including for negative values. The example only logs the result. Before taking action, validate the player, permissions and precise destination again.

```java
private void prepare(org.bukkit.World world, int blockX, int blockZ) {
    var pulse = org.bukkit.plugin.java.JavaPlugin.getPlugin(
        io.pulseguard.PulseGuard.class);
    var id = world.getUID();
    int cx = blockX >> 4;
    int cz = blockZ >> 4;

    pulse.chunks().prepare(world, cx, cz).thenAccept(result -> {
        if (!isEnabled()) return;
        if (result != io.pulseguard.ChunkBroker.Result.READY) {
            getLogger().fine("Chunk request ended with " + result);
            return;
        }
        var current = org.bukkit.Bukkit.getWorld(id);
        if (current == null || !current.isChunkLoaded(cx, cz)) return;
        getLogger().fine("Chunk ready " + cx + ", " + cz);
    });
}
```

Calling `prepare` off the main thread throws `IllegalStateException`. For immediate hits or refusals, `thenAccept` can run within the current call. For the pending reads in this example, the server thread delivers results. Keep callbacks short, avoid blocking I/O, and never wait for `get()` or `join()` on the main thread. Each caller receives its own future. Cancelling your wait leaves the others intact.

#### Handle the result

| Result | Meaning and next step |
|---|---|
| `READY` | The chunk was available. Recheck its world and loaded state before use |
| `UNAVAILABLE` | No usable chunk. Check whether it was generated or has just unloaded |
| `OUTSIDE` | The chunk is out of range or does not intersect the border. The API checks intersection only. Validate the exact block yourself |
| `BUSY` | Read or waiter capacity is full. Retry later without spinning |
| `TIMEOUT` | The read was still pending at the deadline. Check disk and server load |
| `UNLOADED` | The world is invalid, replaced or unloading. Resolve a valid world again |
| `FAILED` | The read failed or returned unexpected coordinates. Check logs and target details |
| `CLOSED` | PulseGuard is disabled. Stop submitting requests |

### Verify sharing

Compare the chunk preparation counters in `/pulse status` before and after the test. They cover pending reads, loaded hits, async submissions, shared waits, capacity refusals and timeouts. Choose an existing, unloaded chunk and make several requests before the first read completes. A target already in memory will increase the loaded-hit counter instead.

In the `ChunkBrokerTest` simulation, 64 requests for a single destination made 1 Paper API submission, and each caller received `READY`. Paper may also coalesce lower-level work, so API calls alone cannot establish physical disk reads or a TPS gain.

[Home](#pg-home) · [Configuration](wiki/en/config.md)

[Contents](#pg-toc) · [Read this page](wiki/en/travel.md)

---

<a id="pg-tools"></a>

## Native settings, region sampling and static decorations

PulseGuard 7.1.0 can preview, apply or reverse nine individual native settings on the server host. It can also read a sample of region file headers. In-game decoration commands affect armor stands in the administrator's current chunk. Applying settings, freezing stands and thawing them can leave persistent changes. Switching to observation or removing the JAR does not reverse them. Back up the configuration and world first.

### Offline configuration tool

#### Preview and apply

Open a terminal in the **server root**, the directory containing `server.properties` and `config`. Use the server account and its Java environment. The examples assume the original JAR filename. In game, `/pulse engine` only shows help and reports chunk status API support.

```sh
java -jar plugins/PulseGuard-7.1.0.jar plan
```

`plan` is read-only. Check each file, key, current value and proposed value. Leave matching or customized values alone. Measure the current workload before choosing one change to evaluate.

The following example suits a server where chunk compression is expensive, spare disk space is available and map tools support LZ4. **Stop the server normally and check that the control panel will not restart it.** The `--offline` flag indicates your confirmation that the server is stopped. The utility neither stops the server nor checks for a running instance.

```sh
java -jar plugins/PulseGuard-7.1.0.jar apply lz4 --offline
```

Run `plan` again, review the file diff, then restart and repeat the same workload. Compare CPU usage, disk space and save latency. Substitute another option for `lz4` as needed. Changing one setting at a time makes the results easier to interpret.

#### Nine supported changes

| Option | File and field | Accepted change | Benefit and trade-off |
|---|---|---|---|
| `lz4` | `region-file-compression` in `server.properties` | `deflate → lz4` | Lower compression and decompression CPU cost for newly written or updated chunks, usually at the cost of more storage. Check backup and editor support first |
| `explosions` | `environment.optimize-explosions` in `config/paper-world-defaults.yml` | `false → true` | Reuse entity lookups during explosions. Test TNT chains, rapid block changes and protection plugins on a world copy. Per-world settings can override the default |
| `cache` | `misc.region-file-cache-size` in `config/paper-global.yml` | `256 → 512` | Reduce repeated file opens when crossing many regions. Check file descriptor limits and memory headroom first |
| `send` | `chunk-loading-advanced.auto-config-send-distance` in `config/paper-global.yml` | `false → true` | Avoid extra chunk sends when client view distance is lower than the server's send distance. Skip if already enabled |
| `transport` | `use-native-transport` in `server.properties` | `false → true` | Use native networking where supported, primarily on Linux. Expect no extra benefit if already enabled or unsupported |
| `threshold` | `network-compression-threshold` in `server.properties` | `256 → 512` | Skip compression for packets measuring 256 through 511 bytes. Useful if many such packets make compression expensive and bandwidth is available |
| `compression` | `misc.compression-level` in `config/paper-global.yml` | `default → 1` | Select an explicit low compression level for network packets that reach the threshold. The effect depends on the implementation and its default level. Measure CPU and outbound traffic |
| `palette` | `misc.use-map-color-cache` in `config/paper-global.yml`, formerly `settings.use-map-color-cache` in `bukkit.yml` | `false → true` | Cache RGB to map palette matches for plugins that frequently convert images. Building and retaining the table costs CPU and memory |
| `usercache` | `players.save-user-cache-on-stop-only` in `config/paper-global.yml`, formerly `settings.save-user-cache-on-stop-only` in `spigot.yml` | `false → true` | Defer routine player name and UUID cache writes to a clean shutdown. A crash or forced termination can lose recent cache entries |

#### Validate against your workload

- **Chunk delivery and networking**. `send` reduces excess chunk delivery without changing simulation distance. `transport` affects network I/O. `threshold` determines which packets undergo compression and `compression` sets the level for those packets. Neither changes the region file format. Compare networking thread CPU, outbound bytes per second and latency using the same player count, client view distances and flight route. Measure the connection from a proxy to its players separately. Keep existing settings if bandwidth is tight.
- **Compression defaults across versions**. In the two builds checked, connection initialization passes `-1` for `default` to the underlying compressor. Behavior can vary between implementations. The separate property `network-compression-threshold=-1` disables packet compression, leaving no benefit from changing the level. The utility preserves custom thresholds. If level 1 fails to reduce CPU cost, increases traffic or causes proxy issues, stop the server and run `undo compression --offline`.
- **Map colors**. When plugins use Paper's map color matching API, the cache can map 24-bit RGB to a palette index by direct lookup. The table alone uses about 16 MiB. Loading, building and storing it have additional costs. Compare first and subsequent renders of the same image set and check heap usage. Plugins supplying palette indices or doing their own color matching may see no benefit. Undo leaves generated cache files in place.
- **Player name cache**. Consider `usercache` if updates write `usercache.json` frequently. Compare write counts and clean shutdown time for the same series of joins and name lookups. An abnormal exit can require fresh profile lookups. This setting leaves player saves, permissions, the whitelist and authentication rules intact. Undo restores the timing of future writes. It cannot recover lost entries.
- **Chunk storage and explosions**. Read performance from `lz4` changes gradually as records are written or updated. `cache` keeps region files open without keeping all their chunks loaded. Track save latency, disk growth, open handles and resident memory after repeated travel. Test `explosions` on a world copy with the same TNT layout, timing, damage and block outcomes. Revert if behavior changes.

#### Choosing between current and legacy file locations

We checked the configuration implementations in Paper 1.21.11 build 133 and 26.4.1 build 90. The locations for `palette` and `usercache` differ between those builds. The utility checks the existing `config/paper-global.yml` first. A matching global key takes priority. If a modern top-level `players` section is present but the target is missing, the utility refuses the change. It checks Bukkit or Spigot files only for the legacy layout. A comment containing the exact key name may also cause it to skip a change. Avoid duplicating fields across files.

Undo records for these two settings are tied to the original file and section. If you intend to restore the old values, undo before upgrading or migrating. After migration, the utility rejects a record referencing the old location. Compare your backup with the active settings and keep the record intact.

#### Rollback and troubleshooting

Stop the server again and run the matching option in the same server root to restore its previous value.

```sh
java -jar plugins/PulseGuard-7.1.0.jar undo lz4 --offline
```

- Applying a setting creates `.pulseguard-<option>.undo` in the server root with the setting identifier, old and new values and original file digest. Rollback checks the record format and current field value, preserving later edits to other fields. The record cannot restore the entire file or distinguish a field that was changed and later set back to the same value. Keep records on their original server.
- **Undoing LZ4 affects subsequent writes only.** Neither applying nor undoing the setting recompresses the entire world. Old and new formats may coexist.
- The utility expects regular UTF-8 files of up to 2 MiB in their standard locations, with one existing occurrence of the key. Use standard two-space YAML indentation or simple single-line properties. Missing or duplicate keys, symbolic links, complex syntax, custom values or a pre-existing undo record may prevent an edit. Keep custom settings intact.
- The tool writes a temporary file in the same directory, verifies the contents and rechecks the source for concurrent changes before an atomic replacement. Keep your backup if the filesystem lacks atomic moves or permissions differ. Verify access permissions, extended attributes and effective values after replacement.

### Read-only region sampling

**P04 Header access order**　Reuse the location table and check record headers and overlaps in physical sector order. Comparisons with the prior algorithm covered 1,000 synthetic tables including overlaps, out-of-range offsets and external flags. This offline change is excluded from server totals.

Run from the server root after a clean shutdown. Select an existing directory for the world and version you use. The two paths below illustrate different layouts. Quote paths containing spaces.

```sh
java -jar plugins/PulseGuard-7.1.0.jar regions world/region --offline
java -jar plugins/PulseGuard-7.1.0.jar regions "world/dimensions/minecraft/overworld/region" --offline
```

- **Scope**. Use a relative directory inside the server root at most 12 components deep. It must end in `region` for terrain, `entities` for entities or `poi` for points of interest. Absolute paths, `.`, `..` and links are rejected. The tool examines at most 4,096 directory entries and 64 candidates named like `r.-1.2.mca` in filesystem order. The maximum file size is 512 MiB. Skipped candidates count toward the limit. The scan stays in that directory.
- **Reads**. The tool reads the 4,096-byte location table and the first five bytes of each record, up to 1,024 per region. It never decompresses NBT, loads chunks, reads external `.mcc` payloads or writes data. Invalid offsets, overlapping allocations, inconsistent lengths or changes detected during inspection exclude the entire file. Oversized files, links, non-regular files and read errors are also skipped.
- **Output**. Total records include external references. Internal records are grouped into GZip, Deflate, raw, LZ4 and custom or unknown. Internal payload bytes exclude length fields, codec markers, padding and external files. Total accepted file bytes include headers and padding. Multiply unreferenced sectors by 4,096 to obtain bytes outside the active allocations and header. Future writes can reuse this space. It cannot be assumed reclaimable.
- **Decisions**. Mixed Deflate and LZ4 records can result from gradual rewrites. If Deflate is common and profiling shows high compression CPU, test `lz4` independently. If opening and closing files dominates, check handle limits and test `cache`. The sample cannot predict savings for the entire world. For unexpected results, verify shutdown, paths and backups first. This command does not validate NBT integrity, repair files or compact regions.

### Static decorations

**P05 Repeated positions**　Preview and freeze use 32 slots for exact bubble-column results within one synchronous command, world and chunk. Collisions or other chunks force a read. An exception disables reuse. Thaw builds no table. In a test with 128 stands interleaved across four blocks, bubble checks fell from 128 to four. The same 64 stands qualified. Other state checks still run. Scattered stands may yield few hits.

#### Select and preview

Choose permanent, stationary displays that you control and that play no role in animation or gameplay. A player with `pulseguard.admin` must be there in person. Vanilla `/tag` requires its own permission. Record the world and chunk coordinates first, then substitute one verified entity UUID for the placeholder.

```text
/tag <UUID> add pulse.static
/pulse decor preview
```

Preview examines only the current loaded chunk, once its entities are ready. It reports eligible stands, existing ownership markers, conflicts and failures without changing entities. The `pulse.static` tag is case-sensitive. Eligible stands must be valid, alive, persistent, ticking, invulnerable markers with gravity disabled and no motion.

Stands are skipped if mounted, carrying passengers, leashed, falling, swimming, gliding, burning, displaying flames, accumulating freeze ticks, in water, lava or a bubble column, or under potion effects. Avoid vehicles, NPCs, machinery and models managed by other plugins.

#### Freeze and thaw

After reviewing the count, run `/pulse decor freeze`. It rechecks **every eligible stand** in the current chunk. PulseGuard stores each entity's own UUID under the persistent key `pulseguard:decor_tick_v1` before calling Paper's `setCanTick(false)`. This skips much of the routine tick work. Equipment updates and death handling can still occur, and clients still render the stands.

**Before removing the plugin or reusing a display, visit each affected chunk, thaw the stands and check the result.**

```text
/pulse decor thaw
/pulse decor preview
```

Recovery requires a matching UUID in PulseGuard's ownership marker. It still works after removing the original tag or changing the stand's attributes. If a stand moved, go to its new location. Verify that the ownership, conflict and failure counts are all zero. You can then remove the tag with `/tag <UUID> remove pulse.static`.

Stands already disabled by another plugin without PulseGuard ownership stay untouched. If UUIDs differ, the marker type is wrong or another plugin also controls ticking, check your backup and third-party settings first. Thaw explicitly sets ticking to `true`. The public API has no operation to clear the override and restore inheritance from the world default.

### References

- [Mojang's region compression notes](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-20-5) explain storage costs and the treatment of existing chunks.
- Paper documents [server properties](https://docs.papermc.io/paper/reference/server-properties/), [global settings](https://docs.papermc.io/paper/reference/global-configuration/) and [world settings](https://docs.papermc.io/paper/reference/world-configuration/). Check the files generated by your installed version.
- [Bukkit settings](https://docs.papermc.io/paper/reference/bukkit-configuration/) and [Spigot settings](https://docs.papermc.io/paper/reference/spigot-configuration/) cover the older map color and player name cache fields. Check the [Paper global configuration source](https://github.com/PaperMC/Paper/blob/main/paper-server/src/main/java/io/papermc/paper/configuration/GlobalConfiguration.java) for recent fields. The main branch can change.
- The [region file format guide](https://minecraft.wiki/w/Region_file_format) covers location tables, sectors and external references.
- The [Paper ArmorStand API](https://jd.papermc.io/paper/1.21.11/org/bukkit/entity/ArmorStand.html) provides `canTick` and `setCanTick`.

[Home](#pg-home) · [Plugin configuration](wiki/en/config.md) · [Core optimizations](#pg-core)

[Contents](#pg-toc) · [Read this page](wiki/en/tools.md)

---

<a id="pg-gameplay"></a>

## Optional automatic controls and vanilla behavior

A fresh `settings.yml` uses `mode: adaptive` with the gameplay controls below disabled. Each feature has its own switch. Review the [configuration](wiki/en/config.md) after upgrades because migration can carry earlier settings forward. Servers that rely on vanilla output and timing can leave these controls off and use [Core](#pg-core), [chunk tools](#pg-chunks) and [travel preparation](#pg-travel) independently.

P01 uses a 64-bit set of open drop positions per event. Full and consumed stacks leave future searches. Hashes only select candidate materials. The similarity and original-item checks still apply. Ninety 64-stack comparisons covered the high bit, mixed materials, ineligible items, 16 and 64 caps and identity of retained objects.

### Try a change safely

1. On a copy of the world, change one feature at a time. Set `mode` to `observe` in the file, enable the feature and run `/pulse reload`. Add case-sensitive world names to `excluded-worlds` as needed.
2. Query the module to confirm coverage. Observation does not cancel events. The machine module can predict overruns and the drops module estimates candidate stacks. Other modules may not count hypothetical interventions. High-frequency listeners add work even in observation mode.
3. Run `/pulse mode adaptive` for a temporary trial. Compare tick times, production and machine timing under equivalent load. Run `/pulse mode observe` to stop intervention, then verify distances and spawn intervals. Cancelled events cannot be replayed. See [two-run testing and reports](#pg-admin).

### When load triggers a change

After 200 ticks of warmup, the controller evaluates the latest 200 ticks every 100 ticks. By default it needs two consecutive qualifying evaluations to move up one band and four to move down one band. Times below use the default thresholds in milliseconds.

| Transition | Condition |
|---|---|
| NORMAL → BUSY | P95 ≥ 41 and either mean ≥ 41 or P95 ≥ 52 |
| BUSY → CRITICAL | P95 ≥ 52 and either mean ≥ 52 or P95 ≥ 78 |
| CRITICAL → BUSY | Mean < 41 and P95 < 52 |
| BUSY → NORMAL | Mean ≤ 32 and P95 < 41 |

After warmup, if at least 8 of the latest 20 ticks reach 125 ms, burst protection temporarily treats enabled event controls as CRITICAL and pauses new pre-generation work. It remains active for about 80 ticks after the count drops below the threshold. World distances, monster spawn intervals and player send distances still use the regular load band. Set `diagnostics.burst-ms` to 0 to disable this protection.

### World distances and chunk pressure

`distance.view` controls world view distance and `distance.simulation` controls simulation distance. Each setting moves by at most one chunk every 200 ticks. The default target reduction is 1 chunk in BUSY and 3 in CRITICAL. The default floors are 6 for view distance and 5 for simulation distance. A lower starting value stays below the floor. The current simulation distance also constrains the view target. Empty worlds and recovering worlds move back toward their original settings.

`chunks.adaptive` adds local pressure to enabled distance controls. It cannot turn those switches on. Every 200 ticks each world gains one point for meeting any of these conditions, up to 4 points. Two consecutive quiet windows remove one point.

- At least 1,800 chunk loads or 240 newly generated chunks.
- Loaded chunk count reaches `chunks.loaded-limit`. Zero disables this check by default. `chunks.world-limits` can override it for individual worlds.
- Heap use reaches 88% and loads exceed unloads by more than 64 chunks.

A score of 2 or 3 adds one chunk of reduction. A score of 4 adds two. This can happen while the global band is NORMAL. Simulation distance affects active entities and farms. The suggested reduction in `/pulse chunks` only applies when its controls are enabled. PulseGuard relinquishes settings changed by another owner. Check `/pulse worlds` for conflicts. Pending world restorations are retried every 1,200 ticks while the world stays loaded.

### Player network

**P06 Queue rotation and reads**　Runs with `network.enabled`. Rotate existing nodes via Java 21 sequenced views and `putLast`. Moving players skip idle and ping reads. Idle or normal-load cases skip ping reads. Reuse the client distance within one adjustment. On 4,096 fixed inputs, decisions and strike counts matched. Ping reads fell from 4,096 to 1,110 and idle reads from 4,096 to 3,318. These figures count API reads.

With `network.enabled` on, the plugin checks up to 12 players every 5 ticks. The same player is checked at least 60 ticks apart. Each reduction is at most 2 chunks. Only outbound chunk distance changes. The player's simulation and loading radii remain unchanged.

- After 240 idle seconds, the target cap is 4 chunks, even in NORMAL.
- For active players in BUSY or CRITICAL, ping ≥ 220 ms adds one point and ping ≤ 176 ms removes one, within a 0–5 range. At 3 points the target cap is 7 chunks. Normal load resets this score.
- Flying, gliding, riding, `pulseguard.network.bypass` permission or a known individual distance override can prevent control or trigger release. PulseGuard checks client view distance and yields to external changes.

Use `/pulse network` to see how many players are actually under management. Sending fewer chunks may delay distant terrain appearing. It cannot fix the underlying network latency.

### Machines, redstone and hoppers

Start by changing the existing `machines.piston.action` to `observe`. Reload and run `/pulse machines`. Each world has separate budgets by signal and cubic cell. `side` sets the edge length, `rate` is the refill per 20 ticks and `burst` is the number of events a full bucket can cover at once. Pistons default to side 8, refill 12 and capacity 18. Pistons in the same cell share this allowance.

| Signal | Available actions |
|---|---|
| `piston` extension, `dispenser` pre-dispense, `note` playback, `bell` without an initiating entity | `'off'`, `observe`, `critical`, `busy` |
| `redstone` current change, `hopper` inventory search, `fluid` water or lava flow | Only `'off'` and `observe` |

`critical` intervenes in CRITICAL. `busy` intervenes in BUSY and CRITICAL. Keep the quotes around `'off'`. Three overruns in the same cell within 20 ticks trigger a cooldown of 20 ticks by default. The first event after cooldown gets through. A rapid recurrence can extend the cooldown up to eightfold. When the table is full or slots collide, a new location passes through and counts as missed. Compare predicted overruns with actual cancellations. Cancelling events can change the sequence of precise machines.

The independent `limits.piston`, `limits.redstone-tnt` and `limits.dispenser-firework` settings cover piston extensions, redstone ignition of TNT and dispenser-launched fireworks. Each counts per chunk over 200 ticks. Excess events may be cancelled in CRITICAL. Zero disables a limit. Setting a machine action to observe still leaves these independent chunk limits in effect.

### Spawning, pathfinding and farms

- `monster-pacing.enabled` changes positive MONSTER spawn intervals in occupied worlds to 2× the original value in BUSY and 3× in CRITICAL. Longer intervals affect production.
- `limits.natural` and `limits.spawner` count the entities listed in `limits.mob-types` by source. All listed types share the same allowance for each source. The window counts attempts per chunk over 200 ticks. Excess attempts may be cancelled and aborted in CRITICAL. `limits.idle-path-gap` can suppress frequent path requests by listed mobs without targets, even when destination blocks differ. Zero disables each control.
- `farm.enabled` tracks activity in 16×16×16 sections. Villagers form one group. Cows, pigs, chickens and sheep share another. Two adjacent 100-tick windows separately estimate distinct active UUIDs. The larger estimate is used. Collisions and sampling gaps may undercount. `/pulse farms` shows activity density and may miss stationary entities.
- In CRITICAL, default activity thresholds are 16 villagers or 24 livestock. Above or at the threshold, repeat requests from the same adult to the same destination block are checked at gaps of 6 and 8 ticks respectively. Exemptions include trading, sleeping, named, leashed, riding and breeding-ready mobs, plus requests with an entity target. Damage or interaction grants 120 ticks of protection by default.
- `farm.breeding-limit`, `farm.natural-limit` and `farm.spawner-limit` default to 0. Positive limits count separately by dense section, group and 100-tick window. The breeding check skips events with an explicit breeder. Natural and spawner checks cover only the listed livestock. Budgeted sampling defaults to 1,200 events per tick with a 450-microsecond soft budget. Further events pass through once a budget is exhausted.

### Coalescing drops

`drops.enabled` combines matching plain items from an allowlist within the same event, starting in BUSY by default. Sources include selected mob loot, ores or crops from one block, berry harvesting and sheep shearing by players or dispensers. It skips player deaths and never scans items on the ground. XP handling only observes native merge events.

For plain items stackable to 64, a single event with 40 + 40 + 40 may produce 64 + 56. The total stays the same, but entity count, spread and pickup order can change. The default limits are 32 stacks per event and 256 per tick shared across worlds. If the budget is insufficient, the entire event is skipped. With custom loot plugins, check `/pulse drops` in observation mode first and disable individual sources as needed. Check hopper collection and how downstream plugins process the result.

[Wiki home](#pg-home)

[Contents](#pg-toc) · [Read this page](wiki/en/gameplay.md)

---

<a id="pg-admin"></a>

## Administration and performance diagnosis

Use `/pulse` or its alias `/pulseguard`. Commands require `pulseguard.admin`, granted to operators by default. The console can run queries and start recordings. The panel, action bar, on-site decoration tools and self-teleport require an online player. Examples use in-game syntax.

### What to do during a slowdown

1. Check `/pulse status` and `/pulse history`. After startup or a reload, allow 200 ticks for warmup. Look for sustained high tick times or isolated spikes.
2. Compare `/pulse doctor` and `/pulse incidents` with chunk activity, heap usage, GC and load changes around the same time.
3. Run `/pulse trace start 60` as you reproduce the problem. Repeat the same route, machine cycle or farm activity. Use `/pulse trace status` to find frequently sampled calls.
4. Save a snapshot with `/pulse report` before changing settings or reloading. Make one change and use the two-run procedure below to check the result.

### Panel and action bar

- `/pulse panel` opens a read-only menu with 12 entries. Hover for a snapshot taken when the panel opened. Clicking closes it and prints current details in chat. Clicking does not change settings or start a recording.
- `/pulse watch` toggles your action bar. After warmup it updates every 100 ticks with the load band, mean MSPT, P95, P99 and heap use. Logging out ends the subscription.
- `/pulse help` lists commands. Use `/pulse status` for a console overview.

MSPT measures milliseconds per game tick. At 20 TPS the budget is about 50 ms per tick. P95 means roughly 95% of sampled ticks took that long or less. When the mean looks stable but P99 or the peak is high, try to reproduce a short stall. Tick-based windows span more real time as TPS falls.

### Common queries

| Command | What to look for |
|---|---|
| `/pulse status` | Current mode, tick times, sensor cancellations, missed hotspot entries, chunk preparation and pre-generation status. The world tuning timer covers only that loop. |
| `/pulse history` | Last 10 load samples. Each covers 200 ticks and updates every 100 ticks, so adjacent samples overlap. |
| `/pulse doctor` | Suggestions based on heap use, GC, new terrain, repeated loads and slow ticks. The GC delta comes from cumulative JVM collector time. Some collection work may occur concurrently. |
| `/pulse incidents` | Latest 12 incidents from a buffer of 32, including load changes, burst protection and spikes. The default spike threshold is 120 ms. Nearby spikes can be grouped. |
| `/pulse worlds` | Players, chunks, entities, block entities, view and simulation distances per world, plus ownership, conflicts and pending restoration. |
| `/pulse chunks` | Loads, new chunks, unloads, pressure by world and the reason pre-generation is waiting. Chunk totals refresh every 200 ticks. |
| `/pulse network` | Idle and high-latency player counts, managed send distances, adjustments and conflicts. |
| `/pulse farms` | Villager and livestock activity, path exemptions, suppressed repeats and events let through when the budget ran out. |
| `/pulse machines` | Events, budget overruns, actual cancellations and local hotspots. Overruns may be projections only. |
| `/pulse drops` | Candidate stacks, stacks actually saved, work skipped for budget reasons and native item or XP merge events. |
| `/pulse core` | Optional [Core](#pg-core) status, transformed sites, fingerprint skips and errors. These are class-load counts. They cannot measure how often the changed code ran or how much time it saved. |
| `/pulse engine` | Show the command for a read-only offline settings preview and whether the server supports asynchronous generation-state queries. This command leaves server files untouched. |

### Locate a busy chunk

`/pulse hot` shows up to 10 chunk and event-type pairs. It uses the last complete 200-tick window unless that whole window was empty, in which case it uses the current window. Filter by type with commands such as `/pulse hot piston`. Coordinates are chunk X/Z. High event counts alone cannot establish CPU cost.

| Type | Collection settings |
|---|---|
| `chunks`, `natural`, `spawner`, `piston`, `tnt`, `firework` | `telemetry.events` enables this group. An individual chunk limit also registers its required listener. Spawns use `limits.mob-types`. TNT covers redstone ignition and fireworks cover dispenser launches. |
| `redstone`, `drops`, `hopper` | Use `telemetry.redstone`, `telemetry.drops` and `telemetry.hopper` respectively. Hoppers count inventory searches. Enabling machine observation alone does not enable these chunk counters. |

Fresh installs leave these counters off. Edit [settings.yml](wiki/en/config.md), run `/pulse reload`, then reproduce the workload. For example, set only `telemetry.redstone` to `true` to investigate redstone and check `/pulse hot redstone`. Disable that listener again when finished.

Players can use `/pulse inspect` for the current chunk. From the console, try `/pulse inspect world -20 31`. Divide block coordinates by 16 and round down. Block X = −310 falls in chunk X = −20. This command checks one already-loaded chunk only when its entities are ready. It prints a total and the eight most numerous entity types. Successful inspections share a three-second server-wide cooldown.

### Sample slow ticks

`/pulse trace start` defaults to 60 seconds. Choose 10 to 300 seconds of wall time. Only one session can run at a time. `/pulse trace status` shows the current or last session, and `/pulse trace stop` ends the recording early and prints results.

The background sampler waits about 25 ms between checks. It reads the main thread stack only once the active tick has lasted at least `diagnostics.trace-after-ms`, which defaults to 75 ms. It tracks up to 256 distinct labels and shows the eight most frequent. Labels contain class and method names. The sampler does not record arguments or chat.

A long stall can appear in multiple samples, while a short spike can fall between checks. Use these locations to guide further profiling. If you need a full call tree, record the same workload with Paper's spark profiler. Keep sampling conditions consistent across performance comparisons.

### Compare two runs

1. Choose one [optional control](#pg-gameplay). Set `mode` to `observe` in the file, enable the control and reload. Once load stabilizes, run `/pulse bench a 120`.
2. Confirm A is complete with `/pulse bench status`. Run `/pulse mode adaptive`, allow the control to reach its trigger conditions and use the module query to confirm that an adjustment actually happened.
3. Reproduce the same player count, movement, machine inputs and duration. Run `/pulse bench b` and wait for it to finish. Use `/pulse bench` to see both results and B − A.
4. Export the report before deciding whether to keep the change. Use `/pulse mode observe` to end the temporary intervention. Edit the file to make a persistent change.

A accepts 10 to 600 seconds and defaults to 120. The duration is converted at 20 ticks per second. A value of 120 means 2,400 valid ticks. B reuses A's tick count. Neither run changes modes automatically. Results include mean player count, mean tick time, P95, P99 and the fraction of ticks over 50 ms. Negative time differences mean lower tick times. Share differences use percentage points. Compare item output, arrival times and player experience too.

`/pulse bench cancel`, changing modes or a successful reload cancels the active run. Completed results stay in memory. Completing a new A clears the old B. To compare Core or offline changes across restarts, export separate reports for each run. Caches, storage state and player activity can all affect the result.

### Save reports and roll back

`/pulse report` takes a main-thread snapshot and writes `plugins/PulseGuard/reports/pulse-<timestamp-in-ms>.html` in the background. Check the server log for completion after the queue confirmation. Exports share a 10-second cooldown with one writer at a time. Each report includes up to 360 sample windows and module summaries. Open the file offline. PulseGuard does not upload or rotate old reports.

**Check sensitive information before sharing.** Reports may contain world names, chunk and machine coordinates, pre-generation boundaries, player counts, plugin classes and call sites. Redact a copy before posting publicly.

`/pulse mode observe` stops optional event interventions and attempts to restore world settings, player send distances and monster spawn intervals. Verify with `/pulse worlds` and `/pulse network`. Temporary modes are in memory only. `/pulse reload` reads the file again, restarts warmup, clears recent load history and trace results, and retains the pre-generation job on success.

Separate administrator actions have their own controls. Use `/pulse pregen pause` or `/pulse pregen stop` for [chunk jobs](#pg-chunks). `/pulse travel world -310 90 509` takes block coordinates, as described in [travel and chunk preparation](#pg-travel). `/pulse decor preview` inspects the current chunk. `/pulse decor freeze` makes a persistent change to eligible static armor stands. Run `/pulse decor thaw` in each affected chunk before removing the plugin. Mode changes also leave Core and offline settings in place.

[Wiki home](#pg-home)

[Contents](#pg-toc) · [Read this page](wiki/en/admin.md)

---

<a id="pg-faq"></a>

## Troubleshooting and removal

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent.

Record the Paper build, Java version, plugin version and last change. Preserve the first full stack trace. Repeated hot reloads can hide the original error.

### Why is the difference small?

A fresh install leaves simulation intact. It starts no generation task and freezes no entities. Core needs a separate startup option and can help only when matched code runs. Database, network or unrelated plugin bottlenecks may dominate. Follow the [comparison guide](wiki/en/compatibility.md).

### Startup fails or no sites are active

- Check Java, file names and the working directory. Put the agent option before `-jar`. Quote the entire option if the path contains spaces. Remove it if Core is missing.
- If `/pulse core` cannot detect the agent, check the actual JVM arguments and log. Some classes load only after a world or mechanism becomes active.
- A mismatch leaves the original class intact. Never replace hashes by hand. Check the matrix and duplicate agents. For `VerifyError`, `ClassFormatError`, `LinkageError` or unusual event behavior, remove the agent argument, restart and repeat the test.

### How do I isolate a Core change?

Keep `-javaagent:PulseGuard-Core-7.0.0.jar` and add `-Dpulseguard.core.disable=path,collision,mob` before `-jar`. Restart and check `/pulse core` for the path, collision and mob exclusions. Valid names are `ai`, `path`, `collision`, `hopper`, `wire`, `chunk`, `packet`, `mob`, `world`, `network` and `foundation`. Narrow the comparison to one group at a time with the same world, plugins and actions.

- A disabled group retains each matching class in full. Other site counts in that class can also decrease. Exclusion counts increase only as matching classes load. Generic changes in other classes can still apply with all eleven groups excluded.
- If the log shows `Unknown disabled group`, the invalid name left Core inactive for this launch. Fix the spelling or remove `-Dpulseguard.core.disable=…` and restart. Neither `/pulse reload` nor `observe` reloads the JVM agent. See [startup switches](wiki/en/config.md).

### Where did profiles go?

Edit only `settings.yml`. The legacy `/pulse profile` command prints migration help. `/pulse mode observe` is temporary and leaves the file alone. Console commands can omit the slash. Check `pulseguard.admin` for permissions. Keep administrative access and exact coordinates private.

### Why is generation waiting?

Check `/pulse pregen status` and `/pulse chunks` for warmup, bursts, player count, heap use, chunk pressure and manual pauses. Restored jobs require `/pulse pregen resume`. Border changes and failed loads may stop a job. Avoid editing progress counters to skip gaps.

### Why do target counts differ at the same radius?

`/pulse pregen start world 0 0 8` expands from the center to cover a square of 289 targets. `/pulse pregen circle world 0 0 8` selects the 197 targets inside the disk. `/pulse pregen ring world 0 0 8 4` skips the 49 covered inner targets as well, leaving 148. The last two arguments are the outer radius and the already covered inner radius in chunks, in that order. An inner radius of 0 excludes the center chunk.

`ring` skips the entire inner disk including its boundary. Use `circle` again if there might be holes. Paper may write neighboring chunks while generating dependencies. The `PG6D` checkpoint stores shape and contiguous progress. After restoring, check `/pulse pregen status`. See [pregeneration and recovery](#pg-chunks).

### Full removal

1. Stop pregeneration and export any needed reports. Run `/pulse mode observe` to attempt distance restoration and check `/pulse worlds` and `/pulse network`.
2. Visit every affected decoration chunk and run `/pulse decor thaw`. The tag may already be gone, but the entity and ownership record must exist.
3. Stop the server. Follow [Native tools](#pg-tools) to undo selected settings. Remove the Core `-javaagent` and `-Dpulseguard.core.disable=…` options before moving Core and the plugin out. Keep a backup of data and logs.
4. Restart and verify. Generated terrain, existing compressed chunks and previously cancelled events cannot be undone by uninstalling. Restore a world backup if needed.

### Reporting issues and privacy

Include reproduction steps, enabled switches, expected and actual results, Core status and results with it disabled. Redact player identities, coordinates, world names, addresses, tokens and sensitive configuration. Avoid sharing an entire server directory.

[Contents](#pg-toc) · [Read this page](wiki/en/faq.md)

---
