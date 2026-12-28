# Core internals
[简体中文](../zh-CN/core.md) · [English](../en/core.md)

Core is an optional startup component. It uses the [JVM class transformation API](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/ClassFileTransformer.html) to modify selected class bytes in memory at first load. Paper files, saves and game assets stay intact. Test on a staging copy with your normal plugin set.

Four groups are new in 7.0. Check the [catalog](directions.md) when isolating a subsystem. Earlier item sensing belongs to `ai`, full neighbor ranking to `mob`. Use `-Dpulseguard.core.disable=ai,mob` to isolate both. Earlier integer encoding uses `packet`, new tracking differences use `network`. The groups are independent.

## Install and roll back

1. Stop the server. Place `PulseGuard-Core-7.0.0.jar` next to the Paper JAR in the server root. Keep the plugin in `plugins/`.
2. Add the agent argument before `-jar` in the existing Java command. Keep the existing memory, GC and launch options. Replace `paper.jar` with the server file name.
3. Look for `[PulseGuard Core 7.0.0]` in the startup log and run `/pulse core` in game. If your host restricts JVM arguments, use the plugin alone.
4. To roll back, stop Paper, remove the `-javaagent` option and restart. Remove the option before moving the file or the JVM may fail to start. Reloading the plugin cannot undo class changes.

~~~sh
java -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

## Exclude a group at startup

With Core installed, all matching groups participate by default. Keep a single `settings.yml`. For an isolation run, change the JVM arguments and replay the same machine and inputs. This example excludes hoppers and redstone.

~~~sh
java -Dpulseguard.core.disable=hopper,wire -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

| Group | Use when checking |
|---|---|
| `ai` | [Item targets and activity requirements](brainpaths.md) |
| `path` | [Path node order and reachability](brainpaths.md) |
| `collision` | [Rays, sweeps and nearest points](collision.md) |
| `hopper` | [Slot classification and receivers](hopperwire.md) |
| `wire` | [Conduction and dust connections](hopperwire.md) |
| `chunk` | [Section unpacking and palette translation](networkio.md). Plugin pregeneration remains available |
| `packet` | [Variable-length numbers and fixed bitsets](networkio.md). Offline compression settings remain unchanged |
| `mob` | [Neighbors, attributes, collisions, paths and hoppers](mob7.md) |
| `world` | [Terrain, sky light, sections, fluids and structures](world7.md) |
| `network` | [Tracking, packets, NBT and identifiers](network7.md), independent of `network.enabled` |
| `foundation` | [Spatial, text, inventory, ticks, maps and weights](foundation7.md) |

Use comma-separated, case-insensitive names. Each matching class stays entirely original, including other transformations in that class. This avoids emitting an unchecked combination. `/pulse core` distinguishes opt-outs from mismatched fingerprints. Unknown names prevent Core registration for that startup. The plugin works independently. Remove the property and restart to restore the groups. `/pulse reload` cannot change loaded classes.

## Shared transformations and their limits

| Kind | Work in the original call | What still runs |
|---|---|---|
| `enum` | A fresh array from each `values()` | A class-local constant resolves at first use. The loop body keeps its original order |
| `plane` | Horizontal iterator creation, hasNext and next | Index the server's own direction order. Preserve continue and early exit |
| `event` | Bukkit wrappers, locations and event objects with no recipients | Read the current handler list on every call and use the original dispatch with any listener |
| `scalar` | Varargs array and potential primitive boxing for `Objects.hash` | Read all fields first, then preserve hashing order and integer overflow |
| `stream` | Construct a direct Stream pipeline for anyMatch | Iterate recognized lists with the original predicate, returning on first match. Other lists keep stream dispatch |

## Enums and horizontal neighbors

Public `Direction.values()`, `EquipmentSlot.values()` and similar calls still produce independent copies. Only reviewed read-only loops qualify. Escaping arrays and extra uses of the array slot disqualify the site. [JVM dynamic constants](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/invoke/ConstantBootstraps.html) reuse the resolved result. See [Lithium's discussion of enum allocation](https://github.com/CaffeineMC/lithium/wiki/Configuration-File/de76c83afc3440e38c1573385be69f4a64079bc3).

The horizontal pass uses [Guava Iterables.toArray](https://guava.dev/releases/33.4.8-jre/api/docs/com/google/common/collect/Iterables.html) to read `Direction.Plane.HORIZONTAL` in server order without assuming compass order. It replaces the local iterator and matching stack map entries, advancing the index before entering the body. Fluid slope, redstone, rail, scaffolding, sugar cane, vine, AI and world generation decisions remain in the original code. On 26.4.1 #90, 36 of 56 horizontal iterator calls passed all checks.

## Which events can skip construction

| Event | Trigger | Preserved behavior |
|---|---|---|
| `EntityInsideBlockEvent` | Entry logic in 23 block classes including hoppers, webs, pressure plates, bubble columns, rails and portals | Original effects, teleportation, damage and subsequent work |
| `EntityPathfindEvent` | Before path creation | Border and path algorithm |
| `PreCreatureSpawnEvent` | Natural spawn precheck | Spawn rules, cancellation and abort |
| `ExperienceOrbMergeEvent` | XP orb merge attempt | Original amounts, conditions and merge |
| `SheepRegrowWoolEvent` | Sheep regrowing wool after eating | Original regrowth |
| `EntityToggleSitEvent` | A panda sits down | Original state change. Other animal branches stay intact |

Core reads the length of `HandlerList.getRegisteredListeners()` every time. Even a single statistics listener keeps the original path active. Farm path controls, spawn telemetry and merge statistics can therefore reduce the benefit. Tools observing construction outside Bukkit's handler list may observe a difference. The pass leaves hopper transfers, redstone updates, chunk ticks, spawning rates and AI frequency intact.

## Object hashing and list queries

The whole method must match a reviewed `Objects.hash(fields…)` shape. All fields are read into locals before the fold starts at 1 and multiplies by 31 before adding each field hash. Nulls, NaNs, signed zero and overflow retain their semantics. A reference hash that mutates a later field still sees the original argument snapshot used for this computation. No hash is cached. See [site coverage](sites.md) and the [Java Objects reference](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Objects.html).

Golem sensing, deep sleep and enchantment slots replace just the direct `anyMatch`. The original lambda, captured slot, order and short circuit stay intact. The sleep method still uses its separate filter and count. Known lists include ArrayList, Arrays.asList, selected List.of and Guava immutable lists, and fastutil ObjectArrayList. The list must remain stable during evaluation. Other implementations retain their original Stream.

## Fingerprints, counters and troubleshooting

- Core verifies class name, input SHA-256 and output SHA-256 on first load. Unknown input or transformation error leaves the original class. There is no dynamic attachment or retransformation. A subsequent transformer can invalidate the reviewed result.
- `/pulse core` reports submitted classes with site counts and startup exclusions. Some classes may load later. Skips include same-name variants from other versions or third-party edits. These counts cannot measure invocations or time saved.
- Compare redstone order, fluid spread, protection vetoes, item counts and XP on identical fixtures. Remove the argument and restart on verification or linkage errors. See [verification](compatibility.md), [measurements](performance.md) and [troubleshooting](faq.md).
