# Complete feature catalog
[简体中文](../zh-CN/features.md) · [English](../en/features.md)

7.1 adds [200 callable operations and selective activation](compute.md). The service starts disabled. Existing 7.0 functionality remains independent.

**Check how a feature is activated.** A fresh plugin installation samples load and chunk traffic, displays status and exposes on-demand services. Pre-generation, travel and decor edits require commands. Core needs a JVM argument. The nine native settings require individual offline changes and a restart. There is no global profile to select.

## Five changes in the 7.0 plugin

See [all 51 additions](directions.md). These five use existing workflows without additional scheduled jobs or new configuration switches.

| ID | Trigger | Saving and limits |
|---|---|---|
| P01 | [Drop estimation or merging](gameplay.md) | Track only open recipients. For eight or more stacks, group by material hash then verify material and similarity. Bit counts locate survivors after deletion. Retain encounter order, whole donors and rollback. Merging starts disabled |
| P02 | [Region-based pregeneration](chunks.md) | Share full 32×32 Hilbert tiles and keep short local coordinates only at the boundary. Cumulative lengths support random checkpoint access. Skip complete tiles outside the circle or in its hole. Small tasks may contain only boundary tiles |
| P03 | [Shared reads](travel.md) | Reclaim completed and cancelled waiter slots. If all clients abandon the request, skip world and border resolution at completion. Paper still owns the read and later callers may join |
| P05 | [Static decorations](tools.md) | Reuse the bubble-column check for matching positions within one command. Evaluate the remaining state per stand. No cross-command block cache |
| P06 | [Player view distances](gameplay.md) | Rotate existing online nodes without creating entries, removing UUIDs or reinserting them. Preserve order, batch sizes and cooldowns |

P04 is an additional [offline region survey](tools.md) change. Validate location records, sort disordered offsets by physical sector and read each five-byte header in order. Adjacent intervals detect overlaps. In the 1,024-record interleaved fixture, backward seeks dropped from 511 to zero and total distance between start offsets fell from 523,776 to 1,023 sectors. The byte count was unchanged. Disk latency was not measured.

## Seven areas retained from 6.0

Groups identify Core behavior for troubleshooting. Pregeneration is a plugin command. Shared techniques appear once even when they touch several methods or versions.

| Area | Technique | Work avoided | Server retains |
|---|---|---|---|
| [Entity AI](brainpaths.md) | Order drops by distance and encounter index with a heap, stop at the first visible item | Repeated distances and finishing the sort | Eligibility, ties, line of sight and cadence |
| Entity AI | Single activity lookup in Brain | Presence check followed by a second lookup | Memories and schedules |
| [Paths](brainpaths.md) | Append then reverse | Shifting all earlier nodes for each insertion | A*, goals, costs and reachability |
| [Collision](collision.md) | Lazy ray projections | Arithmetic for rejected planes | Hit boundaries and face precedence |
| Collision | Stop boolean sweeps at the first hit | Finding the closest point for a yes/no answer | Full hit queries keep their result |
| Collision | Accumulate nearest point numerically | Temporary vectors for losing candidates | Shape and tie rules |
| [Hoppers](hopperwire.md) | Decide a mixed inventory as soon as full and empty slots are seen | Reading the remaining slots | Empty, full and stack limits |
| Hoppers | Skip cooldown-only emptiness scan for known receiving containers | A redundant receiver pass | Insertions, cooldowns, loot and events |
| [Dust](hopperwire.md) | Reuse conductor result, defer upper position | Duplicate decisions and unused coordinates | Attenuation and neighbor order |
| Dust | Reuse the four connection sides | Decoding the same shape twice | Dots, crosses and slopes |
| [Chunk loading](chunks.md) | Disk and ring pregeneration | Requests and probes outside the selection | Terrain and dependent neighbor loads |
| [Chunk data](networkio.md) | Constant-shift unpacking | Per-lane loop work for common widths | Storage layout and tail bounds |
| Chunk data | Call-local ID translations | Repeated palette lookups in mixed blocks | Registration order and identity |
| [Packets](networkio.md) | Group variable-length integer writes | Repeated calls for a single value | Bytes and packet boundaries |
| Packets | Count VarLong length from the top bit | Repeated length tests | Signed representation |
| Packets | Reuse exact-width bitset bytes | A redundant allocation and copy | Width checks and padding |

[Isolate a group](core.md) · [Method timings](performance.md) · [Research](research.md)

## Workloads and optimizations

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

Each mechanism is described once even if it applies in several classes. The [site audit](sites.md) lists exact classes and methods. Third-party teleports remain separate. Worker threads do not directly edit worlds.

## Native server features

| Group | Independent options | Conditions and cost |
|---|---|---|
| Storage | `lz4`, `cache` | Chunk compression or repeated file opens. Allow disk space or more handles respectively |
| Explosions | `explosions` | Entity queries during bursts. Check chains and protected regions |
| Chunk sending | `send` | Follow client needs. Less distant terrain sent to low-distance clients |
| Network | `transport`, `threshold`, `compression` | Native transport, higher small-packet threshold, lower compression level. Platform or bandwidth constraints apply |
| Image maps | `palette` | Repeated nearest-color lookups. Cache memory and warm-up |
| Player profiles | `usercache` | Defer name cache saves to normal shutdown. Crashes can lose cache updates |
| Read-only checks | `plan`, `regions` | Preview settings or sample region headers, usage, gaps and anomalies. No compaction or repair |

Use `apply` or `undo` for one change at a time. See the [offline tools](tools.md).

## Independent options affecting gameplay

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

Interventions start disabled. A true child setting remains subject to its parent module. See [gameplay](gameplay.md) and [all settings](settings.md) for observation, burst handling, recovery and defaults.

## Built-in administration

- `status / history / doctor / incidents` show averages, percentiles, heap and GC, historical windows, spikes and diagnostic advice.
- `worlds / chunks / network / machines / farms / drops` show scope, pressure, conflicts, exemptions, bypass counts and actual interventions.
- `hot / inspect` expose nine hotspot filters and a loaded-chunk inspection. Hotspots require the corresponding source. They cannot measure CPU directly.
- `panel / watch` provide twelve read-only menu entries and a personal action bar. `trace` samples slow stacks. `bench` records A/B rounds. `report` exports local HTML.
- `core / engine` show transformed sites and offline tool guidance. `mode / reload / help` pause and resume controls, reload settings and display help.

The [command reference](commands.md) includes aliases, parameters, permissions, console restrictions and migration. The [field guide](fieldguide.md) starts from server symptoms.
