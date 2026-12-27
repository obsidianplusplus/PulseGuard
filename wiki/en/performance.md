# Performance experiments
[简体中文](../zh-CN/performance.md) · [English](../en/performance.md)

The results distinguish isolated calls using real Paper classes from simulated scheduling and live deployment. No multiplayer load test ran. Results apply to the stated local JVM and inputs.

## Isolated timings with real Paper methods

Paper 26.4.1 #90 beta implementation classes, JDK 25.0.5.1 and a fixed 384 MiB heap. Three fresh JVMs per condition in baseline, Core, Core, baseline, baseline, Core order. Each process warms up eight batches and takes the median of eleven measured batches. The table reports the median of those three process medians. Checksums matched throughout. Raw samples are in `evidence/core/*.cost`.

| Input | Paper ns/op | Core ns/op |
|---|---|---|
| Path 8 | 118.47 | 38.14 |
| Path 128 | 12,644.16 | 371.68 |
| Path 1,024 | 128,916.45 | 2,962.82 |
| Unpack 4 bit | 1,397.02 | 1,005.37 |
| Unpack 8 bit | 1,981.42 | 888.72 |
| Unpack 13 bit | 2,568.85 | 893.80 |
| VarLong 7 bit | 0.59 | 0.59 |
| VarLong 64 bit | 8.26 | 5.24 |

- Path reconstructs a path from an existing chain. The 8, 128 and 1,024 node cases run 60,000, 3,750 and 468 times per batch. Long paths amplify front insertion cost. Real mobs can spend most of their CPU on expansion and terrain evaluation.
- Unpack expands 4,096 entries per call and runs 4,096 times per batch. The first development run regressed at 13 bits in a general loop. The final version uses constant shifts. All rows show final measurements. Disk, generation and palette allocations are outside this loop.
- VarLong writes 600,000 values per batch to a reused 32-byte heap buffer. Single-byte values show no visible gain. Uniform random longs favor long encodings. The JIT may eliminate work in these loops, especially for single-byte values. Do not apply these timings to the whole Netty pipeline.
- To replay, substitute `Costs.java` for `Workload.java` in the commands below, run `Costs` without `color` and use `-Xms384m -Xmx384m`. See source for seed and batch sizes. Scheduling, JIT behavior and input distributions matter.

## Semantics and operation counts

| Scenario | Result | Outside this check |
|---|---|---|
| [Sensing](brainpaths.md) | 256 synthetic candidates, 3,514 → 256 distance calls, same visibility order | Plugins moving entities |
| [Collisions](collision.md) | 100,000 real method cases per endpoint with identical bytes | Live entity piles and movement |
| [Hoppers and redstone](hopperwire.md) | Matching digests for 1,024 inventories, 24 insertions and 20,736 dust connections per endpoint with in-memory neighbors and required stack data | Complete circuits and Bukkit events. Conduction branch tested synthetically |
| [Selection](chunks.md) | Radius 8 contains 289 square targets, 197 inside the circle and 148 excluding radius 4 | Disk latency and dependent chunks |
| [Packets and sections](networkio.md) | Before and after SHA-256 matched within each endpoint build | Real logins, protocol plugins, Anti-Xray and throughput |

## Allocations in real classes

Paper 26.4.1 #90 beta runtime classes, JDK 25.0.5.1, separate process per condition, 256 MiB initial and maximum heap, default JIT. The test builds 4,096 inputs from seed 12052026 and warms up with 12 rounds of 250,000 calls. Each of seven measured rounds invokes hashCode 1,000,000 times. The table reports median current-thread allocation. An accumulated hash is published to a volatile field and compared.

| Class | Original bytes per million | Core enabled | Matching checksum |
|---|---|---|---|
| `TextColor` | 40,000,000 | 0 | 91,349,474 |
| `Vec2` | 56,000,000 | 0 | -243,965,130 |

Each condition produced the same seven readings. Zero means no additional thread allocation was observed inside the measured loop. The measurement excludes warm-up, input construction, constant resolution, class loading, other threads and other server work. Actual call frequency and JIT behavior determine any server impact. These results do not cover other classes.

## Repeating the experiment

The source file `verify/Workload.java` needs the corresponding runtime classes and dependencies you are authorized to use. Set `PAPER_CP` to the combined classpath for the actual core, API and dependencies. Run from a built source tree in Bash. On Windows adjust variable syntax and use semicolons as classpath separators.

~~~sh
javac -proc:none -cp "$PAPER_CP" -d build/probe verify/Workload.java
java -Xms256m -Xmx256m -cp "build/probe:$PAPER_CP" Workload color
java -Xms256m -Xmx256m -javaagent:build/libs/PulseGuard-Core-6.0.0.jar -cp "build/probe:$PAPER_CP" Workload color
~~~

Repeat both java commands with `vec` in place of `color`. Check equal hashes and transformations of 0 before and at least 1 after. The test stops if ThreadMXBean allocation counters are unsupported. See `evidence/core/*.perf` for all seven readings.

## Semantics and scheduling

- `Faces.java` and `VerifyFaces.java` load original and transformed test loops with real server directions and Guava. Each endpoint, 1.21.11 #133 and 26.4.1 #90, passed 49 cases. A synthetic loop created one iterator in 10,000 invocations while the escaping method still returned fresh iterators.
- `HotPathsTest` compares 10,000 field combinations including null, NaN, signed zero and integer boundaries. A reference with side effects tests read order. `StreamsTest` checks short circuiting, custom list fallback and mismatched signatures. Event tests cover dynamic registration, veto, removal and spawn abort.
- `ProbeWindowTest` uses 289 complete targets, next-tick replies and a fixed clock. It finishes in 41 simulated ticks with a peak of 8 probes and 0 actual loads. `ChunkBrokerTest` shares one underlying API request among 64 waiters for the same target. Neither experiment measures disk latency.

## Deployment decision

1. Compare separate identical copies of Paper alone, the plugin alone and the plugin with Core. Then isolate one native option. Keep JVM, plugins, world, population and route constant and reverse the order.
2. Use [Paper spark](https://docs.papermc.io/paper/profiling/) to check relevant methods, allocation rates, GC time, P95/P99 and output. Core counters cannot show invocation frequency. Export reports before restarts because comparisons are in memory.
3. Check machine throughput, event vetoes and wait time. Record inconclusive results when changes stay within baseline variability. Roll back on regressions, lost vetoes or worse tail latency and keep a reproducible fixture. See the [field guide](fieldguide.md).
