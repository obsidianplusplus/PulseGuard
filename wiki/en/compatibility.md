# Compatibility and verification
[简体中文](../zh-CN/compatibility.md) · [English](../en/compatibility.md)

PulseGuard 6.0.0 was built with JDK 25 and targets Java 21 bytecode. [Paper recommends](https://docs.papermc.io/paper/getting-started/) Java 21 for 1.21.11 and Java 25 for the 26.x builds below. The plugin has no required companion plugins. Optional [Core](core.md) bundles privately namespaced ASM 9.9.1.

## Builds checked

| ID | Paper build | Target classes | General sites | Seven groups | Total sites | Extra skips |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 100 | 104 | 16 | 120 | 0 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 100 | 104 | 16 | 120 | 0 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 100 | 104 | 16 | 120 | 0 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 101 | 105 | 16 | 121 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 102 | 107 | 16 | 123 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 103 | 110 | 16 | 126 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 103 | 110 | 16 | 126 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 103 | 110 | 16 | 126 | 1 |

Select a version to open the Paper build metadata. G and H are separate 26.4.1 alpha and beta builds. Each row covers a complete offline check with all groups enabled. General sites cover enums, horizontal loops, events, hashing and short-circuit queries. Totals count code substitutions. See the [method index](sites.md).

## Coverage of the seven new groups

All eight builds have the same site counts for the seven groups below. Actual use depends on the workload. A packet, for instance, may need no long integer encoding. Use `/pulse core` to check the groups loaded so far.

| Group | Sites per build | Operations and details |
|---|---|---|
| `ai` | 2 | [Entity AI](brainpaths.md) activity checks and nearest item selection |
| `path` | 1 | Node assembly during [path reconstruction](brainpaths.md) |
| `collision` | 3 | [Collision](collision.md) clipping, boolean sweeps and closest points |
| `hopper` | 2 | [Hopper](hopperwire.md) slot state and receiver cooldown checks |
| `wire` | 2 | [Redstone](hopperwire.md) wire connections and neighboring conductors |
| `chunk` | 2 | [Chunk storage](networkio.md) unpacking and palette re-encoding |
| `packet` | 4 | [Packet encoding](networkio.md) for variable-length integers, lengths and fixed-width bit sets |

## Interpreting verification results

- Independent builds against eight Paper API artifacts each produced 104 classes matching the release JAR byte for byte. 179 JUnit tests passed across 26 groups, covering configuration migration, listener reloads, cancellation, permissions, chunk scheduling and bytecode transformations.
- JDK 25 loaded the actual Core and each build’s Paper classes, then resolved declared methods for the target classes. Build A also passed on Java 21. Linked class totals matched every row, with zero transformation errors and zero missing dependencies.
- Dependency resolution on E–H also loaded `net.minecraft.world.level.levelgen.feature.Feature`. Its bytes differed from the fingerprint for earlier builds. Core left the original class intact. This class falls outside the target lists for E–H, accounting for one extra skip per row.
- A and H each ran a baseline JVM and a JVM with Core. Per build, `GeometryProbe` checked 100,000 geometry inputs. `CodecProbe` covered 600,022 integer encodings, 513 fixed-width bit sets, 320 packed arrays and eight palette translations of 4,096 entries each. Output digests matched within each build for both probes. See [collision](collision.md) and [codecs](networkio.md) for replay instructions.
- These checks did not start the Paper main process or simulate multiplayer load. B–G received linkage checks. The two sample comparisons above cover only A and H.

## Checking a deployment and rolling back

1. Record the full Paper build from `/version`. With the same world copies, plugin set and JVM options, compare the base server, plugin alone and plugin with Core. Restart and warm up before replaying a fixed route. Alternate the trial order.
2. Run `/pulse core`. On-demand loading can keep counts below the offline totals. Excluding a group preserves whole classes and may also reduce general site counts. For unexpected skips or errors, save the startup log and build number, then follow [Core instructions](core.md) to stop, remove the agent argument and restart.
3. Capture hot methods with [Paper spark](https://docs.papermc.io/paper/profiling/) and compare allocations, GC, mean and P99 MSPT using the [performance guide](performance.md). At similar player counts, check path endpoints, collision boundaries, item arrival ticks, piston order, chunk contents, client decoding and event cancellation. Tick costs can differ even at 20 TPS.

## Coverage limits

Unlisted historical and future builds require separate checks. Folia is unsupported. Test modified forks, other bytecode agents, third-party generators and protection plugin combinations on a copy. The main plugin works independently even when Core matches no classes.
