# 200 compute operations in 7.1
[简体中文](../zh-CN/compute.md) · [English](../en/compute.md)

**All 200 start disabled.** The main plugin exposes `ComputeEngine`. A consuming plugin replaces its own scans, sorts, planning or encoding with selected methods. Only an explicit caller using verified, enabled operations changes that workload. Servers without callers can leave the service off. No new Paper methods are patched automatically.

| Group | Count | Examples |
|---|---|---|
| [E001–E050 Entities](entityops.md) | 50 | Shared routes, memory filters, targeting, villages and trading |
| [W001–W050 Worlds](worldops.md) | 50 | Chunk demand, dependencies, palettes, structures and lighting previews |
| [N001–N050 Networking](networkops.md) | 50 | Codecs, audience differences, NBT, registries, recipes and interfaces |
| [M001–M050 Machines](machineops.md) | 50 | Transfers, ingredient matching, steady circuits, collision batches and fluids |

Three-digit IDs identify the 7.1 service. Two-digit IDs like M02 refer to [previously integrated 7.0 changes](directions.md). Counts remain separate. The service needs no Core. The startup agent remains at 7.0.0. Related class and method names in Paper 26.4.1 #90 are context only.

## Trying the four example integrations

1. Keep backups of your world, plugins and settings. Stop a staging copy, replace the main plugin with `plugins/PulseGuard-7.1.0.jar` and leave `PulseGuard-Checks-7.1.0.jar` in the server root. The verifier executes the supplied JAR. Use only trusted project artifacts.
2. Optionally copy `examples/PulseGuardComputeExample.jar` into `plugins` on staging. The player command `/pgsnapshot` requires `pgexample.snapshot`, defaulting to OP. Record fallback output before enabling the service.
3. Run this command offline from the server root using the server's Java version. It checks all 200 operations. Only after success does it print an argument for the requested IDs.

~~~sh
java -ea -Xmx384m -jar PulseGuard-Checks-7.1.0.jar plugins/PulseGuard-7.1.0.jar M002,E017,W003,N014
~~~

4. Put the complete printed `-Dpulseguard.compute=…` before `-jar`. Restart and confirm four operations registered. Repeat on stable inputs. M002 estimates space for an extra stack, E017 finds the nearest players by mode, W003 finds complete neighborhoods of loaded chunks and N014 selects nearby players. The example checks world and visibility, moves no items and forces no chunk loads. The remaining 196 require explicit consumers.
5. Replace the final argument with a comma-separated list of uppercase IDs or `all`. Start with the IDs your plugin uses. The verification value binds the exact JAR, Java feature release and selection. Generate a fresh value after any change. Stale, malformed or duplicate selections leave the service off while the plugin continues to run. This checks configuration freshness, not authenticity. If a loader rewrites the JAR, check the actual file and [mapping documentation](https://docs.papermc.io/paper/dev/userdev/).
6. Never retain old arguments after failed verification. Remove the compute argument and restart to disable. Old service references reject subsequent calls. `/pulse reload` does not toggle it. Core has its [own rollback](core.md).

## Integration for plugin authors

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

## Isolated comparisons

JDK 25.0.5.1, fixed 384 MiB heap. Three processes, six warmup rounds and eleven alternating measurements each. Median of process medians including allocation and checksums. Excludes snapshot collection and service lookup. See `evidence/compute/world-*.txt` for readings.

| Scenario | Reference ns/op | Kernel ns/op |
|---|---|---|
| W001 · 192² chunks, 4 requests | 101,321.9 | 107,268.8 |
| W001 · Same area, 512 requests | 349,903.1 | 85,396.9 |
| W012 · 16,384 silent snapshot writes | 641,516.7 | 67,400.0 |
| W029 · 96² grid, 128 targets | 1,612,837.5 | 186,987.5 |

**Sparse W001 was slower** because the grid scan outweighed the saving. Use W012 only where intermediate writes are unobservable. Never coalesce redstone events with it. The remaining 197 operations have no individual timings. See [build and replay](build.md) and [previous measurements](performance.md).
