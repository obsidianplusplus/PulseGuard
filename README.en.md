# PulseGuard 7.1.0 · Paper performance toolkit

[简体中文](README.md) · [English](README.en.md)　/　[Wiki HTML](Wiki.html#en/home) · [Wiki Markdown](wiki/en/home.md)

**Standard Paper 1.21.11–26.4.1 with eight checked builds.** Fresh installations use `plugins/PulseGuard-7.1.0.jar` and one `settings.yml`. No client installation. Optional Core needs a startup argument. Folia is unsupported.

**[200 callable algorithms in 7.1](#pg-compute)**　[Entities](#pg-entityops) · [Worlds](#pg-worldops) · [Networking](#pg-networkops) · [Machines](#pg-machineops). Disabled by default. Requires offline verification and a consuming plugin. The read-only example uses four. Core stays at 7.0.0 with no new automatic game patches.

**[51 server optimizations in 7.0](#pg-directions)**　Five ship in the plugin and 46 use Core. Checked builds support 50 or 51. Eight conditional changes and an offline optimization are listed separately. Jump to [entities and paths](#pg-mob7), [world and chunks](#pg-world7), [network and NBT](#pg-network7), [spatial and data structures](#pg-foundation7), [collisions](#pg-collision) or [hoppers and redstone](#pg-hopperwire).

**For the internal changes**, put `PulseGuard-Core-7.0.0.jar` in the server root, insert `-javaagent:PulseGuard-Core-7.0.0.jar` before `-jar`, restart and run `/pulse core`. Pregeneration and shared reads work with the plugin alone.

Start with the [feature list](#pg-features) and [benchmarks](#pg-performance). This book covers 25 root commands, 98 settings and nine offline options. All 244 tests passed. Multiplayer TPS is unmeasured.

[Command and settings reference](REFERENCE.en.md) · [Operator handbook](OPERATIONS.en.md) · [Technical handbook](TECHNICAL.en.md) · [200 compute operations](COMPUTE.en.md) · [Release notes](CHANGELOG.en.md)

<a id="pg-toc"></a>

## Contents

1. [Getting started](#pg-home)
2. [200 compute operations in 7.1](#pg-compute)
3. [Entities, paths and villages · 50](#pg-entityops)
4. [Chunks, terrain and lighting · 50](#pg-worldops)
5. [Packets, NBT and interfaces · 50](#pg-networkops)
6. [Inventories, redstone and collisions · 50](#pg-machineops)
7. [51 server optimizations introduced in 7.0](#pg-directions)
8. [Complete feature catalog](#pg-features)
9. [Core internals](#pg-core)
10. [Entities, paths, voxels and transfers](#pg-mob7)
11. [World generation, skylight and section data](#pg-world7)
12. [Chunk tracking, networking and NBT](#pg-network7)
13. [Spatial scans, scheduled ticks and common algorithms](#pg-foundation7)
14. [Entity decisions and path reconstruction](#pg-brainpaths)
15. [Collisions, rays and nearest points](#pg-collision)
16. [Hoppers and redstone dust](#pg-hopperwire)
17. [Chunk data and packet encoding](#pg-networkio)
18. [Core transformations by method](#pg-sites)
19. [Administrator commands, permissions and panel](#pg-commands)
20. [Complete settings.yml reference](#pg-settings)
21. [Native settings, region sampling and static decorations](#pg-tools)
22. [Chunk pregeneration](#pg-chunks)
23. [Chunk preparation and travel](#pg-travel)
24. [Optional automatic controls and vanilla behavior](#pg-gameplay)
25. [Server operator's validation guide](#pg-fieldguide)
26. [Configuration and migration](#pg-config)
27. [Administration and performance diagnosis](#pg-admin)
28. [Compatibility and verification](#pg-compatibility)
29. [Performance experiments](#pg-performance)
30. [Server optimization research and trade-offs](#pg-research)
31. [Troubleshooting and removal](#pg-faq)
32. [Build and verification](#pg-build)
33. [Release notes and upgrades](#pg-changelog)

<a id="pg-home"></a>

## Getting started

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent.

PulseGuard 7.1.0 targets standard Paper servers. The plugin prepares selected terrain, skips complete chunks and shares reads for the same destination. Optional Core optimizes entity decisions, path reconstruction, collisions, hoppers, redstone, section conversion and packet encoding. A fresh install retains gameplay timing.

Start with [51 changes in 7.0](#pg-directions), then see [entities and paths](#pg-mob7), [terrain and light](#pg-world7), [tracking and packets](#pg-network7) or [common methods](#pg-foundation7). P01–P03, P05 and P06 run in the plugin. Another 46 changes require [Core](#pg-core).

Start with the [feature catalog](#pg-features) or [twelve practical cases](#pg-fieldguide). Find [commands and permissions](#pg-commands), [all 98 settings](#pg-settings) and [every Core site](#pg-sites). Check the [release notes](#pg-changelog) before upgrading.

### First launch

1. Back up worlds and configuration, stop the server and remove older PulseGuard JARs. Put only `PulseGuard-7.1.0.jar` in `plugins/`. Keep Core outside this directory.
2. Start Paper as usual. Run `/pulse status` or open `/pulse panel` in game. Fresh defaults preserve distances, simulation, spawning, redstone, hoppers and items.
3. After an upgrade, review `plugins/PulseGuard/settings.yml`. Existing installations retain their effective settings. See [Configuration and migration](#pg-config).
4. To reduce temporary objects in server code, follow the [Core instructions](#pg-core) on a staging server and add the JVM startup option. The plugin never installs Core automatically.

### Pick a starting point

| Workload | First step | Page |
|---|---|---|
| Many nearby drops or long paths | Inspect sensing and path reconstruction | [AI and paths](#pg-brainpaths) |
| Dense collisions or complex blocks | Distinguish ray, sweep and nearest-point queries | [Collision geometry](#pg-collision) |
| Sorters or stepped dust | Reduce container and conductor queries while preserving timing | [Hoppers and dust](#pg-hopperwire) |
| Section conversion or packet CPU | Separate I/O waits, palette work and protocol writes | [Chunks and packets](#pg-networkio) |
| Filling gaps or opening new areas | Region order, lookahead and checkpoints | [Pregeneration](#pg-chunks) |
| Concurrent travel to the same location | Share pending reads | [Travel and API](#pg-travel) |
| Costly saves, explosions or galleries | Test individual Paper settings or opt in static decor | [Native tools](#pg-tools) |
| Dense farms, drops or machines | Decide which behavior changes are acceptable before enabling features | [Optional controls](#pg-gameplay) |
| Unknown lag | Review slow ticks and stacks, then compare equivalent workloads | [Operations](#pg-admin) |

### Supported environments

Targets standard main-thread Paper from 1.21.11 to 26.4.1. Eight specific builds across seven versions were checked. On other builds Core still validates every class fingerprint. No client installation is required. Folia is outside the supported scope. See [Compatibility and verification](#pg-compatibility).

### Using this guide

Switch between English and Chinese at the top. The offline HTML includes search, section links, light and dark themes, and code copying. Press `/` to focus search and `Esc` to close an overlay. Language selection is for documentation. In-game messages remain in Chinese. See [Troubleshooting](#pg-faq) or [Build and verification](#pg-build).

Review the [allocation experiments](#pg-performance) or explore [open-source and commercial research](#pg-research) to distinguish implemented techniques from candidates.

[Contents](#pg-toc) · [Read this page](wiki/en/home.md)

---

<a id="pg-compute"></a>

## 200 compute operations in 7.1

**All 200 start disabled.** The main plugin exposes `ComputeEngine`. A consuming plugin replaces its own scans, sorts, planning or encoding with selected methods. Only an explicit caller using verified, enabled operations changes that workload. Servers without callers can leave the service off. No new Paper methods are patched automatically.

| Group | Count | Examples |
|---|---|---|
| [E001–E050 Entities](#pg-entityops) | 50 | Shared routes, memory filters, targeting, villages and trading |
| [W001–W050 Worlds](#pg-worldops) | 50 | Chunk demand, dependencies, palettes, structures and lighting previews |
| [N001–N050 Networking](#pg-networkops) | 50 | Codecs, audience differences, NBT, registries, recipes and interfaces |
| [M001–M050 Machines](#pg-machineops) | 50 | Transfers, ingredient matching, steady circuits, collision batches and fluids |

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

**Sparse W001 was slower** because the grid scan outweighed the saving. Use W012 only where intermediate writes are unobservable. Never coalesce redstone events with it. The remaining 197 operations have no individual timings. See [build and replay](#pg-build) and [previous measurements](#pg-performance).

[Contents](#pg-toc) · [Read this page](wiki/en/compute.md)

---

<a id="pg-entityops"></a>

## Entities, paths and villages · 50

Read the [compute service contract](#pg-compute) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/EntityKernels.java` and tests in `verify/lab/EntityCheck.java`.

Browse · [Chunks, terrain and lighting](#pg-worldops) · [Packets, NBT and interfaces](#pg-networkops) · [Inventories, redstone and collisions](#pg-machineops)

### E001 – E010

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E001 | Route components · `routeIslands` | Union bidirectional static links to reject disconnected routes. Rebuild when traversal rules change | `PathFinder.findPath` |
| E002 | Binary cost search · `actionCosts` | Use deque ends for zero and unit edges instead of heap updates. Only valid for binary costs | `PathFinder.distance` |
| E003 | Shared next-hop map · `sharedNextHop` | Reverse BFS from goals answers all origins on unit edges. Ties follow discovery order | `PathNavigation.createPath` |
| E004 | Landmark lower bounds · `landmarkBounds` | Combine exact landmark distances for admissible goal bounds. Ignore missing cells and invalidate when the undirected graph changes | `PathFinder.getBestH` |
| E005 | Route displacement runs · `displacementRuns` | Store run endpoints and indices of equal integer displacement vectors. Reconstruct all steps before executing actions | `Path.getNodePos` |
| E006 | Clearance envelopes · `routeWidths` | A max heap computes bottleneck widths for many body sizes in one traversal. Caller certifies edge widths | `WalkNodeEvaluator.isNeighborValid` |
| E007 | Certified shortcut selection · `shortcutPlan` | Backward dynamic programming minimizes hops on certified forward shortcuts. Links must preserve required interactions | `PathNavigation.followThePath` |
| E008 | Replan overlap · `routeOverlap` | A prefix failure table finds suffix-prefix overlap in linear time. Node IDs must encode relevant action state | `Path.sameAs` |
| E009 | Patrol forecast · `patrolStates` | Binary lifting forecasts many steps in a deterministic patrol model. Only for plans without intermediate side effects | `Path.advance` |
| E010 | Loop-erased walks · `eraseDetours` | A node-position stack erases loops in linear time. Repeated states must be interchangeable without required stops | `PathNavigation.trimPath` |

#### Call signatures

~~~java
// E001
int[] routeIslands(int[][] links);
// E002
int[] actionCosts(int[][] links, int[][] cost, int source);
// E003
int[] sharedNextHop(int[][] incoming, int[] goals);
// E004
int[] landmarkBounds(int nodes, int[][] distances, int goal);
// E005
int[] displacementRuns(int[] x, int[] y, int[] z);
// E006
int[] routeWidths(int[][] links, int[][] widths, int source);
// E007
int[] shortcutPlan(int[][] forward);
// E008
int routeOverlap(int[] previous, int[] next);
// E009
int[] patrolStates(int[] successor, int[] starts, long[] steps);
// E010
int[] eraseDetours(int nodes, int[] walk);
~~~

### E011 – E020

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E011 | Goal reservation · `reserveGoals` | Reserve up to 64 resource flags per goal in priority order. Only eligible non-preempting goals | `GoalSelector.goalContainsAnyFlags` |
| E012 | Parallel brain selection · `matchingMemories` | Represent agents as bit columns per memory, testing required and forbidden slots for up to 64 registered agents together | `Behavior.hasRequiredMemories` |
| E013 | Memory lifetime sweep · `liveMemories` | Sweep sorted starts and expiries to answer ordered population queries over half-open lifetimes | `Brain.forgetOutdatedMemories` |
| E014 | Cyclic schedule compilation · `dailySchedule` | Fill transition intervals once for direct tick lookup. Requires short, piecewise constant cyclic schedules | `Brain.updateActivityFromSchedule` |
| E015 | Weighted draws without replacement · `behaviorDraws` | A Fenwick tree resolves tickets and removes chosen weights. Requires a fresh valid ticket per draw without replacement | `ShufflingList.shuffle` |
| E016 | Shared visibility decisions · `firstVisible` | Memoize requested visibility checks across preference lists for one unchanged observer with identical rules | `NearestVisibleLivingEntities.findClosest` |
| E017 | Nearest per need · `nearestByNeed` | Visit only qualifying need bits and retain the first nearest per need. Up to 64 needs share one origin | `NearestVisibleLivingEntities.findAll` |
| E018 | Bounded threat ranking · `topThreats` | Keep a bounded heap for top integer scores, retaining encounter order on ties. Suited to small result limits | `TargetingConditions.test` |
| E019 | Integer view wedge · `inSightCone` | Test a closed 90-degree wedge by dot and cross products. Excludes zero offset and requires integer magnitudes at most one billion | `LookControl.setLookAt` |
| E020 | Sight history spans · `rememberSightings` | Extend positive observation runs by a fixed lifetime and union overlapping spans. Applicable to fixed-duration timelines | `Sensor.rememberPositives` |

#### Call signatures

~~~java
// E011
BitSet reserveGoals(long[] flags, long occupied);
// E012
long matchingMemories(long cohort, long[] present, int[] required, int[] forbidden);
// E013
int[] liveMemories(long[] starts, long[] expiries, long[] samples);
// E014
int[] dailySchedule(int period, int[] keys, int[] activities);
// E015
int[] behaviorDraws(int[] weights, long[] tickets);
// E016
int[] firstVisible(int identities, int[][] priority, IntPredicate visible);
// E017
int[] nearestByNeed(long[] qualified, long[] distanceSquared, int needs);
// E018
int[] topThreats(int[] scores, int limit);
// E019
BitSet inSightCone(int faceX, int faceZ, int[] dx, int[] dz);
// E020
BitSet rememberSightings(BitSet positives, int ticks, int hold);
~~~

### E021 – E030

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E021 | Immunity hit increments · `immunityDeltas` | Track start and peak to calculate hit increments in one pass. Integer simulation with fixed windows and incremental excess damage only | `LivingEntity.hurtServer` |
| E022 | Rolling combat peak · `strongestRecentHit` | A monotone queue tracks peak hits over a trailing interval. Requires ordered timestamps and keeps the earliest tie | `CombatTracker.recordDamage` |
| E023 | Projectile motion powers · `flightPreview` | Square an affine motion transform for long unobstructed flights with constant drag and impulse. Approximate visualization only | `AbstractArrow.tick` |
| E024 | Piercing hit sequence · `piercingOrder` | Filter previously pierced and duplicate IDs in contact order. Stop at the first caller-certified blocking contact | `AbstractArrow.hitTargetsOrDeflectSelf` |
| E025 | Effect dominance frontier · `effectFrontier` | Discard dominated effects in descending lifetime order. Requires one effect kind with simultaneous starts and no refresh | `MobEffectInstance.downgradeToHiddenEffect` |
| E026 | Wear threshold lookup · `breakEvents` | Search cumulative wear for each first break event. Items must share resolved wear with no repairs | `LivingEntity.handleEquipmentChanges` |
| E027 | Reverse survival threshold · `requiredHealth` | Propagate required health backward instead of simulating every start. Deltas are resolved and healing has a fixed cap | `LivingEntity.heal` |
| E028 | Planar intercept preview · `aimPreview` | Solve the quadratic for the earliest nonnegative intercept. Only for constant-speed, gravity-free visualization, never hit decisions | `Projectile.getMovementToShoot` |
| E029 | Cooldown planning table · `attackBudget` | Reuse smaller damage thresholds to minimize total action delay. Independent repeatable attacks with fixed damage and delay only | `Player.attack` |
| E030 | Projectile origin chains · `ultimateOwners` | Memoize shared ownership tails without recursion. Resolve a fixed ownership snapshot and report cycles as unknown | `Projectile.getEffectSource` |

#### Call signatures

~~~java
// E021
int[] immunityDeltas(long[] ticks, int[] hits, long period);
// E022
int[] strongestRecentHit(long[] ticks, int[] hits, long duration);
// E023
Motion flightPreview(double position, double velocity, double drag, double impulse, long ticks);
// E024
int[] piercingOrder(int[] contacts, BitSet previous, BitSet blockedAt, int limit);
// E025
int[] effectFrontier(int[] power, long[] ttl);
// E026
int[] breakEvents(int[] wear, int[] durability);
// E027
int requiredHealth(int[] deltas, int maxHealth);
// E028
double aimPreview(double x, double z, double vx, double vz, double speed);
// E029
long[] attackBudget(int[] damage, int[] delay, int maxHealth);
// E030
int[] ultimateOwners(int[] parent);
~~~

### E031 – E040

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E031 | Passenger subtree intervals · `passengerRanges` | Flatten a riding forest without recursion for contiguous descendant ranges. Reject cyclic mounts | `Entity.getIndirectPassengers` |
| E032 | Greedy XP denominations · `orbCounts` | Divide by descending denominations ending in one for greedy XP counts. Does not coalesce award events | `ExperienceOrb.getExperienceValue` |
| E033 | Orb candidate chains · `orbCandidateLinks` | Link candidates by XP and ID residue in encounter order. Recheck distance, liveness and events | `ExperienceOrb.scanForMerges` |
| E034 | Spawn energy cutoff · `passesSpawnPotential` | Preserve accumulation order and stop after the cap is exceeded. Requires positive squared distances and nonnegative charges | `PotentialCalculator.getPotentialEnergyChange` |
| E035 | Local cap projection · `localSpawnPlan` | Project single-category room once per distinct observer. Offline model with any observer below cap admitting the candidate | `LocalMobCapCalculator.canSpawn` |
| E036 | Spawn distance bands · `spawnBand` | Project observer spheres onto a scanline and subtract inner coverage. Integer nearest-distance checks only | `NaturalSpawner.isRightDistanceToPlayerAndSpawnPoint` |
| E037 | Breathing forecast · `airHorizon` | Skip constant-rate spans and locate the first negative air tick. Requires known rates and a fixed refill cap | `LivingEntity.decreaseAirSupply` |
| E038 | Pickup deadline planning · `pickupWindows` | Sweep unlock times with an expiry heap to schedule one item per opportunity. Planning only, earliest deadline first | `ItemEntity.playerTouch` |
| E039 | Breeding pair allocation · `crossFamilyPairs` | Offset contiguous family groups to build a maximum distinct-family pairing in linear time. Prefilter all other breeding conditions | `Animal.canMate` |
| E040 | Observer distance pruning · `closestObserver` | Search outward from a binary split, pruning by horizontal distance. Requires integer coordinates in one world and observers sorted by X | `Mob.checkDespawn` |

#### Call signatures

~~~java
// E031
MountOrder passengerRanges(int[] vehicle);
// E032
long[] orbCounts(long xp, int[] values);
// E033
int[] orbCandidateLinks(int[] values, int[] ids, int modulus);
// E034
boolean passesSpawnPotential(double[] charges, double[] squared, double cap);
// E035
BitSet localSpawnPlan(int[] room, int[][] players);
// E036
BitSet spawnBand(int size, int[] x, int[] dy, int[] dz, int minRadius, int maxRadius);
// E037
long airHorizon(int air, int maxAir, int[] rates, int[] lengths);
// E038
int[] pickupWindows(long[] unlock, long[] expires, long[] opportunities);
// E039
int[] crossFamilyPairs(int[] family);
// E040
int[] closestObserver(Point[] sorted, Point[] mobs);
~~~

### E041 – E050

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| E041 | Two-price trade sweep · `firstAffordable` | Sweep the first cost and query prefix minima by second cost. Match item types and components first. Original offer order breaks ties | `MerchantOffers.getRecipeFor` |
| E042 | Fixed-stock purchases · `stockPlan` | Buy in bulk in ascending price order to maximize units within budget. Requires interchangeable goods and fixed prices | `MerchantOffer.getUses` |
| E043 | Reputation decay jumps · `gossipAfterDays` | Compare against the last retained day before computing remaining values directly. Requires fixed daily decay without transfers | `GossipContainer.decay` |
| E044 | Sorted gossip transfer · `mergeRumors` | Merge sorted unique subject-topic keys and retain the larger value after a fixed loss. Incoming rumors must already be sampled | `GossipContainer.transferFrom` |
| E045 | Reachable bed assignment · `assignBeds` | Use augmenting paths for maximum distinct-bed assignment. Requires verified reachable beds. No POI claims are made | `VillagerMakeLove.takeVacantBed` |
| E046 | Meeting site radius · `meetingSite` | Precompute eight projection extrema to minimize the worst Manhattan distance. Does not account for traversal constraints | `Raid.moveRaidCenterToNearbyVillageSection` |
| E047 | Incremental raid health · `raidHealth` | Maintain a running total from absolute member updates. Fixed roster, integer health units and zero for departures | `Raid.getHealthOfLivingRaiders` |
| E048 | Wave strength partition · `wavePeak` | Binary search the feasible peak using greedy partitions. Ordered, nonnegative custom encounter plans only | `Raid.spawnGroup` |
| E049 | Streaming site sampling · `sampleSite` | Reservoir sample eligible records without collecting matches. One dedicated RNG draw per match and duplicates count separately | `PoiManager.getRandom` |
| E050 | Bounded food combinations · `foodTotals` | Binary-split the stock and shift a word of attainable food totals. Supports zero through 63 points without consuming items | `Villager.eatUntilFull` |

#### Call signatures

~~~java
// E041
int[] firstAffordable(int[] a, int[] b, int[] hasA, int[] hasB);
// E042
int[] stockPlan(int[] prices, int[] available, long budget);
// E043
int[] gossipAfterDays(int[] levels, int[] loss, int floor, long days);
// E044
Rumor[] mergeRumors(Rumor[] existing, Rumor[] incoming, int cost, int floor);
// E045
int[] assignBeds(int beds, int[][] choices);
// E046
int meetingSite(Point[] residents, Point[] choices);
// E047
long[] raidHealth(int[] initial, int[] member, int[] health);
// E048
long wavePeak(int[] strength, int waves);
// E049
int sampleSite(int[] candidates, IntPredicate usable, IntUnaryOperator nextInt);
// E050
long foodTotals(int[] value, int[] stock);
~~~

[Contents](#pg-toc) · [Read this page](wiki/en/entityops.md)

---

<a id="pg-worldops"></a>

## Chunks, terrain and lighting · 50

Read the [compute service contract](#pg-compute) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/WorldKernels.java` and tests in `verify/lab/WorldCheck.java`.

Browse · [Entities, paths and villages](#pg-entityops) · [Packets, NBT and interfaces](#pg-networkops) · [Inventories, redstone and collisions](#pg-machineops)

### W001 – W010

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W001 | Overlapping chunk demand · `requestCoverage` | Accumulate four corner deltas per request on a bounded dense grid. | `ChunkHolderManager.addTicketAndLoadWithRadius` |
| W002 | Ticket level propagation · `ticketLevels` | Two scans propagate minimum levels across an unobstructed eight-neighbor field. | `ChunkHolderManager.performTicketUpdates` |
| W003 | Neighborhood readiness · `completeCenters` | Slide per-column missing counts across square dependencies. Outside cells are absent. | `ChunkTaskScheduler.checkNeighbour` |
| W004 | Conflict-free job lanes · `stripeLanes` | Reuse the earliest ending lane for independent interval jobs on one row. | `ChunkTaskScheduler.scheduleChunkTask` |
| W005 | Rolling world snapshot · `moveWindow` | Copy overlapping rows and sample only new cells when old data remains valid. | `RegionizedPlayerChunkLoader.updatePlayer` |
| W006 | Minimum chunk leases · `leaseStarts` | Start a fixed lease at each first uncovered access time in a sorted trace. Plans only, never alters tickets. | `ChunkHolderManager.addTicketAtLevel` |
| W007 | Dependency invalidation · `dirtyDependents` | Visit each reachable item once through shared and cyclic dependency links. | `ChunkHolderManager.addChangedStatuses` |
| W008 | Generation critical path · `stageStarts` | Compute earliest starts through a DAG with known durations and unlimited workers. | `ChunkTaskScheduler.scheduleChunkLoad` |
| W009 | Bounded disk read fusion · `readExtents` | Merge sorted disjoint reads within both gap and length budgets. Returns a plan only. | `RegionFile.readFully` |
| W010 | Contiguous sector search · `freeSectorRun` | Skip occupied runs in a fixed file snapshot while reserving both header sectors. | `RegionBitmap.allocate` |

#### Call signatures

~~~java
// W001
int[] requestCoverage(int w, int h, Rect[] requests);
// W002
int[] ticketLevels(int w, int h, int[] initial);
// W003
BitSet completeCenters(int w, int h, boolean[] present, int radius);
// W004
int[] stripeLanes(int[] from, int[] to);
// W005
int[] moveWindow(int w, int h, int[] old, int dx, int dz, IntBinaryOperator readNew);
// W006
long[] leaseStarts(long[] accesses,long duration);
// W007
BitSet dirtyDependents(int[][] dependents, BitSet changed);
// W008
long[] stageStarts(int[][] dependents, long[] durations);
// W009
Span[] readExtents(Span[] ordered, int maxGap, int maxLength);
// W010
int freeSectorRun(BitSet used, int capacity, int length);
~~~

### W011 – W020

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W011 | Dead palette slots · `compactPalette` | Remap live slots in their original order in a detached palette. | `PalettedContainer.reencodeContents` |
| W012 | Discard superseded snapshot writes · `survivingEdits` | Walk silent edits backwards to keep the last write to each cell. Excludes eventful updates. | `PalettedContainer.setUnchecked` |
| W013 | Identical section sharing · `sectionRepresentatives` | Group section arrays by content hash and confirm exact equality before choosing a representative. | `SerializableChunkData.copyOf` |
| W014 | Layered column coding · `layerRuns` | Encode adjacent equal strata as end and value pairs for long uniform layers. | `NoiseBasedChunkGenerator.getBaseColumn` |
| W015 | Stable chunk ring order · `ringOrder` | Count offsets per bounded square ring and place requests stably without comparison sorting. | `ChunkPos.getChessboardDistance` |
| W016 | Region file batching · `groupRegions` | Group chunk indices by region into contiguous ranges with stable ordering and signed coordinates. | `MoonriseRegionFileIO.loadChunkData` |
| W017 | Optimal region file reuse · `minimumRegionOpens` | Evict the file needed farthest in the future to minimize cold-cache opens for a known trace of up to 262144 equal-cost requests. | `RegionFileStorage.getRegionFile` |
| W018 | Largest ready rectangle · `largestReadyArea` | A monotone skyline finds the largest fully ready rectangle in a static grid. | `ChunkGenerator.getWritableArea` |
| W019 | Aligned tile cover · `alignedCover` | Collapse complete sibling quadrants in a power-of-two selection into disjoint aligned tiles. | `ChunkPos.rangeClosed` |
| W020 | Chunk set intersection · `commonChunks` | Intersect signed ascending chunk lists using two cursors and suppress duplicate keys. | `ChunkHolderManager.getPluginChunkTickets` |

#### Call signatures

~~~java
// W011
Palette compactPalette(int[] ids, int[] slots);
// W012
int[] survivingEdits(int[] positions, int cells);
// W013
int[] sectionRepresentatives(int[][] sections);
// W014
int[] layerRuns(int[] values);
// W015
int[] ringOrder(int[] dx,int[] dz,int radius);
// W016
RegionGroups groupRegions(int[] cx,int[] cz);
// W017
int minimumRegionOpens(long[] requests,int capacity);
// W018
Rect largestReadyArea(int w,int h,boolean[] present);
// W019
Rect[] alignedCover(int side,boolean[] selected);
// W020
long[] commonChunks(long[] first, long[] second);
~~~

### W021 – W030

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W021 | Density cell expansion · `interpolateCell` | Share trilinear intermediates across planes and rows of a half-open cell. | `DensityFunctions.linearUpscale` |
| W022 | Density band lookup · `densityBands` | Locate the first strictly greater threshold in a nondecreasing density table. | `DensityFunctions.intervalSelect` |
| W023 | Monotone spline queries · `splineLine` | Advance one Hermite segment cursor for sorted in-domain queries. | `CubicSpline.sample` |
| W024 | Active octave sampling · `sampleOctaves` | Accumulate active layers only when zero weights disable pure octave samplers. | `NormalNoise.buildOctaves` |
| W025 | Foundation reference level · `foundationMedian` | Select the lower median of signed terrain heights by radix without sorting them. | `NoiseBasedChunkGenerator.getBaseColumn` |
| W026 | Ridge span maxima · `ridgeMaxima` | Combine block prefix and suffix maxima for all equal-width placement spans in linear time. | `NoiseChunk.findColumnMaxY` |
| W027 | Overhang surface masks · `exposedTops` | Shift packed column masks across word boundaries to locate exposed tops under a supplied upper boundary. | `ChunkAccess.findBlocks` |
| W028 | Separable terrain smoothing · `smoothHeights` | Separate an integer smoothing kernel into two passes with clamped edges and one final floor operation for maps. | `GaussianSampler.sample` |
| W029 | Biome distance field · `biomeDistances` | Build lower parabola envelopes for exact nearest-match squared distances on a sampled plane. | `BiomeSource.findBiomeHorizontal` |
| W030 | Biome tile reduction · `tileBiomes` | Reuse generation-stamped counters across aligned map tiles and select the lowest biome ID on ties. | `ChunkAccess.collectBiomesInPalette` |

#### Call signatures

~~~java
// W021
double[] interpolateCell(int w,int h,int depth,double[] corners);
// W022
int[] densityBands(double[] values,double[] thresholds);
// W023
double[] splineLine(double[] knots,double[] values,double[] slopes,double[] xs);
// W024
double[] sampleOctaves(int cells,double[] weights,Octave sampler);
// W025
int foundationMedian(int[] heights);
// W026
int[] ridgeMaxima(int[] heights,int width);
// W027
long[] exposedTops(long[] solid,boolean solidAbove);
// W028
int[] smoothHeights(int w,int h,int[] heights);
// W029
long[] biomeDistances(int w,int h,boolean[] matches);
// W030
int[] tileBiomes(int w,int h,int[] ids,int types,int tile);
~~~

### W031 – W040

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W031 | Sparse structure candidate scan · `structureCandidates` | Evaluate one deterministic candidate per overlapping placement region, up to 262144 regions. | `RandomSpreadStructurePlacement.getPotentialStructureChunk` |
| W032 | Jigsaw connector index · `connectorCandidates` | Index names and opposite facings for up to 65536 entries per side and 1048576 matches. Still check joint types and rotations. | `JigsawBlock.canAttach` |
| W033 | Batched template orientation · `orientTemplate` | Compile reflection and quarter turns into one affine map per coordinate batch, excluding block state changes. | `StructureTemplate.transform` |
| W034 | Ellipsoid row rasterization · `carveMask` | Set exact row spans of an integer ellipsoid with radii from 1 to 512 in a detached mask. | `WorldCarver.carveEllipsoid` |
| W035 | Vein sphere pruning · `visibleVeinSpheres` | Process integer vein spheres by descending radius and reject impossible containment per axis. Keep tangencies. | `OreFeature.doPlace` |
| W036 | Room shell construction · `roomShell` | Fill whole boundary or interior runs of a detached room template. Never replaces eventful placement. | `StructurePiece.generateBox` |
| W037 | Local support accumulation · `structureInfluence` | Clip compact odd square kernels to the destination and add rows in center order. | `Beardifier.sampleVolume` |
| W038 | Template symmetry reduction · `footprintSymmetries` | Identify distinct rotations and reflections of binary footprints up to eight by eight. Excludes block orientations. | `StructureTemplate.calculateRelativePosition` |
| W039 | Template elevation constraints · `fittingOffsets` | Intersect anchor bounds in offset space instead of trying every vertical placement. Translation only. | `JigsawPlacement.isStartTooCloseToWorldHeightLimits` |
| W040 | Bounded terrain seam blend · `seamLine` | Slide both ends of a sorted seam and blend only in-range samples by inverse squared distance. | `Blender.blendOffsetAndFactor` |

#### Call signatures

~~~java
// W031
Cell[] structureCandidates(Rect area,int spacing,CellOffset source);
// W032
int[][] connectorCandidates(int[] targets,int[] facing,int[] names,int[] incoming);
// W033
int[] orientTemplate(int[] xz, int px,int pz,int turns,boolean mirrorX);
// W034
BitSet carveMask(int w,int h,int depth,int cx,int cz,int cy,int rx,int rz,int ry);
// W035
BitSet visibleVeinSpheres(Sphere[] balls);
// W036
int[] roomShell(int w,int h,int depth,int border,int inside);
// W037
double[] structureInfluence(int w,int h,Cell[] centers,int side,double[] kernel);
// W038
int footprintSymmetries(int side,long occupied);
// W039
Optional<HeightRange> fittingOffsets(int[] localY,int[] lower,int[] upper);
// W040
double[] seamLine(int length,int[] positions,double[] heights,int radius,double fallback);
~~~

### W041 – W050

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| W041 | Map horizon sweep · `sunlightMask` | Sweep the upper horizon at a rational sun angle instead of tracing every ray. Axis-aligned map rendering only. | `StarLightInterface.getSkyLightValue` |
| W042 | Direct sky attenuation · `skyColumns` | Stop each descending column at zero light, before lateral spreading in preview data. | `SkyStarLightEngine.tryPropagateSkylight` |
| W043 | Packed brightness merge · `brightness` | Merge two packed light samples per byte after sky darkening without unpacking entire planes. | `StarLightInterface.getRawBrightness` |
| W044 | Light edge candidates · `lightSeams` | Compare touching faces and directional losses to identify potential increases. Decreases and shape checks remain separate. | `StarLightEngine.checkChunkEdge` |
| W045 | Sparse light delta scan · `changedLights` | Skip identical byte ranges with array mismatch searches, then identify changed nibbles precisely. | `SWMRNibbleArray.updateVisible` |
| W046 | Storm exposure queries · `stormExposure` | Merge overlapping weather intervals and answer repeated exposure queries using cumulative duration. | `ServerLevel.prepareWeather` |
| W047 | Precipitation exposure map · `uncoveredSamples` | Reuse the highest roof threshold for repeated tests in static 64-layer column masks. | `ServerLevel.tickPrecipitation` |
| W048 | Periodic environment integration · `periodicTicks` | Combine full periods and wrapped tails for deterministic environment previews, excluding random weather. | `ServerLevel.tickTime` |
| W049 | Snow history composition · `snowHistory` | Compose uniform snow and melt deltas into one saturated shift for many preview columns. | `SnowAndFreezeFeature.place` |
| W050 | Map path clipping · `borderPaths` | Clip path segments in parameter space for map rendering with a closed border. Excludes movement decisions. | `WorldBorder.isWithinBounds` |

#### Call signatures

~~~java
// W041
BitSet sunlightMask(int w,int h,int[] heights,int rise,int run);
// W042
byte[] skyColumns(int columns,int depth,byte[] absorption);
// W043
byte[] brightness(byte[] blocks,byte[] sky,int dark);
// W044
BitSet lightSeams(byte[] first,byte[] second,byte[] enterFirst,byte[] enterSecond);
// W045
BitSet changedLights(byte[] before,byte[] after);
// W046
long[] stormExposure(Span[] events,Span[] queries);
// W047
BitSet uncoveredSamples(long[] opaque,int[] columns,int[] y);
// W048
long[] periodicTicks(boolean[] pattern,long[] begins,long[] lengths);
// W049
int[] snowHistory(int[] initial,int[] changes,int maximum);
// W050
Segment[] borderPaths(Segment[] paths,double minX,double minZ,double maxX,double maxZ);
~~~

[Contents](#pg-toc) · [Read this page](wiki/en/worldops.md)

---

<a id="pg-networkops"></a>

## Packets, NBT and interfaces · 50

Read the [compute service contract](#pg-compute) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/NetworkKernels.java` and tests in `verify/lab/NetworkCheck.java`.

Browse · [Entities, paths and villages](#pg-entityops) · [Chunks, terrain and lighting](#pg-worldops) · [Inventories, redstone and collisions](#pg-machineops)

### N001 – N010

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N001 | Short VarInt read · `readVarInt` | Decode one or two bytes inline and return value with cursor. Reject truncated or oversized input | `VarInt.read` |
| N002 | Incremental frame slicing · `scanFrames` | Emit complete nonempty ranges under the length limit and retain an incomplete tail | `Varint21FrameDecoder.decode` |
| N003 | UTF-8 size preflight · `utf8Length` | Count standard UTF-8 bytes without encoding a copy, using JDK replacement for lone surrogates | `Utf8String.write` |
| N004 | In-place frame prefix · `prependFrame` | Place the length in three reserved bytes before the body without moving its payload | `Varint21LengthFieldPrepender.encode` |
| N005 | Segmented zlib output · `deflateSlices` | Stream slices of one payload through a dedicated compressor with bounded scratch storage | `CompressionEncoder.encode` |
| N006 | Sorted watcher changes · `watcherDelta` | Merge two strictly increasing watcher ID sets and emit exits and entries without temporary sets | `ServerEntity.sendPairingData` |
| N007 | Sparse metadata enumeration · `dirtyMetadata` | Visit only set metadata bits in wire order without clearing the 255-field snapshot | `SynchedEntityData.packDirty` |
| N008 | Light payload classification · `lightMasks` | Classify up to 64 expanded layers into absent, dark and payload masks using bulk comparison | `ClientboundLightUpdatePacketData.prepareSectionData` |
| N009 | Packed section window · `sectionWindow` | Compare widened local coordinates in three isolated lanes and retain duplicate order. Query plugin snapshots only, never suppress server updates | `ClientboundSectionBlocksUpdatePacket.runUpdates` |
| N010 | Packed UUID payload · `writeUuids` | Write UUIDs in big-endian order at unaligned offsets without per-ID views. Caller provides the count | `FriendlyByteBuf.writeUUID` |

#### Call signatures

~~~java
// N001
long readVarInt(byte[] data, int at, int limit) throws EOFException;
// N002
int scanFrames(byte[] src, int begin, int end, int maxPayload, Slice sink);
// N003
long utf8Length(String text);
// N004
int prependFrame(byte[] output, int body, int length);
// N005
void deflateSlices(ByteBuffer[] slices, Deflater deflater, byte[] scratch, OutputStream out) throws IOException;
// N006
void watcherDelta(int[] oldIds, int[] newIds, IntConsumer removed, IntConsumer added);
// N007
int dirtyMetadata(long[] words, IntConsumer field);
// N008
LightMasks lightMasks(byte[][] layers, long requested);
// N009
int sectionWindow(short[] local, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int[] indices);
// N010
int writeUuids(UUID[] values, byte[] dst, int offset);
~~~

### N011 – N020

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N011 | Expanded light packing · `packLight` | Pack eight values per wide write for exactly 4096 valid light samples in storage order | `DataLayer.getData` |
| N012 | Map damage bounds · `mapDamage` | Bound changed pixels by row mismatch and a shrinking reverse search on 128-square snapshots | `MapItemSavedData.setColorsDirty` |
| N013 | Fixed-point motion base · `movementBase` | Reuse a quantized base and pack three deltas, signaling absolute movement outside short range | `VecDeltaCodec.tryEncode` |
| N014 | Radius audience lookup · `nearbyReceivers` | Binary-search an X-sorted world snapshot before strict sphere tests. Apply viewer policy separately | `PlayerList.broadcast` |
| N015 | Gathering-write plan · `gatherRanges` | Plan consecutive writes under byte and vector targets without crossing flush barriers or splitting payloads | `Connection.flushQueue` |
| N016 | Versioned slot diff · `slotChanges` | Skip stable version ranges and verify changed slots only. Requires exact revision stamps, never hashes | `AbstractContainerMenu.broadcastChanges` |
| N017 | Per-context broadcast reuse · `broadcastVariants` | Encode an immutable payload once per full approved context in a broadcast. Never share personal bytes | `ServerBossEvent.broadcast` |
| N018 | Text filter spans · `maskRuns` | Fill consecutive filtered UTF-16 ranges in bulk. Full message suppression remains separate | `FilterMask.apply` |
| N019 | Direct section layout · `encodeSections` | Compute bounded offsets and encode sections directly into one array. Reject mismatched end positions | `ClientboundLevelChunkPacketData.calculateChunkSize` |
| N020 | Authorized audience union · `uniqueAudience` | Union authorized dense-ID groups in encounter order using caller scratch space. Never combine distinct events | `PlayerList.broadcastAll` |

#### Call signatures

~~~java
// N011
void packLight(byte[] source, byte[] payload, int offset);
// N012
Rectangle mapDamage(byte[] before, byte[] after);
// N013
MovementBase movementBase(double x, double y, double z);
// N014
void nearbyReceivers(double[] xs, double[] ys, double[] zs, double x, double y, double z, double radius, IntConsumer emit);
// N015
void gatherRanges(int[] sizes, BitSet barriers, int bytes, int vectors, Slice emit);
// N016
<T> int slotChanges(long[] previous, long[] current, IntFunction<T> oldValue, IntFunction<T> newValue, BiPredicate<T,T> equivalent, IntConsumer changed);
// N017
<T> void broadcastVariants(int[] variantByViewer, int variants, IntFunction<T> encode, BiConsumer<Integer,T> send);
// N018
String maskRuns(String text, BitSet filter);
// N019
byte[] encodeSections(int count, IntUnaryOperator size, int maxBytes, SectionWriter writer);
// N020
int uniqueAudience(int[][] groups, int[] dst, BitSet marked);
~~~

### N021 – N030

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N021 | Modified UTF tag writer · `writeModifiedUtf` | Preflight the 65535-byte bound and write modified UTF directly, preserving NUL and surrogate units | `StringTag.write` |
| N022 | Bounded NBT payload skipping · `skipTagPayload` | Skip fixed-width lists and arrays in validated snapshots with a depth cap. Keep original quota checks | `TagType.skip` |
| N023 | NBT integer windows · `intArraySlice` | Validate declared extent and decode a contiguous big-endian slice without allocating the full array | `IntArrayTag.getAsIntArray` |
| N024 | Unordered scalar requirements · `matchScalars` | Track missing scalar requirements with duplicate witnesses allowed. Excludes nested tags | `NbtUtils.compareNbt` |
| N025 | Compiled direct selectors · `directTagPath` | Compile keys and signed indices without intermediate match lists. Leave predicates to the full evaluator | `NbtPathArgument.parse` |
| N026 | Persistent compound merge · `mergeTags` | Copy changed branches of immutable acyclic compounds and replace lists as a unit | `CompoundTag.merge` |
| N027 | Typed list specialization · `collectTagList` | Select the exact primitive destination before filling homogeneous values. Mixed inputs preserve order | `NbtOps.createList` |
| N028 | Path key spans · `unquotedKeyEnd` | Return the exclusive end of an unquoted path key without allocating a substring or cursor | `NbtPathArgument.readUnquotedName` |
| N029 | Compressed tag membership index · `invertTags` | Invert deduplicated membership rows into contiguous tag ranges by holder ID. Rebuild on reload | `MappedRegistry.refreshTagsInHolders` |
| N030 | Sparse registry pages · `registryPages` | Allocate 256-entry pages only where sparse nonnegative IDs exist. Scope to a single registry epoch | `IdMapper.byId` |

#### Call signatures

~~~java
// N021
int writeModifiedUtf(String value, byte[] dst, int at) throws UTFDataFormatException;
// N022
int skipTagPayload(byte[] src, int start, int limit, int type, int depthBudget) throws IOException;
// N023
void intArraySlice(byte[] src, int lengthOffset, int first, int count, int[] dst, int out);
// N024
<T> boolean matchScalars(List<T> pattern, List<T> actual);
// N025
Function<Object,Object> directTagPath(Object... steps);
// N026
Map<String,Object> mergeTags(Map<String,Object> base, Map<String,Object> overlay);
// N027
Object collectTagList(Object[] values);
// N028
int unquotedKeyEnd(String input, int from);
// N029
TagRows invertTags(int holders, int[][] membership);
// N030
<T> IntFunction<T> registryPages(int[] ids, T[] values);
~~~

### N031 – N040

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N031 | Flattened component lookup · `componentView` | Flatten a dense prototype and unique overrides once for repeated immutable lookups. Null removes a component | `PatchedDataComponentMap.get` |
| N032 | Stable component partition · `patchOrder` | Use the presence count to partition source indices in one pass, preserving addition and removal order | `DataComponentPatch.split` |
| N033 | Known pack selection · `registryPayloads` | Skip payload encoding only for exact peer-confirmed pack identities while retaining every registry position | `RegistrySynchronization.packRegistry` |
| N034 | Identifier syntax scan · `identifierBoundary` | Validate namespace and path characters while locating the colon without substring allocation | `Identifier.tryBySeparator` |
| N035 | Registry holder intervals · `holderRuns` | Compress sorted unique holder IDs to closed runs and binary-search membership for long contiguous spans | `HolderSet.contains` |
| N036 | Command wire numbering · `commandOrder` | Build bidirectional BFS numbering for a pre-authorized dense graph with children before redirects | `ClientboundCommandsPacket.enumerateNodes` |
| N037 | Linear dependency validation · `acyclicLinks` | Use indegrees and reusable queues for linear cycle detection. Check child and redirect relations separately | `ClientboundCommandsPacket.validateEntries` |
| N038 | Literal suggestion bounds · `literalRange` | Binary-search an exact case-sensitive prefix range in naturally sorted authorized literals | `SuggestionBox.fillUsableCommands` |
| N039 | Incremental scoreboard ranks · `scoreRanks` | Update competition ranks with a Fenwick tree over a declared score domain. Rebuild on domain changes | `Scoreboard.listPlayerScores` |
| N040 | Initial roster grouping · `teamRosters` | Group an initial player-to-team snapshot by first team appearance. Do not combine live team events | `ServerScoreboard.addPlayersToTeam` |

#### Call signatures

~~~java
// N031
<T> IntFunction<T> componentView(T[] prototype, int[] ids, T[] overrides);
// N032
int patchOrder(BitSet present, int count, int[] index);
// N033
<P,T> List<Optional<T>> registryPayloads(List<P> origins, Set<P> confirmed, IntFunction<T> encode);
// N034
int identifierBoundary(String text);
// N035
IntPredicate holderRuns(int[] ids);
// N036
int commandOrder(int[][] links, int root, int[] byNode, int[] byWire);
// N037
boolean acyclicLinks(int[][] edges, int[] degree, int[] queue);
// N038
long literalRange(String[] sorted, String prefix);
// N039
ScoreRanks scoreRanks(int[] possibleScores, int[] playerScores);
// N040
void teamRosters(int[] teamByPlayer, BiConsumer<Integer,List<Integer>> emit);
~~~

### N041 – N050

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| N041 | Stable recipe display rows · `stableRecipeRows` | Find the longest increasing sequence of previous positions to retain the most ordered rows. Unique immutable display IDs in plugin views only | `RecipeManager.listDisplaysForRecipe` |
| N042 | Recipe display expansion · `recipeDisplays` | Enumerate known recipes over feature-filtered display rows, reading highlights once per recipe | `ServerRecipeBook.sendInitialRecipeBook` |
| N043 | Compiled advancement requirements · `advancementTest` | Compile up to 64 criteria into bit-parallel AND-of-OR tests, retaining empty-group failure | `AdvancementRequirements.test` |
| N044 | Shared advancement ancestry · `dirtyAncestors` | Stop climbing parent-first trees at the first marked ancestor. Visibility is evaluated separately | `PlayerAdvancements.markForVisibilityUpdate` |
| N045 | Resolved text spans · `styleRuns` | Group contiguous literal spans by fully resolved style including click and hover attributes | `FormattedText.composite` |
| N046 | Reverse code point window · `suffixStart` | Read just the requested trailing code points and return a UTF-16 index. Not a grapheme or formatting parser | `StringDecomposer.iterateBackwards` |
| N047 | Compiled translation placeholders · `translation` | Compile positional, sequential and escaped percent tokens for plain strings. Other formats require full rendering | `TranslatableContents.decomposeTemplate` |
| N048 | Distinct macro bindings · `macroArguments` | Resolve each distinct name once from a pure snapshot and restore placeholder order without executing commands | `MacroFunction.lookupValues` |
| N049 | Bounded JSON string sizing · `jsonLiteralFits` | Stop on exceeding a JSON literal budget with short escapes and no HTML escaping. Keep full book validation | `WrittenBookContent.isPageTooLarge` |
| N050 | Budgeted text traversal · `boundedText` | Walk a parent-first plain text tree with explicit scratch stacks and stop at a UTF-16 budget. No style evaluation | `Component.getString` |

#### Call signatures

~~~java
// N041
int[] stableRecipeRows(int[] previous, int[] desired);
// N042
void recipeDisplays(int[][] byRecipe, BitSet known, BitSet highlights, DisplaySink emit);
// N043
LongPredicate advancementTest(int[][] anyOf);
// N044
BitSet dirtyAncestors(int[] parents, int[] changed);
// N045
void styleRuns(int[] resolvedStyles, Slice consume);
// N046
int suffixStart(String text, int maxCodePoints);
// N047
Function<String[],String> translation(String template);
// N048
Function<Function<String,String>,String[]> macroArguments(String[] placeholders);
// N049
boolean jsonLiteralFits(String text, int bytes);
// N050
String boundedText(String[] text, int[][] children, int root, int maxChars, int[] path, int[] cursor);
~~~

[Contents](#pg-toc) · [Read this page](wiki/en/networkops.md)

---

<a id="pg-machineops"></a>

## Inventories, redstone and collisions · 50

Read the [compute service contract](#pg-compute) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched.

Implementation and bounds in `src/main/java/io/pulseguard/lab/MechanicsKernels.java` and tests in `verify/lab/MechanicsCheck.java`.

Browse · [Entities, paths and villages](#pg-entityops) · [Chunks, terrain and lighting](#pg-worldops) · [Packets, NBT and interfaces](#pg-networkops)

### M001 – M010

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M001 | Hopper slot pairing · `firstTransfer` | Intersect permitted receiver masks in source order. Up to 64 slots per side. | `HopperBlockEntity.hopperPush` |
| M002 | Stack insertion plan · `planInsertion` | Fill partial stacks then empty slots in two scans. Supply exact component identities and capacity. | `AbstractContainerMenu.moveItemStackTo` |
| M003 | Bulk withdrawal · `bulkWithdrawal` | Resolve an entire demand vector in one pass. Return no plan if stock is short. | `Inventory.removeItem` |
| M004 | Comparator suffix repair · `repairFullness` | Reuse the exact float prefix before the earliest changed slot. Preserve addition order. | `AbstractContainerMenu.getRedstoneSignalFromContainer` |
| M005 | Failed transfer reuse · `feasibilityRuns` | Reuse only consecutive failed pure feasibility checks. Revisions cover both inventories, rules and side. Never skip events. | `HopperBlockEntity.tryMoveItems` |
| M006 | Drag allocation · `dragShares` | Iterate selected slots only. Cap each equal share independently and return sparse deltas. | `AbstractContainerMenu.clicked` |
| M007 | Crafter tiers · `crafterSlots` | Intersect fill tiers with admission bits for batches of minimum-slot requests. | `CrafterBlockEntity.smallerStackExist` |
| M008 | Ingredient rejection · `recipeCandidates` | Discard recipes requiring absent tags through an inverted index. Confirm survivors separately. | `RecipeManager.getRecipeFor` |
| M009 | Pattern orientation · `shapedMatch` | Crop occupied bounds and test both orientations in one pass. Up to 64 ingredient IDs. | `ShapedRecipe.matches` |
| M010 | Flexible craft count · `craftLimit` | Evaluate Hall constraints on up to 12 slots for interchangeable inputs across crafts. | `StackedItemContents.getBiggestCraftableStack` |

#### Call signatures

~~~java
// M001
int firstTransfer(int[] kinds, long sources, long open, long[] accept);
// M002
Insertion planInsertion(int[] ids, int[] space, int kind, int amount);
// M003
int[] bulkWithdrawal(int[] ids, int[] amounts, int[] demand);
// M004
float[] repairFullness(float[] prefixes, int start, int[] counts, int[] capacities);
// M005
boolean[] feasibilityRuns(long[] revisions, IntPredicate allowed);
// M006
int[] dragShares(long selected, int[] room, int carried);
// M007
int[] crafterSlots(long[] tiers, long[] acceptable);
// M008
long[] recipeCandidates(long[] active, long[][] needs, BitSet present);
// M009
boolean shapedMatch(int[] cells, int width, long[] pattern, int columns, boolean mirror);
// M010
int craftLimit(long[] choices, int[] counts, int cap);
~~~

### M011 – M020

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M011 | Furnace horizon · `smeltWindow` | Advance fixed-recipe projections to the next fuel, input or output boundary. Supply usable burn steps, not raw lit ticks. | `AbstractFurnaceBlockEntity.serverTick` |
| M012 | Fuel selection · `fuelCost` | Split fuel counts into binary bundles for minimum overshoot in a bounded subset sum. | `AbstractFurnaceBlockEntity.getBurnDuration` |
| M013 | Potion composition · `brewBatch` | Compose a fixed brewing chain once per distinct starting potion. | `BrewingStandBlockEntity.doBrew` |
| M014 | Stonecutter grouping · `stonecutOrder` | Group dense input IDs by stable counting distribution without comparison sorting. | `RecipeManager.stonecutterRecipes` |
| M015 | Craft dependencies · `materialCost` | Aggregate shared recipe dependencies in reverse topological order for acyclic unit yields. | `StackedItemContents.canCraft` |
| M016 | Steady wire strength · `dustLevels` | Propagate from high to low using strength buckets on a fixed graph. Steady state only. | `RedstoneWireEvaluator.getIncomingWireSignal` |
| M017 | Feedback groups · `feedbackGroups` | Locate strongly connected feedback circuits in two iterative passes on directed edges. | `CollectingNeighborUpdater.runUpdates` |
| M018 | Pulse envelope · `unionPulses` | Merge high intervals sorted by start without materializing a per-tick array. | `RepeaterBlock.getDelay` |
| M019 | Torch window · `burnoutIndex` | Count toggles in an inclusive sliding window per torch. Report the earliest threshold hit. | `RedstoneTorchBlock.isToggledTooFrequently` |
| M020 | Piston displacement order · `reorderPush` | Copy three ranges once to reorder a push chain after collision. | `PistonStructureResolver.reorderListAtCollision` |

#### Call signatures

~~~java
// M011
Smelt smeltWindow(int duration, int progress, int usableBurnSteps, int inputs, int room, int ticks);
// M012
int fuelCost(int[] values, int[] counts, int demand);
// M013
int[] brewBatch(int[] bottles, int[][] transforms);
// M014
int[] stonecutOrder(int[] input, int kinds);
// M015
long[] materialCost(int[] goals, int[][] components, int[][] quantities);
// M016
int[] dustLevels(int[][] out, int[] sources);
// M017
int[] feedbackGroups(int[][] forward);
// M018
long[] unionPulses(long[] starts, long[] ends);
// M019
int burnoutIndex(long[] ticks, int[] torches, long window, int threshold);
// M020
int[] reorderPush(int[] order, int pivot, int tail);
~~~

### M021 – M030

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M021 | Sticky closure · `stickyClosure` | Expand at most 64 prefiltered attachment nodes in bit frontiers. Reject blocked or oversized pushes. | `PistonStructureResolver.addBranchingBlocks` |
| M022 | Tick stream merge · `mergeTicks` | Merge presorted sub-tick streams with a heap of heads and stable source ties. | `LevelTicks.collectTicks` |
| M023 | Comparator transfer · `comparatorTable` | Compile all signal inputs starting at the last locked node. Static transfer only. | `ComparatorBlock.calculateOutputSignal` |
| M024 | Other-source maximum · `otherPower` | Use the two largest strengths to answer every self-exclusion query in linear time. | `SignalGetter.getBestNeighborSignal` |
| M025 | Sensor planning · `sensorCapacity` | Find optimal ideal sensor intake with cooldown successors and suffix DP. Planning only. | `SculkSensorBlock.activate` |
| M026 | Beacon foundations · `beaconCenters` | Intersect shifted foundation rows for all beacon candidates on up to four complete layers. | `BeaconBlockEntity.updateBase` |
| M027 | Tripwire links · `linkedHooks` | Find the next hook by set bit and validate the entire span in a 64-cell row. | `TripWireHookBlock.calculateState` |
| M028 | Earliest update per position · `earliestUpdates` | Reduce coalescible requests by due time, priority and original order per position. | `LevelChunkTicks.schedule` |
| M029 | Rail circuit · `railCircuit` | Use two cursors for cycle entry and length on a deterministic track in constant extra space. | `RailState.connectTo` |
| M030 | Plate inverse thresholds · `plateThresholds` | Invert integer ceilings into minimum counts for all analog levels in an integer model. | `WeightedPressurePlateBlock.getSignalStrength` |

#### Call signatures

~~~java
// M021
long stickyClosure(long initial, long[] attached, long blocked, int limit);
// M022
int[] mergeTicks(long[][] streams);
// M023
int[] comparatorTable(int[] sides, boolean[] subtract, int[] locked);
// M024
int[] otherPower(int[] strengths);
// M025
long sensorCapacity(long[] ticks, int[] power, int cooldown);
// M026
long[] beaconCenters(long[][] levels, int width);
// M027
long linkedHooks(long hooks, long string, int distance);
// M028
int[] earliestUpdates(long[] position, long[] due, int[] priority);
// M029
int[] railCircuit(int[] successor, int start);
// M030
int[] plateThresholds(int capacity);
~~~

### M031 – M040

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M031 | Collision pairs · `boxPairs` | Sweep sorted integer extents and stop testing disjoint half-open boxes. | `CollisionUtil.getCollisions` |
| M032 | Layer meshing · `meshLayer` | Extend bit runs into disjoint solid plates on a full-cell layer. | `DiscreteVoxelShape.forAllBoxes` |
| M033 | Face coverage · `uncoveredSpan` | Compute uncovered width from two sorted interval sets without rasterization. | `Shapes.mergedFaceOccludes` |
| M034 | Cell ray · `voxelRay` | Trace a center ray with integer boundary comparisons. Corner-only side hits are excluded. | `BlockGetter.traverseBlocks` |
| M035 | Lane clipping · `clipLanes` | Binary search prefiltered blocking planes for multiple positive motions. | `Shapes.collide` |
| M036 | Box contact · `contactTime` | Intersect axis time intervals with early disjoint rejection. Contact counts as a hit. | `AABB.collidedAlongVector` |
| M037 | Clearance steps · `stepHeight` | Jump above excluded intervals in floor order to find a feasible step. | `Entity.collectCandidateStepUpHeights` |
| M038 | Cuboid difference · `subtractBox` | Partition integer cuboid difference into at most six disjoint pieces. | `Shapes.join` |
| M039 | Projected area · `shadowArea` | Sweep box boundaries on compressed coordinates for exact horizontal union area. | `VoxelShape.toAabbs` |
| M040 | Landing slabs · `landings` | Mask each capped column and use its highest solid bit for full-cube landings. | `VoxelShape.max` |

#### Call signatures

~~~java
// M031
void boxPairs(Box[] boxes, LongConsumer pair);
// M032
List<Box> meshLayer(long[] solid);
// M033
long uncoveredSpan(int[] a, int[] b, int width);
// M034
int voxelRay(boolean[] solid, int width, int from, int to);
// M035
int[] clipLanes(int[] planes, int[] origins, int limit);
// M036
double contactTime(Box moving, Box obstacle, int dx, int dy, int dz);
// M037
int stepHeight(int[] ceilings, int[] floors, int height, int maxStep);
// M038
List<Box> subtractBox(Box a, Box cut);
// M039
long shadowArea(Box[] boxes);
// M040
int[] landings(long[] columns, int[] limits);
~~~

### M041 – M050

| ID | Operation and method | Work avoided and conditions | Related method |
|---|---|---|---|
| M041 | Drop distance · `slopeDistance` | Reverse a fixed passability graph from all drains to share shortest slope distances. | `FlowingFluid.getSlopeDistance` |
| M042 | Fluid sources · `sourcePairs` | Combine cardinal source masks and supplied support rules for two-neighbor eligibility. | `FlowingFluid.sourceNeighborCount` |
| M043 | Spill elevation · `spillLevels` | Priority flood from an open perimeter for minimum escape elevations on a static grid. | `FlowingFluid.getSpread` |
| M044 | Sponge footprint · `spongeReach` | Expand masked waves within one 64-cell plane for a candidate-only sponge footprint. | `SpongeBlock.removeWaterBreadthFirstSearch` |
| M045 | Flow gradient · `flowGradients` | Compute each shared height difference once for both endpoints of an integer flow field. | `FlowingFluid.getFlow` |
| M046 | Farmland hydration · `irrigated` | Expand sparse water into horizontal intervals and union neighboring bit rows on merged water layers. | `FarmlandBlock.randomTick` |
| M047 | Dripstone runs · `dripLengths` | Skip consecutive spike runs from tips for the longest valid segment per 64-layer column. | `PointedDripstoneBlock.findStalactiteTipAboveCauldron` |
| M048 | Support ordering · `detachOrder` | Produce child-first removal order from remaining child counts. Reject support cycles. | `SupportType.isSupporting` |
| M049 | Crop crowding · `crowdedCrops` | Shift crop rows to identify diagonal and dual-axis crowding without random draws. | `CropBlock.getGrowthSpeed` |
| M050 | Sorter availability · `pipelineReady` | Advance each stage by arrival events instead of idle ticks in a one-way virtual sorter. | `HopperBlockEntity.applyCooldown` |

#### Call signatures

~~~java
// M041
int[] slopeDistance(int[][] upstream, int[] drains, int max);
// M042
long[] sourcePairs(long[] sources, long[] eligible);
// M043
int[] spillLevels(int[] bed, int width);
// M044
long spongeReach(long wet, int width, int height, int origin, int depth);
// M045
long[] flowGradients(int[] surface, int width);
// M046
boolean[] irrigated(boolean[] water, int width, int r);
// M047
int[] dripLengths(long[] tips, long[] spikes);
// M048
int[] detachOrder(int[] support);
// M049
long[] crowdedCrops(long[] crop);
// M050
long[] pipelineReady(long[] arrivals, int[] periods, long[] firstOpen);
~~~

[Contents](#pg-toc) · [Read this page](wiki/en/machineops.md)

---

<a id="pg-directions"></a>

## 51 server optimizations introduced in 7.0

Counted by distinct work avoided. Existing 6.0 features, monitoring, rate limits, switches and repeated applications of a technique are excluded. Five run in the plugin. Another 46 use [Core](#pg-core). Offline P04 and eight conditional Core changes appear separately at the end, keeping their original identifiers for traceability.

| Checked builds | Plugin | Core | Total | Difference |
|---|---|---|---|---|
| A–D · 1.21.11 – 26.2 | 5 | 45 | 50 | W12 unavailable |
| E–H · 26.3 – 26.4.1 | 5 | 46 | 51 | W12 included |

The totals describe available techniques. Actual use depends on gameplay, configuration, class loading and exclusions. P01 requires drop processing, P02 regional pregeneration, P03 shared reads, P05 a decoration command and P06 player view management. See the [build matrix](#pg-compatibility) and [measurements](#pg-performance).

### Entities, paths, collisions and hoppers · 13

[How it works and how to roll back](#pg-mob7) · `mob`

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

[How it works and how to roll back](#pg-world7) · `world`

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

[How it works and how to roll back](#pg-network7) · `network`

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

[How it works and how to roll back](#pg-foundation7) · `foundation`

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
| W03, W04 | [Sky sources](#pg-world7) bulk fill and maximum | `ChunkAccess.initializeLightSources` immediately returns at both endpoints. This does not establish an improvement to the live lighting engine |
| W06 | [Palette counting](#pg-world7) | No caller on older builds. The newer biome path differs from ordinary section recounting |
| N01, N02 | [View differences and rectangles](#pg-network7) | No caller found for N01. On F–H, only a same-name internal reference was found for N02. No packet reduction for player movement is established |
| F07 | [Multiline text](#pg-foundation7) | No standard server caller found |
| F09 | [Dynamic list clearing](#pg-foundation7) | Requires a specific dynamic list. Common chests have fixed slots. Routine clearing of a qualifying list is unconfirmed |
| F15 | [Entity type buckets](#pg-foundation7) | The legacy manager differs from the Paper entity index. Routine use during entity changes is unconfirmed |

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
| [Entity AI](#pg-brainpaths) | Order drops by distance and encounter index with a heap, stop at the first visible item | Repeated distances and finishing the sort | Eligibility, ties, line of sight and cadence |
| Entity AI | Single activity lookup in Brain | Presence check followed by a second lookup | Memories and schedules |
| [Paths](#pg-brainpaths) | Append then reverse | Shifting all earlier nodes for each insertion | A*, goals, costs and reachability |
| [Collision](#pg-collision) | Lazy ray projections | Arithmetic for rejected planes | Hit boundaries and face precedence |
| Collision | Stop boolean sweeps at the first hit | Finding the closest point for a yes/no answer | Full hit queries keep their result |
| Collision | Accumulate nearest point numerically | Temporary vectors for losing candidates | Shape and tie rules |
| [Hoppers](#pg-hopperwire) | Decide a mixed inventory as soon as full and empty slots are seen | Reading the remaining slots | Empty, full and stack limits |
| Hoppers | Skip cooldown-only emptiness scan for known receiving containers | A redundant receiver pass | Insertions, cooldowns, loot and events |
| [Dust](#pg-hopperwire) | Reuse conductor result, defer upper position | Duplicate decisions and unused coordinates | Attenuation and neighbor order |
| Dust | Reuse the four connection sides | Decoding the same shape twice | Dots, crosses and slopes |
| [Chunk loading](#pg-chunks) | Disk and ring pregeneration | Requests and probes outside the selection | Terrain and dependent neighbor loads |
| [Chunk data](#pg-networkio) | Constant-shift unpacking | Per-lane loop work for common widths | Storage layout and tail bounds |
| Chunk data | Call-local ID translations | Repeated palette lookups in mixed blocks | Registration order and identity |
| [Packets](#pg-networkio) | Group variable-length integer writes | Repeated calls for a single value | Bytes and packet boundaries |
| Packets | Count VarLong length from the top bit | Repeated length tests | Signed representation |
| Packets | Reuse exact-width bitset bytes | A redundant allocation and copy | Width checks and padding |

[Isolate a group](#pg-core) · [Method timings](#pg-performance) · [Research](#pg-research)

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

Each mechanism is described once even if it applies in several classes. The [site audit](#pg-sites) lists exact classes and methods. Third-party teleports remain separate. Worker threads do not directly edit worlds.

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

Interventions start disabled. A true child setting remains subject to its parent module. See [gameplay](#pg-gameplay) and [all settings](#pg-settings) for observation, burst handling, recovery and defaults.

### Built-in administration

- `status / history / doctor / incidents` show averages, percentiles, heap and GC, historical windows, spikes and diagnostic advice.
- `worlds / chunks / network / machines / farms / drops` show scope, pressure, conflicts, exemptions, bypass counts and actual interventions.
- `hot / inspect` expose nine hotspot filters and a loaded-chunk inspection. Hotspots require the corresponding source. They cannot measure CPU directly.
- `panel / watch` provide twelve read-only menu entries and a personal action bar. `trace` samples slow stacks. `bench` records A/B rounds. `report` exports local HTML.
- `core / engine` show transformed sites and offline tool guidance. `mode / reload / help` pause and resume controls, reload settings and display help.

The [command reference](#pg-commands) includes aliases, parameters, permissions, console restrictions and migration. The [field guide](#pg-fieldguide) starts from server symptoms.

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
| `ai` | [Item targets and activity requirements](#pg-brainpaths) |
| `path` | [Path node order and reachability](#pg-brainpaths) |
| `collision` | [Rays, sweeps and nearest points](#pg-collision) |
| `hopper` | [Slot classification and receivers](#pg-hopperwire) |
| `wire` | [Conduction and dust connections](#pg-hopperwire) |
| `chunk` | [Section unpacking and palette translation](#pg-networkio). Plugin pregeneration remains available |
| `packet` | [Variable-length numbers and fixed bitsets](#pg-networkio). Offline compression settings remain unchanged |
| `mob` | [Neighbors, attributes, collisions, paths and hoppers](#pg-mob7) |
| `world` | [Terrain, sky light, sections, fluids and structures](#pg-world7) |
| `network` | [Tracking, packets, NBT and identifiers](#pg-network7), independent of `network.enabled` |
| `foundation` | [Spatial, text, inventory, ticks, maps and weights](#pg-foundation7) |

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

The whole method must match a reviewed `Objects.hash(fields…)` shape. All fields are read into locals before the fold starts at 1 and multiplies by 31 before adding each field hash. Nulls, NaNs, signed zero and overflow retain their semantics. A reference hash that mutates a later field still sees the original argument snapshot used for this computation. No hash is cached. See [site coverage](#pg-sites) and the [Java Objects reference](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Objects.html).

Golem sensing, deep sleep and enchantment slots replace just the direct `anyMatch`. The original lambda, captured slot, order and short circuit stay intact. The sleep method still uses its separate filter and count. Known lists include ArrayList, Arrays.asList, selected List.of and Guava immutable lists, and fastutil ObjectArrayList. The list must remain stable during evaluation. Other implementations retain their original Stream.

### Fingerprints, counters and troubleshooting

- Core verifies class name, input SHA-256 and output SHA-256 on first load. Unknown input or transformation error leaves the original class. There is no dynamic attachment or retransformation. A subsequent transformer can invalidate the reviewed result.
- `/pulse core` reports submitted classes with site counts and startup exclusions. Some classes may load later. Skips include same-name variants from other versions or third-party edits. These counts cannot measure invocations or time saved.
- Compare redstone order, fluid spread, protection vetoes, item counts and XP on identical fixtures. Remove the argument and restart on verification or linkage errors. See [verification](#pg-compatibility), [measurements](#pg-performance) and [troubleshooting](#pg-faq).

[Contents](#pg-toc) · [Read this page](wiki/en/core.md)

---

<a id="pg-mob7"></a>

## Entities, paths, voxels and transfers

These 13 mechanisms ship in the `mob` group of [Core](#pg-core). They require no changes to sensing, pathfinding, collision or hopper frequency. For earlier mechanisms see [sensing and reconstruction](#pg-brainpaths), [collision geometry](#pg-collision) and [hoppers and redstone](#pg-hopperwire).

### Sensing and attributes

| ID | Work changed | Constraints and cost |
|---|---|---|
| M01 | The two visible and invisible ID sets in `Sensing` start at an expected size of two. Small target groups use smaller resident arrays and have less storage to clear | The same two fastutil sets clear every tick. Dense groups may need extra resizes on first use. Visibility expires on schedule |
| M02 | For plain ArrayLists of 32 through 65,536 entries, `NearestLivingEntitySensor.doTick` computes one distance key per candidate, stably merges indices and applies permutation cycles to the original list. Already sorted input exits early | All candidates remain visible to later AI. Equal keys retain encounter order. Double.compare handles signed zero and NaN. Temporary storage is at most about 16n bytes plus headers. Short, custom or oversized lists use the original sort |
| M03 | After reading the base value, `AttributeInstance.calculateValue` goes straight to the original sanitizer if the operation map is empty. This bypasses three modifier loops | Existing categories with empty contents still take the general path. Attribute bounds, dirty flags, synchronization and modifier order remain intact |

The 6.0 nearby-item sensor can stop after finding a single visible item. M02 must provide a complete ordered list of living entities for later memory queries. Watch scratch allocation for large, almost sorted groups. Test forks that change positions during a sort or give the distance function side effects separately.

### Path search and neighbor evaluation

| ID | Method | Work saved and limits |
|---|---|---|
| M04 | `PathFinder.findPath` candidate selection | Resolve each stateless comparator chain once at first use. Reached paths rank by length. Other paths rank by distance to target and then length. Keeps the original comparator functions and tie order. No node reuse between searches |
| M05 | `BinaryHeap.clear` in the open set | Release references from slots 1 through size−1 of the previous active range. Slot zero stays intact to preserve the existing peek result on an empty heap. This adds clearing writes and other references can still retain chains |
| M06 | `WalkNodeEvaluator.checkNeighbourBlocks` hazard classification | Extract damage, fire, lava, water and caution mappings from the verified original method. Index only these immutable relationships by enum ordinal. Preserve order and first hit across the 24 neighbor reads. Unrecognized classes stay original |
| M07 | `WalkNodeEvaluator.hasCollisions` cache misses | Bind a callback to each evaluator and obtain the AABB from fastutil's lookup key. This avoids capturing a fresh box per candidate. Keep the original map and collision call with no cross-world answers |

Search budgets, costs and path acceptance remain unchanged. For M05 measure retained heap and clearing time. Savings from M07 depend on whether the JIT eliminated the old allocations.

### Collision shapes and movement

- **M08　Voxel range fill**. `BitSetDiscreteVoxelShape.withFilledBounds` uses BitSet ranges for a valid volume, complete slabs or contiguous Z rows. A solid 16 × 16 × 16 volume needs one range operation, which still writes individual machine words. Original bounds remain intact. Invalid coordinates and potentially overflowing indices fall back to the old loop.
- **M09　Column boundaries**. `DiscreteVoxelShape.firstFull` and `lastFull` share a column search. Bitset shapes on the Z axis use forward or reverse set-bit scans and clamp answers to the queried column. Empty columns return depth or zero. Other axes, depth below eight, unsafe indices and potentially sparse scans extending over 1,024 extra bits keep the cell loop.
- **M10　Vector projection**. For two stock vectors `Vec3.projectedOn` computes squared axis length once and combines the two scale allocations. Each component still multiplies by the dot product first and the reciprocal second to preserve rounding. A zero axis returns the original axis object. Subclasses keep their virtual calls.

### Hoppers and drops

- **M11　Linear slots**. `HopperBlockEntity.isFullContainer` reads ordinary containers by index, avoiding flat slot table lookup, indirection and temporary arrays for oversized inventories. Sided inventories still call `getSlotsForFace` and preserve face, duplicates and order. Return at the first available slot as before.
- **M12　Intake overlap**. `HopperBlockEntity.entityInside` combines translation with strict overlap testing. Stock boxes need no temporary moved box. Merely touching the boundary remains outside. Custom boxes keep their original calls. Intake shape, transfers, cooldowns and event entry points stay intact.
- **M13　Dropped item filter**. `ItemEntity.areMergable` checks the original item-type predicate first. Different items skip count and maximum stack component reads. Matching types still perform capacity and component checks, potentially repeating the type test. Benchmark homogeneous piles separately.

### Experiments and rollback

Run the real Paper classes with registries on 1.21.11 #133 and 26.4.1 #90. All ordered result digests matched within each build before and after this group. `verify/MobProbe.java` bootstraps registries only. The fixture supplies missing stack limits for four items in memory when needed. No player worlds are opened.

| Measurement | Original | With this group |
|---|---|---|
| Initial integer array slots in both sight sets combined | 66 | 10 |
| Distance calls for a fixed full ranking of 500 entries | 7,162 | 500 |
| Direct node references in a cleared 512-entry heap | 512 | 1 |

Each endpoint covered 101,365 cases across 13 permutations, six base attributes, 40 short searches, five heaps, 1,600 shapes, 48,000 column boundary pairs, 25,000 projections, 25,000 intake overlaps, 629 capacity checks and 1,072 merge checks. Ranking and intake directly exercised the extracted computations. Searches checked result selection outside a full AI loop. Separate in-memory contexts checked 10,000 real neighbor evaluations and 2,000 collision cache calls per endpoint. Ten distinct boxes required ten callbacks in each case. These counts cannot predict server MSPT.

Prepare `PAPER_CP` as in the [build instructions](#pg-build). Use two JVMs with the same build. On Windows the classpath separator is a semicolon. Compare the `RESULT` rows in order. `WORK` rows measure operation counts. Also check `/pulse core` and the [site list](#pg-sites) at runtime.

~~~sh
javac -proc:none --release 21 -cp "$PAPER_CP" -d build/mob-probe verify/MobProbe.java
java -Xverify:all -cp "build/mob-probe:$PAPER_CP" MobProbe false
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/mob-probe:$PAPER_CP" MobProbe true
~~~

On staging copies, compare obstructions, equal-distance targets, modified attributes, different ground hazards, hopper faces and item components. Add `-Dpulseguard.core.disable=mob` before `-jar` and restart to isolate this group. Every affected class stays original, potentially disabling other changes in that class too.

### Source comparisons

- Leaf's [sight expiry](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0183-Use-direct-iteration-on-Sensing.tick.patch), [attribute updates](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0146-optimize-attribute.patch) and [archived living entity ordering](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0169-Smart-sort-entities-in-NearestLivingEntitySensor.patch) explore caching, dirty attributes and ranking. These changes keep the original expiration and synchronization rules and merge sorted indices stably.
- Lithium's [path evaluation](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java), [hopper storage](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/HopperBlockEntityMixin.java) and [experimental item merging](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/experimental/entity/item_entity_merging/ItemEntityMixin.java) illustrate ways to narrow searches and avoid rescanning. Core keeps the original world access, inventory callbacks and entity selection entry points.
- Moonrise's [shape data cache](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/DiscreteVoxelShapeMixin.java) and [bitset traversal](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BitSetDiscreteVoxelShapeMixin.java) illustrate the underlying layout. The new range fill and column queries use the existing bitset.

[Contents](#pg-toc) · [Read this page](wiki/en/mob7.md)

---

<a id="pg-world7"></a>

## World generation, skylight and section data

**Scope**　W03 / W04 / W06 are conditional paths excluded from the 51. See the [catalog](#pg-directions) for caller and input limitations.

These algorithms belong to the `world` group of [Core](#pg-core). Matching classes load on demand with normal random ticks, fluid updates and chunk requests. Check `/pulse core`. To exclude this group for testing, put `-Dpulseguard.core.disable=world` before `-jar` and restart. Exclusions retain whole original classes, so palette re-encoding in the shared `PalettedContainer` class also stays original.

### Biomes and climate

#### W01  Reuse coordinate prefixes for eight corners

`BiomeManager.getBiome` compares perturbed distances to eight quart-grid corners. Split by X into two groups, then by Y into four groups. The two Z candidates in each group can share the first two steps. Calls to the original stepping function fall from 64 to 54 per lookup, with two X prefixes, four XY prefixes and six remaining steps for each corner. No seed or result survives the call.

All eight candidates are still compared in order. The server computes each jitter using `getFiddle`. The squared distance keeps Z, Y, X addition order and ties favor the first candidate. The earlier position-based entry point and the newer integer entry point were tested separately. An earlier experiment rejecting distant corners added branches and ran slower on the test machine. The released implementation uses prefix reuse.

#### W02  Fixed seven-axis climate distance

`Climate.RTree.Node.distance` evaluates one candidate against climate coordinates. Unroll the seven iterations, evaluate axis distances in order and add their squares. This retains each build's version of `Climate.Parameter.distance`, its endpoint semantics, explicit array checks where present and long overflow behavior. The tree, candidate order and custom distance metric entry points remain intact. A JVM that already unrolls this loop may see little change.

### Skylight columns

#### W03  Fill equal heights a word at a time

`ChunkSkyLightSources.fill` constructs a repeated 64-bit pattern for a uniform height. At nine bits per height, a word holds seven entries. A section covering 256 columns needs 36 full words and one tail. All padding and unused tail bits remain intact. This requires the exact `SimpleBitStorage` class and a value representable by its bit width.

#### W04  Reduce the maximum directly from skylight storage

`getHighestLowestSourceY` scans packed words without computing the word index for each cell. A zero word is handled in one step. Reaching the maximum permitted by the width ends the scan. Only valid lanes count and the original server helper handles the lower-bound sentinel. Custom storage keeps individual reads and writes. Servers with alternative lighting paths may rarely call these methods.

### Section writes and counting

#### W05  Preserve counters when writing back the same state

`LevelChunkSection.setBlockState` completes the palette write, locking and necessary resizing first. If the old and new values are the same non-null object, avoid decrementing and incrementing the same nonempty, random tick and fluid counters. This requires an original callback that already returns immediately for identical inputs. Changed states retain every callback including special collision and random tick list maintenance.

#### W06  Local histogram for small palettes

For 4,096 entries of up to eight bits in standard storage, `PalettedContainer.count` records frequencies and the order in which IDs first appeared. Add each distinct ID to the original map once, then use the original map iteration and callback. Alternating two IDs takes two hash-map updates instead of 4,096. The two scratch arrays use at most 1,280 bytes of payload. Wider storage, smaller containers, third-party storage and single-value fast paths keep their original algorithms.

This operation counts occurrences. [Section re-encoding](#pg-networkio) translates IDs between palettes. Their input conditions and outputs differ.

### Fluids and block properties

#### W07  Track nearby drainage holes during a spread operation

`FlowingFluid.SpreadContext.isHole` stores unknown, false and true states for a horizontal 5 × 5 neighborhood in 50 bits of one long. First access calls the original calculation. A hit avoids constructing a capturing callback and probing a hash map. Farther positions keep the original cache. Keys come from the server's own relative coordinate function. Results expire with the spread context and never carry over to another tick. Each context adds one long and retains its original map for distant coordinates.

#### W08  Use a property's internal index to find the next value

For standard integer and enum properties, `StateHolder.cycle` reads the internal index and verifies the current value at that index before selecting the next list entry, wrapping at the end. This avoids searching from the beginning. Booleans, custom properties and mismatched indices keep list lookup. Age and direction follow the server's value order and continue through `setValue`.

### Structure generation and queries

#### W09  Point membership in immutable piece lists

`PiecesContainer.isInsidePiece` operates on a list fixed with `List.copyOf` at construction. Indexed access avoids creating a list iterator per query. Each test reads the current box and stops at the first hit. Moving a structure cannot leave a cached box behind.

#### W10  Merge structure boxes in one pass

`calculateBoundingBox` copies the first box and expands the fresh result one piece at a time, avoiding stream construction, mapping and collection. Input boxes stay unchanged. When the first box is a subclass, the original aggregation entry point copies it to avoid relying on overridden coordinate accessors. Older containers that can be empty retain the original empty-list behavior.

#### W11  Return existing template classifications immediately

Template `StructureTemplate.Palette.blocks` checks for an existing block classification. A hit returns the same list object and avoids creating the mapping callback. A miss retains atomic `computeIfAbsent` on the original concurrent map. Cold requests pay one extra lookup. Repeated templates and jigsaw lookups are more promising workloads.

### Heightmap generation

#### W12  Track unfinished heightmaps with a per-column mask

This targets the checked builds from 26.3 onward in `Heightmap.primeHeightmaps`. For an `EnumSet` of 1–31 entries, create a heightmap array once in enum order. Each column uses integer bits for unfinished maps. Visit predicates from the lowest set bit, clearing a bit on a hit. This saves per-column list copying, removal and shifting. The final hit finishes the column. Older builds initialize and traverse maps differently and keep their original function. Empty sets and other set implementations also stay on the original path.

### Research and verification

- [C2ME's corner accuracy check](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/src/jmh/java/natives/accuracy/BiomeAccessAccuracy.java) demonstrates coordinate-by-coordinate comparison. The replacement in [C2ME's access layer](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-opts-natives-math/src/main/java/com/ishland/c2me/opts/natives_math/mixin/MixinBiomeAccess.java) is commented out in this revision. [Leaf's archived patch](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/removed/1.21.3/server/0063-Moonrise-Optimise-BiomeManager-getFiddle.patch) examines one jitter calculation. W01 reuses intermediate work shared by several candidates.
- [Moonrise block counting](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/block_counting/BitStorageMixin.java) also needs the coordinates of randomly ticking blocks. W06 changes the frequency-only operation and leaves Moonrise's coordinate collection intact. [Lithium heightmap updates](https://github.com/CaffeineMC/lithium/blob/fbfec7183add28abc45f90f8a28e3685ca8c72ec/common/src/main/java/net/caffeinemc/mods/lithium/common/world/chunk/heightmap/CombinedHeightmapUpdate.java) narrow the set of maps still requiring work. W12 applies to bulk initialization and retains the original predicate order.

| Checks | Records per endpoint | Scope |
|---|---|---|
| W01, W02 | 80,000 coordinates and 10,000 climate distances | Proxy sampler logs the selected coordinate. A fixed climate node receives varied inputs |
| W03, W04 | 1,800 packed arrays and 3,600 maxima | Nine world heights, random high bits and tails |
| W05, W06 | 16,384 section writes and 891 count callbacks | Previous state, random tick flags and callback order |
| W07, W08 | 2,250 hole checks and 256 property combinations | Water and lava, in-memory neighbor read counts, crop age and chest orientation |
| W09–W11 | 4,000 points, 20 boxes and 80 cache hits | Mineshaft rooms and repeated access to an empty template |
| W12 | 47 heightmaps | Single-section in-memory prototype chunk. The older endpoint keeps its original method |

The source package includes `verify/ProbeWorld.java`. This probe uses actual Paper classes and in-memory fixtures. For both 1.21.11 #133 and 26.4.1 #90, all twelve ordered digests matched within the same build before and after applying this group. Follow the [build guide](#pg-build) for the matching implementation and dependencies. Run `ProbeWorld` in independent JVMs and compare the `RESULT` lines. The probe initializes registries without starting the server main program. On a staging server, compare terrain, biome locations, structure boundaries, crops and fluid mechanisms with the same seed. Measure chunk generation time and allocation rate.

[Contents](#pg-toc) · [Read this page](wiki/en/world7.md)

---

<a id="pg-network7"></a>

## Chunk tracking, networking and NBT

**Scope**　N01 / N02 are conditional paths excluded from the 51. See the [catalog](#pg-directions) for caller and input limitations.

These optimizations target visibility calculations, outbound fields, NBT and resource identifiers. Install [Core](#pg-core), restart and inspect `network` with `/pulse core`. The plugin also works on its own. Section conversion and variable-length integers from 6.0 remain in [chunk and packet](#pg-networkio). Each ID identifies a distinct computation or storage technique. Applying the same method to several array types retains a single ID.

### Chunk tracking

#### N01 Compute view differences by column

When a player changes chunks, `ChunkTrackingView.difference` reports the coordinates entering and leaving view in order. For intersecting footprints the original checks both views for every cell of the bounding rectangle. At a fixed X, accepted Z coordinates in a standard `Positioned` view form one continuous interval. Core computes the two endpoints for each view, emitting only the non-overlapping portions in coordinate order. Using `d² − 1` for radius d accounts for strict inequality. The two-chunk margin and X and Z traversal order stay intact.

| Equal radii, one chunk east | Original containment checks | Columns processed | Unchanged add and remove calls |
|---|---|---|---|
| 8 | 760 | 20 | 38 |
| 16 | 2,520 | 36 | 70 |
| 32 | 9,112 | 68 | 134 |

These are operation counts for the stated geometry. Each column still requires range calculations and all callbacks still execute. The specialization covers intersecting standard views at distances 1 through 128 with both center coordinates within ±2,000,000. Other inputs retain the original path. Benefits may be small for short distances and large jumps.

#### N02 Test the nearest point of a rectangle

When `containsChunkAround` asks whether a rectangle contains any visible chunk, clamp each coordinate of the view center to the corresponding rectangle bounds. Visibility is monotonic in each axis distance. One original `contains` call therefore suffices. A 9×9 region wholly outside the footprint drops from 81 tests to one. Of the checked builds, only 26.4 #71 and 26.4.1 #74 and #90 have this entry point. Custom views, negative margins, margins above 1,024 per side and unusual coordinates use the original code.

Both operations keep the recipients, view radius and callback order intact. They leave tickets, simulation distance and terrain generation alone. Some Paper paths use Moonrise for chunk management and may bypass these methods. Check [Paper ChunkMap integration](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/server/level/ChunkMap.java.patch#L72-L94) and the live call stack before assuming coverage.

### Outbound encoding

#### N03 Write short ASCII strings directly

`Utf8String.write` originally allocates a temporary ByteBuf, encodes into it and then copies into the destination. For ASCII, UTF-8 byte count equals string length. With an immutable String of up to 4,096 characters, valid character and byte limits, and writable space of at least length plus five, write the VarInt length and ASCII data directly. Non-ASCII text, mutable sequences, excessive input, read-only buffers and tight boundaries retain the original encoder. The character check trades an extra scan for avoiding an intermediate buffer and copy.

#### N04 Build enum masks directly

`FriendlyByteBuf.writeEnumSet` retains declaration order for membership tests. It sets bits directly in the final byte array, avoiding a temporary BitSet, its internal long array and a conversion. The first constant uses the low bit of the first byte. Unused high bits remain clear. Only exact FriendlyByteBuf and RegistryFriendlyByteBuf classes participate. Subclasses keep the original overridable calls.

[Velocity outbound strings](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/ProtocolUtils.java#L317-L321) illustrate calculating length before writing. These changes preserve framing, compression thresholds, encryption and inbound checks. Nothing is shared between players. The target is packet construction CPU and temporary memory. Wire byte counts remain the same.

### NBT containers

#### N05 Reuse a local entry cursor

`CompoundTag.sizeInBytes` and ordinary `write(DataOutput)` use a reusable cursor for exact fastutil Object2ObjectOpenHashMap storage. Size accounting avoids creating one entry object per element. Writing obtains values directly without looking up each key again. Each entry is consumed before advancing. Order, named writes and the end marker remain intact. Other maps and subclasses keep their own traversal. See [Paper copying](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/nbt/CompoundTag.java.patch#L27-L35) and [Moonrise serialization](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/CompoundTagMixin.java#L38-L65).

#### N06 Bulk copy immutable scalar lists

`ListTag.copy` checks lists backed by an exact ArrayList with at least eight entries. If all elements share the same exact type among IntTag, ByteTag, LongTag and StringTag, their `copy` methods simply return themselves. Copy the reference array in bulk, returning an independent mutable list. The type check remains linear but avoids per-element copies and appends. Mutable arrays, nested containers, nulls and mixed values keep deep copying.

#### N07 Resolve typed child containers directly

`getCompoundOrEmpty` and `getListOrEmpty` inspect the type after the original lookup and return the matching container itself. The successful path previously wrapped it in an Optional and immediately unwrapped it. Missing or mismatched values still produce a fresh empty container. Defaults are never shared across calls.

### SNBT and binary data

#### N08 Scan the key grammar once

`StringTagVisitor` retains the case-insensitive checks for true and false and substitutes a direct scan for a verified fixed ASCII pattern. Initial characters allow letters, period and underscore. Subsequent positions also permit digits, plus and minus. This avoids a Matcher allocation per key. Empty keys, non-ASCII characters and special symbols still trigger escaping.

#### N09 Append text directly to the destination

`StringTagVisitor.visitString` passes its destination builder to `StringTag.quoteAndEscape`. Plain text without control characters, quotes or backslashes is appended as a whole, avoiding a temporary builder and string. Escaped characters retain the original quote selection and encoding rules. A special character near the end can make the precheck costly.

#### N10 Use absolute byte buffer reads

`NbtOps.createByteList` reads the full capacity. If limit equals capacity, read by absolute index into a new array without a duplicate view. A narrower limit still requires a duplicate with its own limit cleared. The original position, mark and limit survive. The result remains an independent copy.

### Resource identifiers

#### N11 Reuse short identifier text

`Identifier.toString` lazily retains a `namespace:path` result up to 128 characters long. The immutable identifier gains a reference field. Short text may remain live until the identifier is collected. There are no global roots. Concurrent first readers can compute identical values independently. Compared with [Leaf identifier caching](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0272-Cache-identifier-toString-and-hash.patch#L27-L38), this stores only short strings and leaves hashing alone.

#### N12 Fuse localization key concatenation

For `Identifier.toLanguageKey` with a prefix or both affixes, combine two string concatenations into one using the namespace and path fields directly. Dot separators and null conversion semantics remain intact. This avoids an intermediate `namespace.path` without retaining any language or player state. Only expected separators and parameter signatures qualify.

### Writing lists and editing arrays

#### N13 Inline anonymous compound wrappers

Ordinary `ListTag.write(DataOutput)` encodes non-compound elements in mixed lists using empty-name wrappers. Write the same type, empty name, value and end marker directly, avoiding a temporary CompoundTag and single-entry map. Existing empty-name wrappers still receive another layer. Ordinary compounds pass through. See [Moonrise list writing](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/ListTagMixin.java#L65-L89). Dedicated Moonrise write paths bypass this optimization.

#### N14 Move primitive slices directly

When deleting an element from ByteArrayTag, IntArrayTag or LongArrayTag, allocate a destination with the known primitive type after the original element access and bounds check. Copy the two surviving slices directly, avoiding generic array type dispatch. A fresh array and copying the remaining elements are still necessary. Order, return value and observations through the old array remain unchanged.

### Verification and rollback

- `NetworkPassTest` compares the coordinate-by-coordinate view algorithm, rectangle boundaries, every UTF-16 code unit in both key positions, escaping, buffer marks, container fallbacks and array deletion order.
- For each of 1.21.11 #133 and 26.4.1 #90, compare real unmodified and transformed classes using 2,048 view changes, 195 UTF-8 cases, all 131,072 subsets of a 17-constant enum and 512 compound NBT and identifier rounds. The newer endpoint also ran 65,536 rectangle cases. Each build produced byte-identical before and after outputs.
- `verify/NetworkProbe.java` requires matching implementation classes and runtime libraries. Follow the [probe build instructions](#pg-build) and pass one output filename. The probe bootstraps registries without launching the server main. Run once each with and without the Core argument, compare binary files and check that `transformed` changes from false to true.
- On a staging copy, test movement across chunks, teleports, item persistence, scoreboards and protocol translation. Add `-Dpulseguard.core.disable=network` before `-jar` and restart to exclude this group. Whole-class fallback can exclude other changes in FriendlyByteBuf as well. Live throughput, MSPT and bandwidth still require comparable workloads.

[Contents](#pg-toc) · [Read this page](wiki/en/network7.md)

---

<a id="pg-foundation7"></a>

## Spatial scans, scheduled ticks and common algorithms

**Scope**　F07 / F09 / F15 are conditional paths excluded from the 51. See the [catalog](#pg-directions) for caller and input limitations.

The 15 changes here use the `foundation` group of [Core](#pg-core). Add `-Dpulseguard.core.disable=foundation` before `-jar` and restart to exclude the group. Check [spark](https://docs.papermc.io/paper/profiling/) for CPU or allocation pressure in the relevant calls before comparing runs.

### Block scans and coordinates

| ID | Technique | Boundary cases |
|---|---|---|
| F01 | `Cursor3D.advance` increments X, carries to Y at the row end and to Z at the plane end. This removes two divisions and two remainders per normal position | Preserve order, edge classification and stopping position. Invalid width or height and negative counter overflow use the original code |
| F02 | `SectionPos.blockToSection` keeps the upper 22 X bits, moves the Z field in one step and sign-extends Y separately | Tests cover all 4,096 packed heights and random horizontal coordinates |
| F03 | `Mth.wrapDegrees` bypasses floating remainder for inputs in [-180,180) | 180 still becomes -180. Signed zero, infinities and NaN are checked without sacrificing angle precision |
| F04 | `Mth` derives bit lengths from leading zeros. Rounding up uses n−1. Rounding down uses the highest set bit | Nonpositive logarithms call the host. Preserve 32-bit overflow for capacity bounds. Three related methods count as one technique |
| F05 | `ARGB.average` keeps common bits and shifts differing bits after masking the low bit of each channel | Equivalent to independent integer averages including alpha, with no approximate palette |

### Plain text, line endings and filtering

- **F06 Formatting**. `StringUtil.stripColor` searches for the marker before creating a regular expression matcher. Keep the complete Paper pattern when a marker is present. Heavily formatted text can pay for the extra search.
- **F07 Lines**. Count CRLF once while retaining lone CR, LF, vertical tab, form feed, NEL and both Unicode separators. Only the final character is needed for suffix detection. Empty strings still have zero lines.
- **F08 Filtering**. Call the host character policy and allocate a builder only on the first rejected character. Append whole accepted ranges. Preserve optional LF and UTF-16 surrogate behavior. Chat checks and protocol limits remain in place.

### Containers and queues

- **F09 Dynamic clearing**. An exact `NonNullList` backed by a plain `ArrayList` with no default value can clear the backing array directly. This avoids repeated front shifts. Fixed slots, subclasses and custom lists use the original. This does not speed up every chest.
- **F10 Ring storage**. `ArrayListDeque` handles ordinary wrapping with a range check or subtraction and retains remainder for other cases. Growth copies up to two segments after normalizing the possibly oversized head. Subclasses keep individual reads.
- **F11 Tick lookup**. An empty `LevelChunkTicks` position index and an exact `BlockPos` allow a false result without building a probe. Mutable positions and subclasses keep their original position-copy semantics. Nonempty indexes use normal lookup.
- **F12 Tick serialization**. For zero or one active entry, copy pending records and convert the single active tick if present. Preserve `lastSaved`, relative delay and queue contents. Multiple active entries keep the host ordering. [Lithium scheduling](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/tick_scheduler/LevelChunkTicksMixin.java) and [Moonrise dirty tracking](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/chunk_system/LevelChunkTicksMixin.java) informed this review. The queue and storage protocol stay intact.

### Maps, random choice and entity indexes

- **F13 Map pixels**. Copy the viewer's current dirty rectangle by row, with a single copy for full width and direct reads for one column. Each result remains independent. [Paper map rendering](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/world/level/saveddata/maps/MapItemSavedData.java.patch) and [Lithium framed maps](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/entity/framed_maps/MapItemSavedData$HoldingPlayerMixin.java) highlight the importance of viewer state. Tests cover 3,000 rectangles without third-party map renderers.
- **F14 Large weighted tables**. At construction, `WeightedList.Compact` builds cumulative upper bounds for at least 128 valid entries using one extra int per entry. Test the first bucket then find the first bound strictly above the ticket by binary search. Preserve zero weights, random calls and ticket mapping. Small tables, invalid weights and invalid tickets retain linear selection. See [Paper selectors](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/util/random/WeightedList.java.patch) and [Leaf membership checks](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0239-Use-HashedList-on-WeightedList.patch). Building a table for one draw may cost more than it saves.
- **F15 Entity buckets**. With only the base type in `ClassInstanceMultiMap`, check the base class and update its list directly. Once a second index exists, restore general updates for all buckets. Compare [Lithium class groups](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/entity_class_groups/ClassInstanceMultiMapMixin.java). No world entity cache is retained.

### Replay

Use `verify/FoundationProbe.java` in the [build environment](#pg-build) with the same commands as `CodecProbe`, substituting the class and output names. Each endpoint exercises 945 cursor volumes, 150,000 packed and numeric inputs, 10,000 strings, 5,000 deque operations, 5,806 tickets, lists, type indexes and scheduled ticks. The probe loads 20 transformed sites. Map pixels are tested separately in `FoundationTest`. See [timings](#pg-performance).

[Contents](#pg-toc) · [Read this page](wiki/en/foundation7.md)

---

<a id="pg-brainpaths"></a>

## Entity decisions and path reconstruction

These three changes in 6.0 run through [optional Core](#pg-core) when matching Paper classes first load. Check `/pulse core` and the [build and method index](#pg-sites). They operate independently of farm density, `farm.enabled` and `limits.idle-path-gap`. Disable any interventions that reduce path requests or spawning before measuring.

### Select visible items on demand

`NearestItemSensor.doTick` needs the closest eligible item in sight. Paper filters by range and pickup conditions, stably sorts every candidate by distance and tests visibility in order until one passes. The new implementation keeps the original query box, pickup test, sensing frequency and final memory update.

| Candidates | Action | Preserved behavior |
|---|---|---|
| Plain ArrayList with 0 or 1 entry | Return empty or test the sole candidate directly | An empty list still clears the memory |
| Plain ArrayList with 2–11 entries | Keep stable sorting | Small lists avoid heap arrays |
| Plain ArrayList with 12 or more entries | Evaluate squared distance once per item and heapify the original indices | Use Double.compare with original index as the tie breaker |
| Custom list or ArrayList subclass | Call that list's sort and iterator | Retain custom sorting behavior |

For n candidates and k visibility checks through the first match, heap construction and selective removal take O(n + k log n) work. The remaining candidates need no total ordering. A wall blocking the nearest item still causes the next closest candidate to be tested.

**Costs and limits.** This call creates two temporary arrays containing approximately 12n bytes of element data. Compare against sorting when inputs are almost ordered or most items are hidden. Positions and the candidate list must remain stable within this synchronous query, and distance evaluation must be side-effect-free. Retest custom forks that change distances or positions during sensing. No entity or visibility result survives the call.

### Look up Brain activity requirements once

`Brain.activityRequirementsAreMet` originally checked the HashMap for membership before retrieving requirements. Registered activities incurred two lookups. A single `getOrDefault` uses a private sentinel that cannot be a requirement set. Missing activities still return false, an empty set passes and an explicitly stored null retains the original exception. Each condition still calls checkMemory in order, so changes take effect on the next query.

Only duplicate lookups are removed. This leaves activity transitions, memory expiry, villager schedules, sensor cadence and behavior startup order intact.

### Reconstruct paths in linear time

After search completes, `PathFinder.reconstructPath` traces cameFrom links from the end to the start. Inserting each node at the front of an ArrayList shifts n(n−1)/2 existing references for a path of length n. Appending nodes and reversing the list once gives the original Path constructor the same order. At length 128 this replaces 8,128 front-insertion shifts with 128 appends and 64 swaps, plus normal list growth.

The change is confined to reconstruction. Targets, visit budgets, terrain costs, neighbor expansion, endpoints, node identity and the reached flag are preserved. A* expansion order and threading stay unchanged. A server dominated by search or short paths may see little benefit.

### Reproduction and acceptance

- Run `gradle test --tests io.pulseguard.core.BrainPathsTest` in the source tree. Original and transformed synthetic classes cover sight order, ties, empty lists, special floating-point values, custom lists, mutable activity requirements and paths up to 2,048 nodes.
- A deterministic test assigns key `(i × 97) % 256` to item i across 256 entries. The fourth visibility test succeeds. JDK 25 sorting evaluated distance 3,514 times and the heap 256 times. Both visited 0, 161, 66 and 227 in that order. These are invocation counts on one input, with no direct MSPT interpretation.
- Additional isolated tests used the real PathFinder classes in Paper 1.21.11 #133 and 26.4.1 #90. Each build passed 12 combinations both with and without Core, using lengths 1, 2, 127, 128, 1,024 and 2,048 with both reachability flags. All node orders, object identities, targets and flags matched expectations. No world was started and no mob movement was simulated.
- Clone a world and compare baseline and Core runs for pickup targets, time to first match, workstation changes, routes around walls, inaccessible targets and completed paths per second. Include visible, partially blocked, fully blocked and tied items. Record stacks, allocation rates, P99 and work completed.
- On behavior changes, stop Paper, remove the Core argument and restart. Keep the fixture and plugin list. `/pulse mode observe` only applies to automatic interventions. Loaded classes persist until restart.

### GitHub research and choices

- [Leaf's archived item sorting patch](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0235-Smart-sort-items-in-NearestItemSensor.patch#L23-L36) explores replacing comparison sorting. Here a local heap ordered by distance and index preserves first-visible selection.
- [Lithium's behavior requirement invalidation](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/memory_changes/BehaviorMixin.java), [behavior launch index](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/launch/BrainMixin.java) and [Leaf's memory modification counter](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0305-Lithium-Reduce-Brain-memories-lookup.patch) need coverage of all memory writes and invalidation paths. This implementation merges lookups within a call and retains no decisions across calls.
- [Leaf's asynchronous pathfinding](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0091-Petal-Async-Pathfinding.patch) coordinates pending results, callbacks and multiple AI consumers. Search remains synchronous here. Only post-search construction changes.
- [Lithium's secondary POI sensor](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/sensor/secondary_poi/SecondaryPoiSensorMixin.java) and [Leaf's version](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0049-Skip-secondary-POI-sensor-if-absent.patch) use profession requirements to omit scans. This release retains that sensor.

[Contents](#pg-toc) · [Read this page](wiki/en/brainpaths.md)

---

<a id="pg-collision"></a>

## Collisions, rays and nearest points

Collision handling first finds nearby candidates, then determines where a line, movement or point meets geometry. Version 6.0 targets three geometry operations in the second stage. The server retains its entity counts, candidate lists, pushing rules, damage and redstone trigger rules. If finding nearby entities dominates the profile, the gain here may be small.

### Enabling, checking and rolling back

Follow [Core installation](#pg-core) and place `-javaagent:PulseGuard-Core-7.0.0.jar` before `-jar`. Farm and machine interventions can stay disabled. Check `/pulse core` and the [site list](#pg-sites). Full coverage requires both `AABB` and `VoxelShape` to load and match their input and output fingerprints. These counters indicate class transformations, without measuring call frequency.

To roll back, stop the server, remove the startup argument and restart. Neither `/pulse mode observe` nor `/pulse reload` can undo startup transformations. Verify other agents modifying hit detection or spatial calculations separately.

### Three ways to reduce computation or allocation

#### Defer projection in ray and plane intersection

`AABB.clipPoint` first obtains the ray parameter `t` at a candidate face. The original implementation also projects onto two other axes before testing `t`. The first projection now runs only if `0 < t < current best`. The second runs only when the first lies within its allowed range. Intersections behind the origin, beyond the segment or behind a nearer hit avoid two multiplications and two additions. Rejecting the first projection saves the second. Face order, strict comparisons, the original `1.0E-7` tolerance and the condition for storing the nearest distance stay unchanged.

#### Answer the swept collision question directly

`AABB.collidedAlongVector` only asks whether there is a hit. Box inflation, both endpoint containment checks and candidate order stay intact. When both endpoints lie outside, the specialized test examines the corresponding entry face in X, Y, Z order and stops on the first valid hit. This avoids a nearest-intersection search, the single-element distance array and construction of a hit vector and Optional. Only the Boolean `clip(...).isPresent()` branch qualifies.

Subclasses of the box or either endpoint retain the original virtual call. Rays returning coordinates or direction still search for the nearest intersection. Small movements, endpoint contact and starts inside the box retain their original comparisons and containment rules.

#### Materialize only the winning point on complex shapes

`VoxelShape.closestPointTo` continues to obtain the box list from the shape and clamp X, Y and Z in the same order before comparing squared distances. A new best candidate updates three local doubles. The result vector is constructed after traversal. Five successive improvements yield one vector construction instead of five. Actual heap allocation depends on JIT behavior.

Each version uses its existing `Mth.clamp` or `Math.clamp`. Equal distances keep the first candidate. An empty shape or lack of distances strictly below Double.MAX_VALUE yields an empty result. No result is shared across worlds, times or entities.

### Comparison with plugin and server sources

| GitHub example | Scope | Decision for this release |
|---|---|---|
| [Moonrise VoxelShapeMixin](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/VoxelShapeMixin.java#L871-L897) | Find the nearest point by traversing previously computed shape boxes | Retain the existing Paper shape reuse and defer result vector construction |
| [Leaf EntityCollisionCache](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/src/main/java/org/dreeam/leaf/world/EntityCollisionCache.java#L7-L21) | Clearable lists of candidate shapes and entity boxes | Reusing these lists requires reentrancy and invalidation checks. This release uses method-local values |
| [TAB CollisionManager](https://github.com/NEZNAMY/TAB/blob/399eb4f4178d1fcd52ae08457fe03222c38f52a8/shared/src/main/java/me/neznamy/tab/shared/features/nametags/CollisionManager.java#L60-L111) | Compare collision rules and update viewer scoreboard teams as needed | This is a rules and synchronization mechanism. PulseGuard keeps existing player team collision rules |

### Comparison on real runtime classes

On JDK 25, `GeometryProbe` ran on Paper 1.21.11 #133 and 26.4.1 #90 runtime classes before and after the isolated collision transformations. Each build tested 100,000 inputs covering ray results, swept hits and nearest points of a compound shape. The first 2,197 starting positions form a Cartesian product of 13 component values including signed zero, the tolerance and adjacent floating-point values, infinities and NaN. Results include Booleans and raw double bits of each present vector component.

| Build | Ray hits | Swept hits | Nearest points | Output files for that build |
|---|---|---|---|---|
| 1.21.11 #133 | 4,357 | 8,354 | 98,803 | Byte-for-byte match |
| 26.4.1 #90 | 4,357 | 8,354 | 98,803 | Byte-for-byte match |

Compare only within one build. Versions can produce different bytes due to underlying implementation changes. No Paper world was started and player movement TPS was not measured. Separate JUnit checks cover ties, subclass dispatch, invalid inputs and construction of just one result vector.

#### Reproduce from source

[Build the source](#pg-build) and set `PAPER_CP` to the actual generated server core, matching API and complete runtime libraries. Run these Bash commands from the source root to compare the original classes against the full Core in a fresh temporary directory. On Windows adjust environment syntax, use semicolon classpath separators and compare hashes with Get-FileHash in PowerShell.

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none -cp "$PAPER_CP" -d "$probe_dir" verify/GeometryProbe.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/base.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/core.bin"
cmp "$probe_dir/base.bin" "$probe_dir/core.bin"
~~~

Check that Core fingerprints match the selected build. Untransformed runs can also produce identical bytes. For missing classes, check whether the launcher was used alone or runtime dependencies were omitted. The source archive contains original result summaries in `evidence/core/6.0.0/geometry-summary.txt`.

### Checks on a live server

1. Compare the plugin alone and the plugin with Core on identical world copies and plugins. Build a repeating route through slabs, fences, trapdoors and corners. Skim walls, cross edges and fire projectiles along walls.
2. Check projectile hit faces, boats and minecarts at edges, protection rules and anti-cheat decisions. Verify timing for pressure plates and redstone. Include P95, P99, geometry stack share and allocation rate in the performance record.
3. When the corresponding calls are absent from hot stacks, hit counts cannot predict a speedup. Roll back on clipping, incorrect target blocks or increased rubber-banding. Keep coordinates, velocity, block orientation and reproduction steps. See the [field guide](#pg-fieldguide).

[Contents](#pg-toc) · [Read this page](wiki/en/collision.md)

---

<a id="pg-hopperwire"></a>

## Hoppers and redstone dust

These four changes target item sorters, storage rooms and long dust circuits. Each decision lasts for one method call. There is no inventory, position or signal cache to invalidate between ticks. The server keeps its transfer sizes, cooldowns and selected redstone update order.

### Enable and check

Follow the [Core installation guide](#pg-core) to place `-javaagent:PulseGuard-Core-7.0.0.jar` before `-jar` and restart the server. The plugin alone leaves these methods unchanged. Let a hopper move items, place and power dust, then check `/pulse core`. The names below identify the changes in the [site list](#pg-sites) and verification results. A fork or a different redstone engine may bypass a method. A successful match says nothing about how often the server uses it.

| Identifier | Work avoided | Example workload |
| --- | --- | --- |
| `hopper getFullState mixedSlots` | Stops scanning once the inventory state is known | A full first slot and an empty second slot |
| `hopper tryMoveInItem receiverScan` | Skips a scan used only to calculate a receiving hopper’s cooldown | A hopper feeding an empty chest or a barrel with empty leading slots |
| `wire getIncomingWireSignal conductorDecision` | Tests each adjacent block for conduction once and constructs the upper position on demand | Flat lines, steps and lines with a ceiling |
| `wire getConnectionState isolatedDot` | Reuses the four computed connections and defers the old shape check | Placing or removing dust and changing adjacent blocks |

### Hoppers

#### Stop when the hopper has items and still has space

Paper distinguishes empty, partially filled and full inventories. It already returns early when an item follows an empty slot. Core handles the opposite order. After a full stack followed by an empty slot, the inventory has an item and free space. The existing partial return is now safe to take. For items with a stack limit of 64, `[64, 0, 0, 0, 0]` needs two emptiness tests instead of five. Entirely full or empty inventories still need the last slot. Loot unpacking, individual stack limits and the actual slot selection stay in place.

#### Scan the receiving inventory only when needed

`tryMoveInItem` checks whether the destination was empty before moving an item. In the matched code the result only affects the cooldown of a receiving block hopper. Core verifies this is the sole use and checks that the destination variable is never reassigned before it. It skips that specific `Container.isEmpty()` call only for an exact stock single chest, trapped chest, barrel, shulker box, dispenser or dropper class with no pending loot table. All other callers still get the original emptiness test.

Receiving hoppers, compound double chests, minecarts, custom inventories, subclasses and blocks with a pending loot table use the original method. Insertion rules, stack copies, placement, merges, cooldown updates, change notifications and Bukkit events stay in place. When the first slot is occupied the original scan is cheap, and the extra type checks can offset the savings. Measure that case separately.

### Redstone dust

#### Choose the upper or lower route from one conductor test

Each horizontal direction keeps its same-level signal check. A nonconducting neighbor goes straight to the original lower check, avoiding both a repeated conductor test and construction of the position above the central wire. A conducting neighbor needs the upper position. If the ceiling blocks the route, that direction is finished. Otherwise the evaluator checks for dust on top of the neighbor as usual. With four nonconducting neighbors the test fixture reduces adjacent conductor checks from eight to four and central upper position constructions from four to zero.

This assumes a stable answer from Paper’s conductor predicate for the same state, world and position while evaluating one direction. The transformation preserves direction order, world reads, attenuation and maximum comparisons. Even a signal of 15 leaves subsequent world reads intact at chunk boundaries. A different redstone implementation that computes its own signal may rarely run this method.

#### Check the previous dot shape only when isolated

Core keeps a reference to the original state while the server computes climbing and horizontal connections. The old dot shape matters only when both the north–south and east–west axes have no connections. Reusing those two existing results avoids checking `isDot` again on the updated state. An isolated dot stays a dot. An isolated cross still follows the original line completion rules. Straight lines, corners and climbs keep the server’s `SIDE` and `UP` semantics. Expect little benefit in a field of isolated dots.

### Validation and rollback

The automated tests execute original and rewritten Java fixtures for 1,024 five-slot combinations, 256 pairs of old and new connection masks, 32 conductor layouts and receiver fallback paths. Each mask records whether a side connects. It cannot establish equivalence for every climbing state or plugin event. The operation counts above describe fixtures. Server MSPT requires a separate comparison.

1. Copy the same world. Hold the Paper build, plugins, redstone implementation, hopper settings and player positions constant. Warm up each run with and without Core. Compare spark main-thread samples, MSPT distributions and item totals over equal intervals.
2. Include full stacks before empty slots, different stack limits, double chests, hopper chains, unopened loot chests and custom inventories with filters. Record per-tick transfers, cooldowns and comparator strength. If the server already fires transfer events, cancel one transfer with a listener and verify counts on both sides and the event order.
3. Toggle dots and crosses, then add corners, climbs, a ceiling, a drop and a chunk boundary to the same circuit. Use repeaters and observers to record per-tick power and pulses. Compare all four connections and the update sequence. Repeat if another agent changes conductor predicates or stock inventories.
4. On a mismatch, stop the server, remove the `-javaagent` argument and restart. Keep a small reproducer world, build number and both configurations. Plugin reloads cannot restore loaded classes.

### Research sources

- [Paper’s hopper patch](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0031-Optimize-Hoppers.patch#L119-L160) shows the original three-state scan and the path taken by a full stack followed by an empty slot.
- [Lithium’s inventory assumptions](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md#L2-L16) cover single-item insertion tests, modification counters and cache invalidation. Keeping Paper’s stack copies and insertion tests avoids relying on third-party plugins to update counters.
- [WildChests’ inventory implementation](https://github.com/BG-Software-LLC/WildChests/blob/b9befa1711482e5fb379008923c73583462ae73c/src/main/java/com/bgsoftware/wildchests/objects/chests/WChest.java#L339-L357) supports recipe filters and slots across pages. A chest appearance alone is insufficient to apply the stock chest shortcut.
- [Lithium’s redstone calculations](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/block/redstone/RedstoneWirePowerCalculations.java#L139-L184) choose the upper or lower path by conductivity. Core reuses the decision while retaining Paper’s own world reads.
- [Paper’s Eigencraft patch](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0012-Eigencraft-redstone-implementation.patch) shows a separate propagation implementation. Keep the server’s redstone setting fixed while measuring signal calculation and shape updates independently.

### Scope of real method comparisons

For each of Paper 1.21.11 #133 and 26.4.1 #90 we ran separate JVMs with the default implementation and release Core JAR. Each build covered 1,024 five-slot inventories, four insertions into each of six container types and 20,736 combinations of 1,296 initial dust states and 16 horizontal neighbor masks. All three ordered result digests matched within each build. See [replay instructions](#pg-build).

An in-memory proxy supplied neighbors. The 26.4.1 fixture also filled in the stone stack limit in memory. Real methods covered `getFullState`, `tryMoveInItem` and `getConnectionState`. The conductor branch in `getIncomingWireSignal` uses synthetic tests. This did not exercise live worlds or third-party inventory events.

[Contents](#pg-toc) · [Read this page](wiki/en/hopperwire.md)

---

<a id="pg-networkio"></a>

## Chunk data and packet encoding

Separate disk latency, terrain generation, section conversion and outbound encoding. [Pregeneration](#pg-chunks) and [shared reads](#pg-travel) address requests. These [Core](#pg-core) changes target conversion and encoding. Check the `chunk` and `packet` groups with `/pulse core`.

### Avoid repeated work within a section

A local integer identifies a block state through a palette. The same state might move from ID 7 to ID 2 in another palette. Remembering the previous translation helps long runs, but alternating materials break those runs.

| Operation | Condition | Saving and cost |
|---|---|---|
| `SimpleBitStorage.unpack` | 4 through 16 bits per entry | Read each full word once, extract lanes with constant shifts and masks. Fewer loop operations and dependent shifts at the cost of a larger method |
| Other widths and tails | Partial word or other width | General loops keep unused bits at each word boundary and leave the rest of the destination untouched |
| `PalettedContainer.reencodeContents` | 4,096 entries and at least 12 transitions in the first 64 entries | Spend 256 ints, about 1 KiB, on a call-local translation table. Resolve IDs 0–255 on first use to preserve registration order |
| Other palettes | Wide IDs, long runs, small sections and unusual implementations | Wide IDs bypass the table. Sparse inputs and unknown palettes only remember the immediate previous ID. No sharing between sections |

In a test with 4,096 alternating A and B values and reversed target IDs, both source reads and destination lookups dropped from 4,096 to two. The table requires distinct palettes with exact source classes `LinearPalette / HashMapPalette` and target classes `HashMapPalette / GlobalPalette`. The change leaves disk operations and world formats intact. Servers with alternative serializers may bypass this call.

### Outbound buffer writes

| Data | Change | Constraints |
|---|---|---|
| VarInt and VarLong | Pack consecutive seven-bit groups and continuation flags into wider writes. Keep Paper's short VarInt forms | Requires a big-endian view with at least five or ten writable bytes respectively. Swapped views and tight buffers retain byte writes |
| VarLong length | Count groups from the leading zero count | Zero still takes one byte, negative values take ten |
| Fixed BitSet | Reuse the fresh `toByteArray` result if it already has the right length | Preserve validation, zero padding and empty sets |

For -1 with enough big-endian space, VarInt needs two buffer calls instead of five, VarLong three instead of ten. The wire still carries five or ten bytes. This preserves packet count, entity visibility, compression threshold, order and flush timing. For bandwidth pressure see [native transport, compression and send distance](#pg-tools).

### Research behind the choices

- [Lithium section compaction](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/serialization/SimpleBitStorageMixin.java) reuses ID translations during a conversion. An [older Moonrise patch](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/removed/1.21.3/server/0060-Moonrise-Bitstorage-optimisations.patch) illustrates other storage changes. Core retains the server storage object and fields, specializing unpacking and selected re-encodes.
- Compare [Paper VarInt](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/VarInt.java.patch), [Leaf writes](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0072-Optimize-VarInt-write-and-VarLong-write.patch) and [Velocity inbound framing](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/netty/MinecraftVarintFrameDecoder.java). This release changes outbound encoding while preserving framing, login state and encryption pipelines.
- [Paper Anti-Xray](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0024-Anti-Xray.patch) processes blocks in a sending context. [ProtocolLib](https://github.com/dmulloy2/ProtocolLib/blob/239f6b4ce3d1bfb4092c3cc2dce01bf095109ed7/src/main/java/com/comphenix/protocol/injector/packet/internal/IdCodecWrapper.java) and [PacketEvents](https://github.com/retrooper/packetevents/blob/cad88330864c6bd5c3a96f56d8bd7588afaa21d8/api/src/main/java/com/github/retrooper/packetevents/util/PacketEventsImplHelper.java) provide additional protocol hooks. Players may receive different content for a single coordinate, so there is no shared final packet cache.
- [Chunky circle selection](https://github.com/pop4959/Chunky/blob/91637c389a84057752bd74c29731c5975ec74d6a/common/src/main/java/org/popcraft/chunky/shape/Circle.java) informed region selection. [ViewDistanceTweaks](https://github.com/froobynooby/ViewDistanceTweaks/blob/4612810a458b388626b7d4de5af2994ea11a798b/src/main/java/com/froobworld/viewdistancetweaks/util/ChunkCounter.java) studies view coverage. Explicit ring expansion leaves player view distance alone.

### Verification and isolation

1. Compare identical builds with and without Core. `verify/CodecProbe.java` exercises heap, direct and little-endian buffers, partial writes on overflow, zero, negative numbers, exact widths, tails and palette object identity.
2. Each of 1.21.11 #133 and 26.4.1 #90 ran 600,022 integer encodings, 513 bitsets, 320 array cases and eight palettes of 4,096 entries. Each build produced identical before and after digests. See [timings](#pg-performance).
3. On a world copy, test negative coordinates, cross-chunk teleports, Anti-Xray, protocol translation and packet plugins at login. To isolate a problem, stop the server, add `-Dpulseguard.core.disable=packet` or `-Dpulseguard.core.disable=chunk` before `-jar` and restart.

[Contents](#pg-toc) · [Read this page](wiki/en/networkio.md)

---

<a id="pg-sites"></a>

## Core transformations by method

This page audits methods in the release JAR. See [mechanisms](#pg-directions) for functionality. Multiple methods or builds can share a single ID. General passes and the seven 6.0 groups are included under previous sites.

### Identify the build

| ID | Paper build | Classes | Previous sites | New sites | Total sites | Extra skips |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 139 | 120 | 65 | 185 | 1 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 139 | 120 | 65 | 185 | 1 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 139 | 120 | 65 | 185 | 1 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 140 | 121 | 65 | 186 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 142 | 123 | 66 | 189 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 143 | 126 | 67 | 193 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 143 | 126 | 67 | 193 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 143 | 126 | 67 | 193 | 1 |

Build links open Paper metadata. Match both version and build number, then look for the ID below. `A–H` includes all eight builds. Class names omit `net.minecraft.`. Identical class, method and target entries share a row. The last column counts substitutions in each listed build. Renamed methods such as `writeOld` and `writeSlow` have separate rows.

`/pulse core` reports changes on loaded classes that passed both input and output fingerprint checks. Excluding a group preserves every affected class in full. For example, excluding `wire` on H keeps two classes unchanged, including two enum loops and four horizontal loops in `RedstoneWireBlock` and one horizontal loop in `RedstoneWireEvaluator`. See [installation and exclusions](#pg-core) and [verification scope](#pg-compatibility).

### Check the general transformations

| ID | Enums | Horizontal | Events | Hash | Stream | General total |
|---|---|---|---|---|---|---|
| A | 36 | 32 | 28 | 5 | 3 | 104 |
| B | 36 | 32 | 28 | 5 | 3 | 104 |
| C | 36 | 32 | 28 | 5 | 3 | 104 |
| D | 36 | 32 | 28 | 6 | 3 | 105 |
| E | 37 | 33 | 28 | 6 | 3 | 107 |
| F | 37 | 36 | 28 | 6 | 3 | 110 |
| G | 37 | 36 | 28 | 6 | 3 | 110 |
| H | 37 | 36 | 28 | 6 | 3 | 110 |

### Entity AI · ai

Activity checks reuse memory lookups. Item sensing selects stable sorting or a heap by candidate count. See [entity decisions](#pg-brainpaths).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.Brain.activityRequirementsAreMet` | `oneLookup` | A–H | 1 |
| `world.entity.ai.sensing.NearestItemSensor.doTick` | `stableNearestItem` | A–H | 1 |

### Path reconstruction · path

Appending parents and reversing once reduces array shifts. See [path reconstruction](#pg-brainpaths).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.level.pathfinder.PathFinder.reconstructPath` | `appendThenReverse` | A–H | 1 |

### Collision geometry · collision

Deferred projections, a boolean sweep and final-point vector construction serve different queries. See [geometry and replay checks](#pg-collision).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.phys.AABB.clipPoint` | `deferred-projections` | A–H | 1 |
| `world.phys.AABB.collidedAlongVector` | `boolean-sweep` | A–H | 1 |
| `world.phys.shapes.VoxelShape.closestPointTo` | `final-vector-only` | A–H | 1 |

### Hopper transfers · hopper

Slot scans stop once the result is known. The receiver type narrows the cooldown check. See [hoppers and redstone](#pg-hopperwire).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.level.block.entity.HopperBlockEntity.getFullState` | `mixedSlots` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.tryMoveInItem` | `receiverScan` | A–H | 1 |

### Redstone dust · wire

Conductor and connection results are reused. Capitalization of the block class changes across builds. See [hoppers and redstone](#pg-hopperwire).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.level.block.RedStoneWireBlock.getConnectionState` | `isolatedDot` | A–D | 1 |
| `world.level.block.RedstoneWireBlock.getConnectionState` | `isolatedDot` | E–H | 1 |
| `world.level.redstone.RedstoneWireEvaluator.getIncomingWireSignal` | `conductorDecision` | A–H | 1 |

### Chunk storage · chunk

These sites reduce work in packed array unpacking and palette re-encoding. See [codecs](#pg-networkio). The plugin configures [chunk scheduling](#pg-chunks) separately.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `util.SimpleBitStorage.unpack` | `Packed.constantShifts` | A–H | 1 |
| `world.level.chunk.PalettedContainer.reencodeContents` | `Palette.translation` | A–H | 1 |

### Network encoding · packet

These sites change variable-length integer encoding, length calculation and fixed-width bit set writes while retaining wire format. See [network encoding](#pg-networkio).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `network.FriendlyByteBuf.writeFixedBitSet` | `BitSet.exactWidth` | A–H | 1 |
| `network.VarInt.writeOld` | `VarInt.batch` | A | 1 |
| `network.VarInt.writeSlow` | `VarInt.batch` | B–H | 1 |
| `network.VarLong.getByteSize` | `VarLong.leadingZeros` | A–H | 1 |
| `network.VarLong.write` | `VarLong.batch` | A–H | 1 |

### Read-only enum loops · enum

Reviewed read-only loops reuse enum arrays to avoid repeated cloning.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.goal.BegGoal.playerHoldingInteresting` | `InteractionHand` | A–H | 1 |
| `world.entity.monster.Ghast$RandomFloatAroundGoal.isGoodTarget` | `Direction` | A–H | 1 |
| `world.entity.monster.Shulker.findAttachableSurface` | `Direction` | A–H | 1 |
| `world.level.biome.MobSpawnSettings.lambda$static$0` | `MobCategory` | E–H | 1 |
| `world.level.block.BaseCoralPlantTypeBlock.scanForWater` | `Direction` | A–H | 1 |
| `world.level.block.BaseFireBlock.isPortal` | `Direction` | E–H | 1 |
| `world.level.block.ConcretePowderBlock.touchesLiquid` | `Direction` | A–H | 1 |
| `world.level.block.CoralBlock.scanForWater` | `Direction` | A–H | 1 |
| `world.level.block.CrackingIceBlock.propagateMelting` | `Direction` | F–H | 1 |
| `world.level.block.CreakingHeartBlock.isSurroundedByLogs` | `Direction` | A–H | 1 |
| `world.level.block.DiodeBlock.neighborChanged` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.getIgniteOdds` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.getStateForPlacement` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.isValidFireLocation` | `Direction` | A–H | 1 |
| `world.level.block.FrostedIceBlock.fewerNeigboursThan` | `Direction` | A–H | 1 |
| `world.level.block.FrostedIceBlock.tick` | `Direction` | A–E | 1 |
| `world.level.block.LeavesBlock.updateDistance` | `Direction` | A–H | 1 |
| `world.level.block.MultifaceBlock.availableFaces` | `Direction` | A–H | 1 |
| `world.level.block.MultifaceBlock.unpack` | `Direction` | A–H | 1 |
| `world.level.block.RedStoneOreBlock.spawnParticles` | `Direction` | A–H | 1 |
| `world.level.block.RedStoneWireBlock.affectNeighborsAfterRemoval` | `Direction` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.checkCornerChangeAt` | `Direction` | A–D | 1 |
| `world.level.block.RedstoneTorchBlock.notifyNeighbors` | `Direction` | A–H | 1 |
| `world.level.block.RedstoneWireBlock.affectNeighborsAfterRemoval` | `Direction` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.checkCornerChangeAt` | `Direction` | E–H | 1 |
| `world.level.block.SculkSensorBlock.tryResonateVibration` | `Direction` | A–H | 1 |
| `world.level.block.entity.TheEndGatewayBlockEntity.getParticleAmount` | `Direction` | A–H | 1 |
| `world.level.block.piston.PistonStructureResolver.addBranchingBlocks` | `Direction` | A–H | 1 |
| `world.level.block.state.pattern.BlockPattern.find` | `Direction` | A–H | 2 |
| `world.level.gameevent.vibrations.VibrationSystem$Listener.isOccluded` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.AbstractOreFeature.checkNeighbors` | `Direction` | E–H | 1 |
| `world.level.levelgen.feature.BlueIceFeature.place` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.Feature.checkNeighbors` | `Direction` | A–D | 1 |
| `world.level.levelgen.feature.GlowstoneFeature.place` | `Direction` | A–D | 1 |
| `world.level.levelgen.feature.VinesFeature.place` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.treedecorators.CreakingHeartDecorator.lambda$place$0` | `Direction` | B–H | 1 |
| `world.level.levelgen.feature.treedecorators.CreakingHeartDecorator.lambda$place$2` | `Direction` | A | 1 |
| `world.level.levelgen.structure.structures.BuriedTreasurePieces$BuriedTreasurePiece.postProcess` | `Direction` | A–H | 1 |
| `world.level.levelgen.structure.structures.MineshaftPieces$MineShaftCorridor.hasSturdyNeighbours` | `Direction` | A–H | 1 |
| `world.level.material.LavaFluid.hasFlammableNeighbours` | `Direction` | A–H | 1 |
| `world.level.pathfinder.AmphibiousNodeEvaluator.getPathType` | `Direction` | A–H | 1 |
| `world.level.saveddata.maps.MapItemSavedData.hasMapInvisibilityItemEquipped` | `EquipmentSlot` | A–H | 1 |

### Horizontal neighbors · plane

Traversal keeps the original order of the four horizontal directions and reduces iterator allocation.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.behavior.TryFindLandNearLiquid.lambda$create$4` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.entity.ai.behavior.TryFindLandNearWater.lambda$create$0` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.entity.ai.behavior.TryFindLandNearWater.lambda$create$2` | `Direction$Plane.HORIZONTAL` | B–D | 1 |
| `world.entity.ai.behavior.TryLaySpawnOnFluidNearLand.lambda$create$2` | `Direction$Plane.HORIZONTAL` | B–H | 1 |
| `world.entity.ai.behavior.TryLaySpawnOnWaterNearLand.lambda$create$0` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.entity.projectile.throwableitemprojectile.AbstractThrownPotion.extinguishFires` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.entity.projectile.throwableitemprojectile.AbstractThrownPotion.onHitBlock` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.Level.updateNeighbourForOutputSignal` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusFlowerBlock.allNeighborsEmpty` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusFlowerBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusPlantBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.MossyCarpetBlock.createTopperWithSideChance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.MossyCarpetBlock.getUpdatedState` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.RailState.countPotentialConnections` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.RedStoneWireBlock.animateTick` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.getMissingConnections` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.updateIndirectNeighbourShapes` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.updatesOnShapeChange` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedstoneWireBlock.animateTick` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.getMissingConnections` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.updateIndirectNeighbourShapes` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.updatesOnShapeChange` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.ScaffoldingBlock.getDistance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.SugarCaneBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.VineBlock.copyRandomFaces` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.VineBlock.getUpdatedState` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.sounds.AmbientDesertBlockSoundsPlayer.shouldPlayAmbientSandSound` | `Direction$Plane.HORIZONTAL` | A–E | 1 |
| `world.level.block.sounds.AmbientLeavesBlockSoundPlayer.playAmbientLeavesSounds` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.levelgen.feature.BonusChestFeature.place` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.CoralFeature.placeCoralBlock` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.levelgen.feature.CrevasseFeature.hasSteepNeighbor` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.removeDisconnectedColumns` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.sealExternalSides` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.wouldExposeSideLiquid` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.DripstoneClusterFeature.canPlacePool` | `Direction$Plane.HORIZONTAL` | A–C | 1 |
| `world.level.levelgen.feature.MonsterRoomFeature.place` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.PointedDripstoneFeature.createPatchOfDripstoneBlocks` | `Direction$Plane.HORIZONTAL` | A–C | 1 |
| `world.level.levelgen.feature.SpeleothemClusterFeature.canPlacePool` | `Direction$Plane.HORIZONTAL` | D–H | 1 |
| `world.level.levelgen.feature.SpeleothemFeature.createPatchOfBaseBlocks` | `Direction$Plane.HORIZONTAL` | D–H | 1 |
| `world.level.levelgen.feature.UnderwaterMagmaFeature.isValidPlacement` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.foliageplacers.FoliagePlacer.placeLeavesRowWithHangingLeavesBelow` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.treedecorators.CocoaDecorator.lambda$place$1` | `Direction$Plane.HORIZONTAL` | B–H | 1 |
| `world.level.levelgen.feature.treedecorators.CocoaDecorator.lambda$place$2` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.level.levelgen.feature.treedecorators.ShelfMushroomDecorator.hasHorizontallyAdjacentShelfMushroom` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.levelgen.structure.structures.WoodlandMansionPieces$MansionGrid.get1x2RoomDirection` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.getSlopeDistance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.getSpread` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.sourceNeighborCount` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.redstone.RedstoneWireEvaluator.getIncomingWireSignal` | `Direction$Plane.HORIZONTAL` | A–H | 1 |

### Empty-handler branches · event

Of 28 sites in each build, 23 check `EntityInsideBlockEvent`. Registered handlers keep the event path active.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ExperienceOrb.merge` | `ExperienceOrbMergeEvent` | A–H | 1 |
| `world.entity.ai.navigation.PathNavigation.createPath` | `EntityPathfindEvent` | A–H | 1 |
| `world.entity.animal.panda.Panda.sit` | `EntityToggleSitEvent` | A–H | 1 |
| `world.entity.animal.sheep.Sheep.ate` | `SheepRegrowWoolEvent` | A–H | 1 |
| `world.level.NaturalSpawner.isValidSpawnPostitionForType` | `PreCreatureSpawnEvent` | A–H | 1 |
| `world.level.block.BaseFireBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BasePressurePlateBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BigDripleafBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BubbleColumnBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.ButtonBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CactusBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CampfireBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CropBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.DetectorRailBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EndGatewayBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EndPortalBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EyeblossomBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.FrogspawnBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.HoneyBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.HopperBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LavaCauldronBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LayeredCauldronBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LilyPadBlock.entityInside` | `EntityInsideBlockEvent` | B–H | 1 |
| `world.level.block.NetherPortalBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.PitcherCropBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.SweetBerryBushBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.WaterlilyBlock.entityInside` | `EntityInsideBlockEvent` | A | 1 |
| `world.level.block.WebBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.WitherRoseBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |

### Object hash codes · scalar

Hashing by field avoids a varargs array. See [allocation measurements](#pg-performance).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `network.chat.Style.hashCode` | `Objects.hash` | A–H | 1 |
| `network.chat.TextColor.hashCode` | `Objects.hash` | A–H | 1 |
| `server.level.TicketType.hashCode` | `Objects.hash` | A–H | 1 |
| `world.level.chunk.status.ChunkStep.hashCode` | `Objects.hash` | A–H | 1 |
| `world.level.levelgen.structure.BoundingBox.hashCode` | `Objects.hash` | A–H | 1 |
| `world.phys.Vec2.hashCode` | `Objects.hash` | D–H | 1 |

### Short-circuit queries · stream

Selected stream queries become loops with early exits. See [Core internals](#pg-core) for the scope of general transformations.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `server.players.SleepStatus.areEnoughDeepSleeping` | `Stream.anyMatch` | A–H | 1 |
| `world.entity.ai.sensing.GolemSensor.checkForNearbyGolem` | `Stream.anyMatch` | A–H | 1 |
| `world.item.enchantment.Enchantment.matchingSlot` | `Stream.anyMatch` | A–H | 1 |

The source archive includes per-build records with full package names under `evidence/core`. Match the build number above to select the correct file.

### 7.0 · mob

[Details and tests](#pg-mob7)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.sensing.Sensing.<init>` | `M01.sightCapacity` | A–H | 1 |
| `world.entity.ai.sensing.NearestLivingEntitySensor.doTick` | `M02.stableRanking` | A–H | 1 |
| `world.entity.ai.attributes.AttributeInstance.calculateValue` | `M03.unmodified` | A–H | 1 |
| `world.level.pathfinder.PathFinder.findPath` | `M04.pathOrdering` | A–H | 1 |
| `world.level.pathfinder.BinaryHeap.clear` | `M05.releaseHeap` | A–H | 1 |
| `world.level.pathfinder.WalkNodeEvaluator.checkNeighbourBlocks` | `M06.hazardTable` | A–H | 1 |
| `world.level.pathfinder.WalkNodeEvaluator.hasCollisions` | `M07.collisionFunction` | A–H | 1 |
| `world.phys.shapes.BitSetDiscreteVoxelShape.withFilledBounds` | `M08.voxelRanges` | A–H | 1 |
| `world.phys.shapes.DiscreteVoxelShape.firstFull` | `M09.columnBits` | A–H | 1 |
| `world.phys.shapes.DiscreteVoxelShape.lastFull` | `M09.columnBits` | A–H | 1 |
| `world.phys.Vec3.projectedOn` | `M10.scalarProjection` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.isFullContainer` | `M11.linearSlots` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.entityInside` | `M12.intakeOverlap` | A–H | 1 |
| `world.entity.item.ItemEntity.areMergable` | `M13.itemPrefilter` | A–H | 1 |

### 7.0 · world

[Details and tests](#pg-world7)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `world.level.biome.BiomeManager.getBiome` | `W01.cornerPrefix` | A–H | 1 |
| `world.level.biome.Climate$RTree$Node.distance` | `W02.sevenAxes` | A–H | 1 |
| `world.level.lighting.ChunkSkyLightSources.fill` | `W03.replicatedLightFill` | A–H | 1 |
| `world.level.lighting.ChunkSkyLightSources.getHighestLowestSourceY` | `W04.packedLightMaximum` | A–H | 1 |
| `world.level.chunk.LevelChunkSection.setBlockState` | `W05.identicalSectionWrite` | A–H | 1 |
| `world.level.chunk.PalettedContainer.count` | `W06.paletteHistogram` | A–H | 1 |
| `world.level.material.FlowingFluid$SpreadContext.isHole` | `W07.fluidHoleBits` | A–H | 1 |
| `world.level.block.state.StateHolder.cycle` | `W08.propertySuccessor` | A–H | 1 |
| `world.level.levelgen.structure.pieces.PiecesContainer.isInsidePiece` | `W09.pieceMembership` | A–H | 1 |
| `world.level.levelgen.structure.pieces.PiecesContainer.calculateBoundingBox` | `W10.pieceEnvelope` | A–H | 1 |
| `world.level.levelgen.structure.templatesystem.StructureTemplate$Palette.blocks` | `W11.templateHit` | A–H | 1 |
| `world.level.levelgen.Heightmap.primeHeightmaps` | `W12.heightmapMask` | E–H | 1 |

### 7.0 · network

[Details and tests](#pg-network7)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `server.level.ChunkTrackingView.difference` | `N01.columns` | A–H | 1 |
| `server.level.ChunkTrackingView.containsChunkAround` | `N02.nearest` | F–H | 1 |
| `network.Utf8String.write` | `N03.ascii` | A–H | 1 |
| `network.FriendlyByteBuf.writeEnumSet` | `N04.enumMask` | A–H | 1 |
| `nbt.CompoundTag.sizeInBytes` | `N05.entryCursor` | A–H | 1 |
| `nbt.CompoundTag.write` | `N05.entryCursor` | A–H | 1 |
| `nbt.ListTag.copy` | `N06.bulkScalarCopy` | A–H | 1 |
| `nbt.CompoundTag.getCompoundOrEmpty` | `N07.typedLookup` | A–H | 1 |
| `nbt.CompoundTag.getListOrEmpty` | `N07.typedLookup` | A–H | 1 |
| `nbt.StringTagVisitor.handleKeyEscape` | `N08.keyGrammar` | A–H | 1 |
| `nbt.StringTag.quoteAndEscape` | `N09.directQuote` | A–H | 1 |
| `nbt.StringTagVisitor.visitString` | `N09.directQuote` | A–H | 1 |
| `nbt.NbtOps.createByteList` | `N10.absoluteRead` | A–H | 1 |
| `resources.Identifier.toString` | `N11.identifierText` | A–H | 1 |
| `resources.Identifier.toLanguageKey` | `N12.fusedKey` | A–H | 2 |
| `nbt.ListTag.write` | `N13.inlineWrapper` | A–H | 1 |
| `nbt.ByteArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |
| `nbt.IntArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |
| `nbt.LongArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |

### 7.0 · foundation

[Details and tests](#pg-foundation7)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `core.Cursor3D.advance` | `F01-carry` | A–H | 1 |
| `core.SectionPos.blockToSection` | `F02-packedSection` | A–H | 1 |
| `util.Mth.wrapDegrees` | `F03-degreeRange` | A–H | 2 |
| `util.Mth.ceillog2` | `F04-bitLength` | A–H | 1 |
| `util.Mth.log2` | `F04-bitLength` | A–H | 1 |
| `util.Mth.smallestEncompassingPowerOfTwo` | `F04-bitLength` | A–H | 1 |
| `util.ARGB.average` | `F05-colorAverage` | A–H | 1 |
| `util.StringUtil.stripColor` | `F06-formatMarker` | A–H | 1 |
| `util.StringUtil.endsWithNewLine` | `F07-lines` | A–H | 1 |
| `util.StringUtil.lineCount` | `F07-lines` | A–H | 1 |
| `util.StringUtil.filterText` | `F08-cleanRuns` | A–H | 1 |
| `core.NonNullList.clear` | `F09-linearClear` | A–H | 1 |
| `util.ArrayListDeque.copyCount` | `F10-ringSegments` | A–H | 1 |
| `util.ArrayListDeque.getIndex` | `F10-ringSegments` | A–H | 1 |
| `world.ticks.LevelChunkTicks.hasScheduledTick` | `F11-emptyTickIndex` | A–H | 1 |
| `world.ticks.LevelChunkTicks.pack` | `F12-tinyTickSave` | A–H | 1 |
| `world.level.saveddata.maps.MapItemSavedData$HoldingPlayer.createPatch` | `F13-pixelRows` | A–H | 1 |
| `util.random.WeightedList$Compact.get` | `F14-prefixWeights` | A–H | 1 |
| `util.ClassInstanceMultiMap.add` | `F15-baseBucket` | A–H | 1 |
| `util.ClassInstanceMultiMap.remove` | `F15-baseBucket` | A–H | 1 |

[Contents](#pg-toc) · [Read this page](wiki/en/sites.md)

---

<a id="pg-commands"></a>

## Administrator commands, permissions and panel

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent.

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

Core options apply at startup. To isolate pathfinding and collision changes, use `-Dpulseguard.core.disable=path,collision,mob` alongside `-javaagent:PulseGuard-Core-7.0.0.jar` before `-jar`. Restart and check `/pulse core`. Neither `/pulse mode observe` nor `/pulse reload` changes loaded classes. See the [eleven groups](#pg-config) and [installation steps](#pg-core).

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

After `/pulse pregen circle world 0 0 4` finishes, run `/pulse pregen ring world 0 0 8 4` to add only the 148 outer targets. This skips any holes in the inner disk. If coverage is uncertain, use `/pulse pregen circle world 0 0 8`. Both shapes support checkpoints. See [coverage and checkpoint formats](#pg-chunks).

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

[Home](#pg-home) · [Plugin configuration](#pg-config) · [Core optimizations](#pg-core)

[Contents](#pg-toc) · [Read this page](wiki/en/tools.md)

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

[Home](#pg-home) · [Configuration](#pg-config)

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

[Home](#pg-home) · [Configuration](#pg-config)

[Contents](#pg-toc) · [Read this page](wiki/en/travel.md)

---

<a id="pg-gameplay"></a>

## Optional automatic controls and vanilla behavior

A fresh `settings.yml` uses `mode: adaptive` with the gameplay controls below disabled. Each feature has its own switch. Review the [configuration](#pg-config) after upgrades because migration can carry earlier settings forward. Servers that rely on vanilla output and timing can leave these controls off and use [Core](#pg-core), [chunk tools](#pg-chunks) and [travel preparation](#pg-travel) independently.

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

<a id="pg-config"></a>

## Configuration and migration

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent.

Version 7 stores plugin settings in `plugins/PulseGuard/settings.yml`. Enable features individually, save and use `/pulse reload`. There is no profile selection step. Field names and command arguments are the same in both languages.

Four groups are new in 7.0. Check the [catalog](#pg-directions) when isolating a subsystem. Earlier item sensing belongs to `ai`, full neighbor ranking to `mob`. Use `-Dpulseguard.core.disable=ai,mob` to isolate both. Earlier integer encoding uses `packet`, new tracking differences use `network`. The groups are independent.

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

Choose the shape with each command. No YAML keys are needed. `/pulse pregen circle world 0 0 8` checks the entire radius-8 disk. If the inner radius of 4 is fully covered, `/pulse pregen ring world 0 0 8 4` checks only the 148 outer targets. The inner radius must be smaller than the outer radius. Both use chunk coordinates. See [coordinates, shapes and recovery](#pg-chunks).

All five job types check these conditions even with `chunks.adaptive` off. Manual jobs can continue in `observe` mode. Use `/pulse pregen pause` to suspend them.

| Setting | Default | When new requests pause |
|---|---|---|
| `chunks.pregen-max-players` | 0 | Online players exceed a positive limit. Zero disables the player count check |
| `chunks.heap-percent` | 88 | Heap use reaches the threshold |
| `chunks.loads-per-window` | 1,800 | Loads across monitored worlds reach the threshold in the current 200-tick window |
| `chunks.new-per-window` | 240 | Newly generated chunks reach the threshold in the same window |

Warmup, bursts and sustained chunk pressure can also pause dispatch. Check `/pulse chunks` for the reason and the [settings reference](#pg-settings) for ranges and validation.

### Eleven Core startup exclusions

The plugin works independently. [Core 7.0.0](#pg-core) attempts all matching changes by default. To isolate a conflict, add `-Dpulseguard.core.disable=group` before `-jar` in your existing launch command. Use commas for multiple groups. This example also excludes mob because that group changes both pathfinding and collision checks.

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
| `mob` | [Neighbors, attributes, collisions, paths and hoppers](#pg-mob7) |
| `world` | [Terrain, sky light, sections, fluids and structures](#pg-world7) |
| `network` | [Tracking, packets, NBT and identifiers](#pg-network7), independent of `network.enabled` |
| `foundation` | [Spatial, text, inventory, ticks, maps and weights](#pg-foundation7) |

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
- Remove Core startup options and restart to disable it. Pregeneration, decor edits and offline settings have separate controls. See [Uninstallation](#pg-faq).

[Contents](#pg-toc) · [Read this page](wiki/en/config.md)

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

Fresh installs leave these counters off. Edit [settings.yml](#pg-config), run `/pulse reload`, then reproduce the workload. For example, set only `telemetry.redstone` to `true` to investigate redstone and check `/pulse hot redstone`. Disable that listener again when finished.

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

<a id="pg-compatibility"></a>

## Compatibility and verification

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent.

PulseGuard 7.1.0 was built with JDK 25 and targets Java 21 bytecode. [Paper recommends](https://docs.papermc.io/paper/getting-started/) Java 21 for 1.21.11 and Java 25 for the 26.x builds below. The plugin has no required companion plugins. Optional [Core](#pg-core) bundles privately namespaced ASM 9.9.1.

### Builds checked

| ID | Paper build | Classes | Previous sites | New sites | Total sites | Extra skips |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 139 | 120 | 65 | 185 | 1 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 139 | 120 | 65 | 185 | 1 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 139 | 120 | 65 | 185 | 1 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 140 | 121 | 65 | 186 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 142 | 123 | 66 | 189 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 143 | 126 | 67 | 193 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 143 | 126 | 67 | 193 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 143 | 126 | 67 | 193 | 1 |

Select a version to open the Paper build metadata. G and H are separate 26.4.1 alpha and beta builds. Each row covers a complete offline check with all groups enabled. General sites cover enums, horizontal loops, events, hashing and short-circuit queries. Totals count code substitutions. See the [method index](#pg-sites).

### Eleven groups with startup exclusions

This table counts code sites per build. The [new catalog](#pg-directions) groups mechanisms. The first seven groups continue from 6.0. See [startup exclusions](#pg-core).

| Group | Sites per build | Operations and details |
|---|---|---|
| `ai` | 2 | [Entity AI](#pg-brainpaths) activity checks and nearest item selection |
| `path` | 1 | Node assembly during [path reconstruction](#pg-brainpaths) |
| `collision` | 3 | [Collision](#pg-collision) clipping, boolean sweeps and closest points |
| `hopper` | 2 | [Hopper](#pg-hopperwire) slot state and receiver cooldown checks |
| `wire` | 2 | [Redstone](#pg-hopperwire) wire connections and neighboring conductors |
| `chunk` | 2 | [Chunk storage](#pg-networkio) unpacking and palette re-encoding |
| `packet` | 4 | [Packet encoding](#pg-networkio) for variable-length integers, lengths and fixed-width bit sets |
| `mob` | 14 | [Entities and paths](#pg-mob7) |
| `world` | 11–12 | [World and light](#pg-world7) |
| `network` | 19–20 | [Tracking and codecs](#pg-network7) |
| `foundation` | 21 | [Shared algorithms](#pg-foundation7) |

### Interpreting verification results

- Independent builds against eight Paper API artifacts each produced 139 classes matching the release JAR byte for byte. 244 JUnit tests passed across 34 groups, covering configuration migration, listener reloads, cancellation, permissions, chunk scheduling and bytecode transformations.
- JDK 25 loaded the actual Core and each build’s Paper classes, then resolved declared methods for the target classes. Build A also passed on Java 21. Linked class totals matched every row, with zero transformation errors and zero missing dependencies.
- A–C load an extra `Vec2` without the later `hashCode` method. E–H load a `Feature` variant without the earlier loop. These dependencies fall outside each target list and keep their original bytes. D has no extra skip.
- A and H each ran a baseline JVM and a JVM with Core. Per build, `GeometryProbe` checked 100,000 geometry inputs. `CodecProbe` covered 600,022 integer encodings, 513 fixed-width bit sets, 320 packed arrays and eight palette translations of 4,096 entries each. Output digests matched within each build for both probes. See [collision](#pg-collision) and [codecs](#pg-networkio) for replay instructions.
- A and H also ran `FoundationProbe`, `ProbeWorld`, `MobProbe` and `NetworkProbe` with and without the 7.0 agent. Some fixtures simulate state in memory. See [measurements](#pg-performance).
- These checks did not start the Paper main process or simulate multiplayer load. B–G received linkage checks. The two sample comparisons above cover only A and H.

### Checking a deployment and rolling back

1. Record the full Paper build from `/version`. With the same world copies, plugin set and JVM options, compare the base server, plugin alone and plugin with Core. Restart and warm up before replaying a fixed route. Alternate the trial order.
2. Run `/pulse core`. On-demand loading can keep counts below the offline totals. Excluding a group preserves whole classes and may also reduce general site counts. For unexpected skips or errors, save the startup log and build number, then follow [Core instructions](#pg-core) to stop, remove the agent argument and restart.
3. Capture hot methods with [Paper spark](https://docs.papermc.io/paper/profiling/) and compare allocations, GC, mean and P99 MSPT using the [performance guide](#pg-performance). At similar player counts, check path endpoints, collision boundaries, item arrival ticks, piston order, chunk contents, client decoding and event cancellation. Tick costs can differ even at 20 TPS.

### Coverage limits

Unlisted historical and future builds require separate checks. Folia is unsupported. Test modified forks, other bytecode agents, third-party generators and protection plugin combinations on a copy. The main plugin works independently even when Core matches no classes.

[Contents](#pg-toc) · [Read this page](wiki/en/compatibility.md)

---

<a id="pg-performance"></a>

## Performance experiments

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent.

**Scope**　F07 / F09 are conditional paths excluded from the 51. See the [catalog](#pg-directions) for caller and input limitations.

The results distinguish isolated calls using real Paper classes from simulated scheduling and live deployment. No multiplayer load test ran. Results apply to the stated local JVM and inputs.

### Measurements for 7.0

Real implementation classes from Paper 26.4.1 #90 beta, JDK 25.0.5.1, 384 MiB fixed heap. Six fresh JVMs in baseline, Core, Core, baseline, baseline, Core order. Each process warmed up for eight batches, then measured eleven. Each cell reports the median of the three process medians. Per-row checksums matched across all six runs. Raw samples are in `evidence/core/*.cost` and inputs in `verify/MethodCosts.java`.

| Workload | Operations per batch | Baseline ns/op | Core ns/op |
|---|---|---|---|
| F01 Traverse one cuboid | 3,000 | 1,293.67 | 755.10 |
| F07 Count lines | 80,000 | 236.82 | 45.60 |
| F09 Fill and clear 1,024 dynamic entries | 700 | 127,091.00 | 1,547.29 |
| 8 weights, control | 120,000 | 6.93 | 3.79 |
| 16 weights, control | 120,000 | 9.45 | 5.91 |
| F14 Pick from 256 weights | 120,000 | 38.71 | 33.68 |

- F01 visits (−2, 2, 3) through (X, 8, 10), varying X from 5 to 15. F07 mixes CRLF, LF and a Unicode line separator.
- F09 inserts the same object reference repeatedly, then clears the list. This emphasizes repeated front removal. Fixed-size chests take a different path.
- F14 draws reproducible tickets from prebuilt equal-weight tables. Construction is excluded. Binary search starts at 128 entries. The 8- and 16-entry controls still use linear search. Timing differences there cannot be attributed to binary search. Small inputs, JIT and scheduling may affect measurements.
- [Neighbor ordering](#pg-mob7) reduced distance calls from 7,162 to 500 on a fixed synthetic input of 500 candidates. [Pregeneration](#pg-features) at center (0, 0) with square radius 128 covers 66,049 targets and stores just 513 individual edge positions plus a directory and shared table. Order, checkpoints and target count are unchanged.
- No server ran for these measurements. Player latency, TPS and MSPT are unmeasured. See [build and verification](#pg-build) for the scope of endpoint comparisons and synthetic tests.

#### Replaying the 7.0 timing run

Run in a built source tree. Set `PAPER_CP` to the implementation classes, API and dependencies of the same build. This example uses Bash. Use semicolons for classpath separators on Windows. Compare checksums before timings, using multiple fresh processes.

~~~sh
javac -proc:none --release 21 -cp "$PAPER_CP" -d build/probe verify/MethodCosts.java
java -Xms384m -Xmx384m -cp "build/probe:$PAPER_CP" MethodCosts
java -Xms384m -Xmx384m -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/probe:$PAPER_CP" MethodCosts
~~~

### 6.0 archive · Isolated timings with real Paper methods

Paper 26.4.1 #90 beta implementation classes, JDK 25.0.5.1 and a fixed 384 MiB heap. Three fresh JVMs per condition in baseline, Core, Core, baseline, baseline, Core order. Each process warms up eight batches and takes the median of eleven measured batches. The table reports the median of those three process medians. Checksums matched throughout. Raw samples are in `evidence/core/6.0.0/*.cost`.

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

### Semantics and operation counts

| Scenario | Result | Outside this check |
|---|---|---|
| [Sensing](#pg-brainpaths) | 256 synthetic candidates, 3,514 → 256 distance calls, same visibility order | Plugins moving entities |
| [Collisions](#pg-collision) | 100,000 real method cases per endpoint with identical bytes | Live entity piles and movement |
| [Hoppers and redstone](#pg-hopperwire) | Matching digests for 1,024 inventories, 24 insertions and 20,736 dust connections per endpoint with in-memory neighbors and required stack data | Complete circuits and Bukkit events. Conduction branch tested synthetically |
| [Selection](#pg-chunks) | Radius 8 contains 289 square targets, 197 inside the circle and 148 excluding radius 4 | Disk latency and dependent chunks |
| [Packets and sections](#pg-networkio) | Before and after SHA-256 matched within each endpoint build | Real logins, protocol plugins, Anti-Xray and throughput |

### 6.0 archive · Allocations in real classes

Paper 26.4.1 #90 beta runtime classes, JDK 25.0.5.1, separate process per condition, 256 MiB initial and maximum heap, default JIT. The test builds 4,096 inputs from seed 12052026 and warms up with 12 rounds of 250,000 calls. Each of seven measured rounds invokes hashCode 1,000,000 times. The table reports median current-thread allocation. An accumulated hash is published to a volatile field and compared.

| Class | Original bytes per million | Core enabled | Matching checksum |
|---|---|---|---|
| `TextColor` | 40,000,000 | 0 | 91,349,474 |
| `Vec2` | 56,000,000 | 0 | -243,965,130 |

Each condition produced the same seven readings. Zero means no additional thread allocation was observed inside the measured loop. The measurement excludes warm-up, input construction, constant resolution, class loading, other threads and other server work. Actual call frequency and JIT behavior determine any server impact. These results do not cover other classes.

### Repeating the experiment

The source file `verify/Workload.java` needs the corresponding runtime classes and dependencies you are authorized to use. Set `PAPER_CP` to the combined classpath for the actual core, API and dependencies. Run from a built source tree in Bash. On Windows adjust variable syntax and use semicolons as classpath separators.

~~~sh
javac -proc:none -cp "$PAPER_CP" -d build/probe verify/Workload.java
java -Xms256m -Xmx256m -cp "build/probe:$PAPER_CP" Workload color
java -Xms256m -Xmx256m -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/probe:$PAPER_CP" Workload color
~~~

Repeat both java commands with `vec` in place of `color`. Check equal hashes and transformations of 0 before and at least 1 after. The test stops if ThreadMXBean allocation counters are unsupported. See `evidence/core/6.0.0/*.perf` for all seven readings.

### Semantics and scheduling

- `Faces.java` and `VerifyFaces.java` load original and transformed test loops with real server directions and Guava. Each endpoint, 1.21.11 #133 and 26.4.1 #90, passed 49 cases. A synthetic loop created one iterator in 10,000 invocations while the escaping method still returned fresh iterators.
- `HotPathsTest` compares 10,000 field combinations including null, NaN, signed zero and integer boundaries. A reference with side effects tests read order. `StreamsTest` checks short circuiting, custom list fallback and mismatched signatures. Event tests cover dynamic registration, veto, removal and spawn abort.
- `ProbeWindowTest` uses 289 complete targets, next-tick replies and a fixed clock. It finishes in 41 simulated ticks with a peak of 8 probes and 0 actual loads. `ChunkBrokerTest` shares one underlying API request among 64 waiters for the same target. Neither experiment measures disk latency.

### Deployment decision

1. Compare separate identical copies of Paper alone, the plugin alone and the plugin with Core. Then isolate one native option. Keep JVM, plugins, world, population and route constant and reverse the order.
2. Use [Paper spark](https://docs.papermc.io/paper/profiling/) to check relevant methods, allocation rates, GC time, P95/P99 and output. Core counters cannot show invocation frequency. Export reports before restarts because comparisons are in memory.
3. Check machine throughput, event vetoes and wait time. Record inconclusive results when changes stay within baseline variability. Roll back on regressions, lost vetoes or worse tail latency and keep a reproducible fixture. See the [field guide](#pg-fieldguide).

[Contents](#pg-toc) · [Read this page](wiki/en/performance.md)

---

<a id="pg-research"></a>

## Server optimization research and trade-offs

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent. [Lithium’s hopper notes](https://github.com/CaffeineMC/lithium/blob/develop/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md) distinguish failed transfers from comparator side effects. M005 reuses only pure decisions. Reference methods illustrate use cases and do not imply server interception.

Source links pin commits and line ranges. Other branches or Paper builds may already include similar changes. No fork or mod installation is required. The review used public static files and product descriptions. No third-party plugin was run or paid binary inspected for this review.

### Code choices in 7.0

The new `research.tsv` records 30 pinned text files across six projects. The implementation was checked against local Paper classes. Commercial references remain limited to public information.

| Review | Adopted approach | Behavioral boundary |
|---|---|---|
| Leaf, Lithium and Moonrise entity paths | [Ranking, heap cleanup and bit sets](#pg-mob7) | Preserve tie order and collision shapes |
| C2ME, Moonrise and Lithium terrain | [Corner prefixes, sky light words and histograms](#pg-world7) | No third-party native code or changes to seeds and random calls |
| Paper, Leaf and Velocity data paths | [View differences, buffers and tags](#pg-network7) | Compare callback order and full output bytes |
| Lithium, Leaf and Paper collections, maps and ticks | [Local algorithms](#pg-foundation7) | Keep the queue and isolate viewer-specific pixels |

Previous work follows and is excluded from new feature totals.

### Source review for 6.0

The 6.0 research index `research-v6.tsv` lists 43 text snapshots across 12 projects, including commit, path, link and SHA-256. The 5.0 selection of 40 files across seven projects is in `research-v5.tsv`. Repositories can overlap. The reviewed third-party optimizers were studied as text only. Public descriptions of four commercial products do not establish how their private code works.

| Projects | Cost explored | Decision |
|---|---|---|
| Leaf and Lithium | Full sorting, repeated activity work and main-thread search | [Selection, lookup and reconstruction](#pg-brainpaths) preserve cadence and avoid handing a live world to workers |
| Moonrise, Leaf and TAB | Shape traversal, collision caches and player collision rules | [Local geometry work](#pg-collision) avoids reusing stale answers when entities, doors or pistons change shape |
| Paper, Lithium and WildChests | Large inventory scans, failed transfers and custom storage | [Eliminate scans only after proving the result or receiver type](#pg-hopperwire). Preserve cooldowns and custom behavior |
| [Alternate Current](https://github.com/SpaceWalkerRS/alternate-current/blob/556dff5cf130f35a58d43380b51b42a258fde0e9/README.md), Eigencraft and Lithium | Network propagation, redundant updates and repeated reads | A new propagation engine can change update order. [Local decisions](#pg-hopperwire) keep the selected engine |
| Chunky and ViewDistanceTweaks | Selection waste and overlapping player coverage | [Disk, ring and region traversal](#pg-chunks) keep the player view distance independent |
| Paper, Lithium and Leaf | Packed integers and repeated section ID conversions | [Constant shifts and call-local mapping](#pg-networkio) preserve generation, lighting, ticket and persistence paths |
| Velocity, PacketEvents, ProtocolLib and Paper | Fields, framing, interception and per-player changes | [Outbound writes](#pg-networkio) preserve protocol hooks and Anti-Xray. No final packet sharing across players |

Each topic links the source files. Actual Paper methods were also checked against the assumptions. Archived patches describe their pinned revision only. The following research continues from 5.0. Core retains the first three short-circuit cases. See the [feature catalog](#pg-features) for current functionality.

### Three short-circuit loops included in Core

`anyMatch` already stops at the first match. If the third entry matches, both paths call the predicate three times. The rewrite retains the original `invokedynamic` predicate and avoids setting up the sequential stream and terminal operation. Iterators and captures may still allocate, and the JIT may optimize the original path. Site counts cannot predict time saved per tick.

#### Iron golem detection

`GolemSensor.checkForNearbyGolem` reads the existing memory of nearby living entities. The first match ends the loop and the original method updates memory. Empty lists, missing memory and failed matches retain their original branches. The server still determines range, sensing interval and memory lifetime. [Leaf 0123 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0123-Remove-stream-in-GolemSensor.patch#L15-L30)

#### Enchantments and equipment slots

`Enchantment.matchingSlot` checks the slot groups in the current enchantment definition. The predicate captures `EquipmentSlot` and stops on the first match. Fixed stream setup can dominate short lists. Results are never carried across items or data pack reloads. [Leaf 0125 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0125-Remove-stream-in-matchingSlot.patch#L12-L24)

#### Deep sleep checks

Leaf combines counting with the requirement for a deep sleeper. PulseGuard changes only the second `anyMatch` in `SleepStatus.areEnoughDeepSleeping`. Filtering, counting, faux sleeping and percentage thresholds remain with the server in their original order. Reaching the count still requires the server’s real sleep check. [Leaf 0118 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0118-Remove-stream-and-double-iteration-in-enough-deep-sl.patch#L15-L35)

**Scope.** Class fingerprints, method signatures and consecutive instructions must match. Direct iteration is limited to `ArrayList`, selected JDK array-backed and immutable list implementations, two Guava immutable lists and fastutil `ObjectArrayList`. Other lists retain their own `stream()`. The source must remain stable during traversal. Tests use separate loaders to compare sleep fixtures with empty lists, early exits, misses, custom streams and exceptions. Villager and enchantment scenarios still need testing on the target server.

### Block positions and collision candidates

#### Offsets and zero distance

Fixed directions can use coordinate arithmetic, and direction vectors can store their components once. Moonrise calls `immutable()` at zero distance. Returning a mutable input directly could expose later changes. Check whether the target Paper build already inlines this arithmetic before measuring compiled performance. [lithium BlockPosMixin L31](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/BlockPosMixin.java#L31-L56) · [lithium DirectionMixin L16](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/DirectionMixin.java#L16-L42) · [Moonrise BlockPosMixin L18](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BlockPosMixin.java#L18-L46)

#### Lifetime of a random tick position

Leaf reuses a mutable cursor and makes immutable copies at selected cache insertions. Another patch reads the built-in registry directly. A cursor is safe only where it cannot escape. Cache keys, delayed jobs, callbacks and nested ticks may retain it. Registry substitution requires proof that worlds use the same data. [Leaf 0259 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0259-Reduce-optimiseRandomTick-new-BlockPos-instance-crea.patch#L12-L59) · [Leaf 0297 L11](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0297-Avoid-registry-access-lookup-on-every-random-tick.patch#L11-L18)

#### Filtering collisions by section

Lithium reuses the current chunk, skips all-air sections and accounts for protruding shapes. A yes/no query can stop at the first qualifying hit. Moonrise also narrows candidates by hard-collision flags and uses a floating-point tolerance. Ordinary plugins lack the complete section flags and entity index. Wall contact, boats and cross-section movement warrant particular testing. [lithium ChunkAwareBlockCollisionSweeper L90](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/movement/ChunkAwareBlockCollisionSweeper.java#L90-L138) · [lithium LithiumEntityCollisions L41](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/LithiumEntityCollisions.java#L41-L67) · [Moonrise EntityGetterMixin L33](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/EntityGetterMixin.java#L33-L65) · [Moonrise CollisionUtil L48](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/patches/collisions/CollisionUtil.java#L48-L58)

#### Lazy hand and descent state

Some shapes never inspect the held item or descent state. Lithium reads them on demand and stores them in the current collision context. Hand changes, sneaking or callbacks can make a lazy read differ from the construction snapshot. This requires a tightly bounded query lifetime. [lithium EntityCollisionContextMixin L59](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/shapes/lazy_shape_context/EntityCollisionContextMixin.java#L59-L115)

### Pathfinding, sensing and mob caps

#### Path types and neighbor hazards

Lithium separates a block’s path type from its effect on neighbors. A sweep can be skipped when all neighbors lie in one section known to be safe. Shulker boxes can depend on block entities, so unknown cases need a fallback. Purpur’s rail and stonecutter changes demonstrate fork-specific rules. Caching by material alone across worlds can yield wrong paths. [lithium BlockStatePathingCache L9](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/BlockStatePathingCache.java#L9-L20) · [lithium BlockStateBaseMixin L33](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/BlockStateBaseMixin.java#L33-L60) · [lithium WalkNodeEvaluatorMixin L36](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java#L36-L46) · [lithium PathNodeCache L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/PathNodeCache.java#L42-L97) · [Purpur WalkNodeEvaluator L3](https://github.com/PurpurMC/Purpur/blob/9a2b61991edfb47789868397d590a90e1d587ae5/purpur-server/minecraft-patches/sources/net/minecraft/world/level/pathfinder/WalkNodeEvaluator.java.patch#L3-L23)

#### Distance bounds for points of interest

Lithium computes lower bounds for pending sections and the next ring of chunks. A candidate can be returned once it is strictly closer than any unvisited region could be. Ties still depend on height, chunk and ordering. A different equidistant bed or job site can change villager ownership. This requires a complete index and occupancy checks. [lithium NearbyPointOfInterestStream L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L42-L62) · [lithium NearbyPointOfInterestStream L291](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L291-L311) · [lithium NearbyPointOfInterestStream L406](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L406-L423)

#### When sensing can stop early

Existence checks can stop at the first hit. AI that later consumes a full player list needs filtering, distance ordering and every eligible player. Leaf demonstrates both patterns. Mutability, equal-distance ordering and callback counts also matter. [Leaf 0122 L25](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0122-Remove-stream-in-PlayerSensor.patch#L25-L58) · [Leaf 0129 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0129-Remove-stream-in-MobSensor.patch#L16-L27)

#### Per-player mob caps and tracking lists

Leaf reuses same-world chunk data within a spawn pass but rereads the player tracker because callbacks may replace it between categories. Moonrise indexes objects by identity and fills removed slots with the last element. This avoids shifting the tail but needs another index and changes ordering. Ordered logic cannot adopt it directly. [Leaf 0315 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0315-Reuse-chunk-data-for-per-player-mob-caps.patch#L15-L45) · [Moonrise ReferenceList L43](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/common/list/ReferenceList.java#L43-L73)

### Items, recipes and allocation

#### Inventory traversal and menu synchronization

Leaf uses indexed loops for selected inventory scans and resets a shared item-copy supplier for menu listeners and remote synchronization. Fixed-size random-access lists suit indexed reads. A listener that reenters the menu or changes items may overwrite a shared supplier. Tests must compare client display, server stacks and event arguments. [Leaf 0166 L31](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0166-Remove-iterators-from-Inventory.patch#L31-L69) · [Leaf 0265 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0265-Reduce-AbstractContainerMenu-allocations.patch#L16-L29)

#### Exact recipe matches and deduplication

Paper distinguishes ordinary items from exact matches that also compare components. An older Forge branch in ModernFix interns equivalent ingredient values using custom equality. The transferable idea is to narrow candidates and then verify. Material names or hashes alone may substitute items with different components. Recipe registration, removal and data pack reloads must invalidate any index. [Paper 0030 L21](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L21-L77) · [Paper 0030 L389](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L389-L410) · [ModernFix IngredientValueDeduplicator L46](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/forge/recipe/IngredientValueDeduplicator.java#L46-L110)

#### Empty arrays, stationary vectors and blast resistance

Leaf addresses repeated zero-length arrays, stationary velocity vectors and unchanged blast resistance wrappers. The sharing conditions differ. Even empty arrays have observable identity, floating-point calculations may involve signed zero or non-finite values, and the explosion source callback must still run. Each substitution needs its own equivalence check. [Leaf 0039 L42](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0039-Reduce-array-allocations.patch#L42-L94) · [Leaf 0286 L10](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0286-reduce-computeSpeed-Vec3-allocations.patch#L10-L18) · [Leaf 0041 L35](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0041-Reduce-lambda-and-Optional-allocation-in-EntityBased.patch#L35-L47)

#### Data upgrades and error reporting

ModernFix returns unchanged data when no upgrade is required and defers fixer setup until an upgrade or schema lookup. Some startup cost moves to first use. A separate patch shortens recipe reload error output. The former needs first-load tests on older saves, and the latter can hide diagnostic stack traces. Neither demonstrates faster ordinary gameplay ticks. [ModernFix LazyDataFixer L22](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/dfu/LazyDataFixer.java#L22-L45) · [ModernFix RecipeManagerMixin L8](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/common/mixin/perf/datapack_reload_exceptions/RecipeManagerMixin.java#L8-L15)

### Chunk requests, saves and outbound packets

#### Recent requests and chunk tickets

Lithium packs position and requested status into a compact key, scans a small recent-request cache and attempts to avoid redundant tickets of sufficient level in the same tick. An absent result cannot satisfy a request that must create the chunk. Status, thread, world and ticket lifetime matter. A plugin’s persistent coordinate map cannot replace the ticket system. [lithium ServerChunkCacheMixin L21](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L21-L27) · [lithium ServerChunkCacheMixin L74](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L74-L116)

#### Heightmaps and client chunk packets

Leaf collects client-visible heightmaps in an `EnumMap` while retaining the backing-array clone. Paper also sanitizes block entity NBT before sending. Copies isolate packets from later world changes. Cross-player packet sharing would need to account for anti-xray views, recipient permissions, lighting revisions and plugin edits. Sharing final bytes blindly can deliver incorrect data. [Leaf 0308 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0308-Optimize-chunk-packet-construction.patch#L16-L43) · [Paper ClientboundLevelChunkPacketData L12](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java.patch#L12-L19)

#### Block break progress and network flushing

Leaf reuses a block break progress packet while checking each recipient separately. Paper’s connection layer also handles readiness, extra packets, ordering and flush consolidation. Shared objects can reduce construction work while per-player bytes still need separate measurement. A packet listener that mutates a shared object may affect the next recipient. [Leaf 0056 L24](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0056-Reduce-block-destruction-packet-allocations.patch#L24-L46) · [Paper 0005 L57](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L57-L80) · [Paper 0005 L380](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L380-L394)

#### Save serialization and read-back validation

C2ME pre-encodes common NBT field names, manages off-heap buffers in a dedicated writer and offers optional read-back checks. Lower heap allocation brings costs for growth, release and error handling. Successful parsing still requires semantic comparison of block entities, scheduled ticks and world versions. Paper’s save format and writer remain untouched. [C2ME-fabric ChunkDataSerializer L88](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/ChunkDataSerializer.java#L88-L113) · [C2ME-fabric NbtWriter L49](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L49-L65) · [C2ME-fabric NbtWriter L533](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L533-L544) · [C2ME-fabric ValidationUtils L32](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/utils/ValidationUtils.java#L32-L50)

### Publicly described commercial approaches

Product pages describe advertised behavior. They cannot verify internal cache keys, locking, compatibility or speedup claims. The four examples below are comparisons only. No product code has been imported.

| Product | Public description | Behavior and cost to check |
|---|---|---|
| [CryoHoppers](https://builtbybit.com/resources/cryohoppers-ultra-fast-hoppers.114141/) | Batch transfers and direct movement along hopper chains to the destination. | Fewer intermediate transfers can change comparator signals, diversion and arrival ticks. Measure time per thousand items and intermediate slots. |
| [ProHopper](https://builtbybit.com/resources/prohopper-folia-support.82057/) | Server-wide hopper transfer interval changes. | Shorter intervals can increase work per second. Record throughput and CPU cost per item together. |
| [Custom Hopper](https://builtbybit.com/resources/custom-hopper-next-gen-collection.70524/) | Timed or instant collection across a chunk. | Dropped items may live for less time, while range and pickup priority change. Check water-based sorting and player pickup. |
| [VisibilityFirewall](https://builtbybit.com/resources/visibilityfirewall-anti-xray-anti-es.142310/) | Filters outgoing world and entity data based on direction and occlusion. | Visibility can differ by recipient. Testing occlusion and restoring visibility also cost CPU. Measure traffic and server time separately. |

### How to verify that less work is done

1. Keep the Paper build, Java options, plugins and world copy fixed. Change only the component under test, warm up, then alternate repeated runs. Check which sites actually matched when using Core.
2. For villagers record sensor calls, hit positions and memory. For enchantments compare each slot result. For sleep cover real sleepers, faux sleepers and mixed groups. Investigate any behavior change first.
3. At equal workload compare thread CPU time, allocated bytes, GC pauses and median and 95th-percentile tick time. For networking record recipients, encoded bytes and packet count separately.
4. Separate misses, empty lists, first hits and last hits. If the JIT already removed the original allocation, the rewrite may have no measurable benefit. Bytecode verification and live performance are separate findings.

[Contents](#pg-toc) · [Read this page](wiki/en/research.md)

---

<a id="pg-faq"></a>

## Troubleshooting and removal

7.1 adds [200 callable operations and selective activation](#pg-compute). The service starts disabled. Existing 7.0 functionality remains independent.

Record the Paper build, Java version, plugin version and last change. Preserve the first full stack trace. Repeated hot reloads can hide the original error.

### Why is the difference small?

A fresh install leaves simulation intact. It starts no generation task and freezes no entities. Core needs a separate startup option and can help only when matched code runs. Database, network or unrelated plugin bottlenecks may dominate. Follow the [comparison guide](#pg-compatibility).

### Startup fails or no sites are active

- Check Java, file names and the working directory. Put the agent option before `-jar`. Quote the entire option if the path contains spaces. Remove it if Core is missing.
- If `/pulse core` cannot detect the agent, check the actual JVM arguments and log. Some classes load only after a world or mechanism becomes active.
- A mismatch leaves the original class intact. Never replace hashes by hand. Check the matrix and duplicate agents. For `VerifyError`, `ClassFormatError`, `LinkageError` or unusual event behavior, remove the agent argument, restart and repeat the test.

### How do I isolate a Core change?

Keep `-javaagent:PulseGuard-Core-7.0.0.jar` and add `-Dpulseguard.core.disable=path,collision,mob` before `-jar`. Restart and check `/pulse core` for the path, collision and mob exclusions. Valid names are `ai`, `path`, `collision`, `hopper`, `wire`, `chunk`, `packet`, `mob`, `world`, `network` and `foundation`. Narrow the comparison to one group at a time with the same world, plugins and actions.

- A disabled group retains each matching class in full. Other site counts in that class can also decrease. Exclusion counts increase only as matching classes load. Generic changes in other classes can still apply with all eleven groups excluded.
- If the log shows `Unknown disabled group`, the invalid name left Core inactive for this launch. Fix the spelling or remove `-Dpulseguard.core.disable=…` and restart. Neither `/pulse reload` nor `observe` reloads the JVM agent. See [startup switches](#pg-config).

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

<a id="pg-build"></a>

## Build and verification

Use the PulseGuard directory in the source archive as the project root. Requirements are JDK 25, Gradle 9.9.4 and Python 3.10 or later. Tests use JUnit and MockBukkit. The first build needs Maven Central and PaperMC. Normal installation only requires the compiled JARs.

### Build commands

~~~sh
gradle clean test jar coreClasses verifyExample
python verify/pack_core.py
python verify/check.py --jar build/libs/PulseGuard-7.1.0.jar
python verify/generate_compute.py --check
python verify/build_compute_pages.py --check
python verify/build_wiki.py wiki Wiki.html
python verify/build_readme.py wiki .
python verify/check_directions.py
~~~

- `build/libs/PulseGuard-7.1.0.jar` is the plugin and offline tool. `build/libs/PulseGuard-Core-7.0.0.jar` is optional. Packaging verifies the pinned digests of ASM, ASM Tree and ASM Analysis 9.9.1 from the Gradle cache and relocates them into a private namespace. The BSD notice is included.
- `verify/check.py` verifies pinned API and compilation dependencies and compares the plugin class by class. It does not check running worlds. Different compiler or dependency versions can affect fingerprints.
- `verify/build_wiki.py` turns paired Markdown files into one bilingual HTML file. Keep matching file names, heading levels and order across translations. Page order comes from `wiki/order.txt`.

### Reviewing Core changes

`src/core` contains the transformer and input/output fingerprints. Maintainers can use `verify/Inspect.java` to analyze local Paper core classes after reviewing the targeted code. `verify/Linkage.java` loads the listed classes in a separate JVM. This requires a legally obtained, verified Paper runtime and dependencies. The API or launcher alone is insufficient. No Minecraft, Paper server or other plugin artifacts are distributed.

`evidence/core` lists classes, methods, enum or event types, and JVM results for each build. Review control flow, locals, exceptions, stack maps, dynamic listeners and class loaders. Repeat tests with real plugin combinations. Changing fingerprints alone is insufficient to qualify a new build.

### Project scope and attribution

The plugin, Core, offline tool and Wiki can be inspected independently. They use [Java Instrumentation](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/package-summary.html), the [Paper API](https://jd.papermc.io/paper/) and [ASM](https://asm.ow2.io/). Synthetic test classes are excluded from the release JARs. This is an independent project with no official affiliation to Mojang, Microsoft or PaperMC.

### Synchronize Markdown and verify outputs

Edit the paired wiki pages, run both documentation scripts and check README, REFERENCE, OPERATIONS, TECHNICAL, CHANGELOG and their translations. README contains all topics. The handbooks collect relevant subsets. The source archive includes file-level references in evidence/research.tsv. See [allocation experiments](#pg-performance).

### Replaying implementation checks

Set `PAPER_CP` to a matching Paper implementation, API and runtime dependency classpath. This Unix-like shell example compares two binary outputs in a temporary directory. Windows uses a semicolon as classpath separator. Compare within a single build and dependency set.

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none --release 21 -cp "$PAPER_CP" -d "$probe_dir" verify/CodecProbe.java verify/TestPaths.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/plain.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/core.bin"
cmp "$probe_dir/plain.bin" "$probe_dir/core.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" TestPaths
~~~

`CodecProbe` should move from `packet=0 chunk=0` to `packet=4 chunk=2`. `TestPaths` should show 12 checks and one path transformation. Run it again without the agent as well. See [geometry checks](#pg-collision) for `GeometryProbe` and [timing and allocation](#pg-performance) for `Costs` and `Workload`. On Windows run `verify/hopperwire/Compare.ps1 -PaperClasspath $env:PAPER_CP -CoreJar build/libs/PulseGuard-Core-7.0.0.jar`. Separate JVMs compare digests using in-memory blocks and containers without a world.

In `evidence/core` see `.check` for linkage, `.probe` for binary comparisons, `.paths` for node checks, `.cost` for timings and `*-hopper.compare` for the inventory and dust fixtures. These programs run separately from the plugin.

### Auditing the 51 entries

`verify/check_directions.py` checks 51 unique IDs in both Wiki languages and READMEs, deduplicates the inspected sites by ID and checks JVM linkage counts per build. Plugin tests cover P01–P03, P05 and P06 through merge order, pregeneration coordinates and resume points, cancellation and slot reuse, decorations and player rotation. The script verifies consistency of recorded evidence. Repeating bytecode checks requires matching server classes.

| Program | Isolated runtime class comparisons |
|---|---|
| `MobProbe` | 101,365 cases at each endpoint. See [entities](#pg-mob7) for inputs and mocked world state |
| `ProbeWorld` | 12 groups including 80,000 biome coordinates. W12 is absent on the old endpoint. See [world](#pg-world7) |
| `NetworkProbe` | 2,048 views, 195 ASCII cases, 131,072 enum cases and 512 NBT groups per endpoint. Another 65,536 rectangles on the newer one. See [network](#pg-network7) |
| `FoundationProbe` | 945 cuboids, 150,000 numeric and color inputs, 10,000 text cases, 5,000 queue cases and 5,806 weighted tickets, among others. Map pixels use synthetic tests. See [foundations](#pg-foundation7) |

Check the transformation counters as well as the matching outputs in `evidence/core/*-MobProbe.compare`, `*-ProbeWorld.compare` and `*.probe`. These checks did not start the Paper main loop. See [measurements](#pg-performance) for `MethodCosts` parameters, warmup and raw samples.

#### Static caller inspection

Use the project's ASM 9.9.1 dependency. In Bash set `ASM_JAR` to the ASM core library, `PAPER_IMPL` to the verified implementation JAR and `API_ID` to the api field in `evidence/core/release-report.json`. The program only parses bytes. Counts group overloads by name and may include interface dispatch that never executes. Reflection and external plugin calls are absent.

~~~sh
javac -proc:none --release 21 -cp "$ASM_JAR" -d build/probe verify/Callers.java
java -cp "build/probe:$ASM_JAR" Callers "$PAPER_IMPL" "evidence/core/$API_ID.txt"
~~~

### Offline verification for 7.1

`gradle verifyCompute` runs all four groups. `gradle verifyExample` compiles the example and compares 800 seeded inputs with the fallback. Service tests also cover bad settings, mismatches, registration, removal and rejection across 200 methods after close. Use `build/libs/PulseGuard-Checks-7.1.0.jar` offline only. The optional example is in `build/examples`. Keep the verifier outside plugins.

`evidence/compute/catalog.tsv` records 200 IDs, methods, both languages and reference methods. Edit the kernels and tests first, then run `python verify/generate_compute.py` and `python verify/build_compute_pages.py` before rebuilding the books. Repeat the measurements below from a built source checkout. On Windows use a semicolon for classpath separation.

~~~sh
java -ea -Xmx384m -jar build/libs/PulseGuard-Checks-7.1.0.jar build/libs/PulseGuard-7.1.0.jar M002,E017,W003,N014
java -ea -Xms384m -Xmx384m -cp "build/libs/PulseGuard-7.1.0.jar:build/libs/PulseGuard-Checks-7.1.0.jar" io.pulseguard.lab.WorldBench
~~~

[Contents](#pg-toc) · [Read this page](wiki/en/build.md)

---

<a id="pg-changelog"></a>

## Release notes and upgrades

### 7.1.0

- [200 compute operations](#pg-compute) are available through the main plugin service. All are disabled by default. The example uses four. Others require integrations. Existing configuration and Core 7.0.0 startup options remain valid.
- Adds a separate verifier and read-only example. Only the main plugin is required under plugins. Restart after refreshing or removing optional compute arguments.

#### Upgrading to 7.0

7.0.0 keeps the 4.x through 6.x single settings file and commands. Upgrades retain existing interventions. Keep old JARs, launch arguments and configuration backups. Test with a world copy first.

### 7.0.0

- [51 new server optimizations](#pg-directions), with 50 or 51 per checked build. P01–P03, P05 and P06 run in the plugin. Offline P04 and eight conditional changes are listed separately. No added profiles or continuous monitoring tasks.
- 13 [entity and path](#pg-mob7), 9 [world and section](#pg-world7), 12 [packet and encoding](#pg-network7) and 12 [common algorithm](#pg-foundation7) optimizations. Each new group can be excluded at startup.
- Upgrade the plugin and Core together, retaining `settings.yml` and checkpoints. Test tracking edges, maps, mob behavior, item totals and generation on a copy. See [rollback](#pg-core).
- [Measurements](#pg-performance) separate new results and historical evidence, including microbenchmarks, skipped classes and replay tools.

### 6.0.0

- [Entity AI and paths](#pg-brainpaths) add on-demand visible item selection, single activity lookup and linear reconstruction. [Collision](#pg-collision) reduces rejected projection work, redundant boolean sweep searches and temporary vectors.
- [Hoppers and redstone](#pg-hopperwire) gain early mixed-slot returns, receiver scan elimination, conductor reuse and dust shape reuse.
- [Section and protocol code](#pg-networkio) adds packed extraction, ID reuse, wide writes, length calculation and bitset copy elimination. `/pulse core` reports seven new groups with startup exclusions.
- [Pregeneration](#pg-chunks) gains `circle` and `ring`. The round `PG6D` checkpoint requires 6.0 or later. Complete or separately back up the task before downgrading. Square checkpoints remain compatible.
- Both language editions, the offline Wiki, verification programs and [benchmark records](#pg-performance) are updated.

### 5.0.0

- Core expands from 38–39 to 104–110 sites per build. Adds 32–36 horizontal loops, 26 empty-handler branches, 5–6 object hash methods and 3 short-circuit queries. `/pulse core` separates the five counters.
- The plugin registers individual drop sources. Disabling merge statistics removes item and XP listeners. Farm interventions subscribe according to limits. Disabling farms releases the path and activity indexes. Idle path control alone avoids the chunk heat table.
- Native settings expand from five to nine with `threshold`, `compression`, `palette` and `usercache`. New `regions` command reads a sample of region metadata. Map palette and name cache settings support two schema locations.
- README contains the full catalog, commands, settings, method coverage, experiments and research. Separate handbooks and twelve operator cases are included. Both languages share offline search, theme switching and copy controls. Plugin and CLI messages remain in Chinese.

### 4.x and earlier

4.0 introduced optional Core, read-only enum reuse, empty path and spawn event guards, unified settings.yml and region probe lookahead. It retired profile switching. Versions 1.x–3.x migrate effective legacy values on first load. See [configuration and migration](#pg-config).

### Upgrade steps

1. Save pre-generation and export reports to keep. Stop Paper, back up worlds and settings, move the old plugin out of plugins and install the 7.0.0 plugin.
2. If using Core, replace its file and argument together. Avoid loading two versions. Remove the argument to opt out. Keep `settings.yml` and check active modules.
3. Start normally and check `/pulse status`, `/pulse core` and `/pulse worlds`. Verify machines, protections, travel and output using the [field guide](#pg-fieldguide). Disable Core first if issues appear.
4. Stop the server to revert binaries. Native settings and frozen decor require separate reversals. Generated terrain survives restarts. See [uninstall](#pg-faq).

[Contents](#pg-toc) · [Read this page](wiki/en/changelog.md)

---
