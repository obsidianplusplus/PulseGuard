# Administration and performance diagnosis
[简体中文](../zh-CN/admin.md) · [English](../en/admin.md)

Use `/pulse` or its alias `/pulseguard`. Commands require `pulseguard.admin`, granted to operators by default. The console can run queries and start recordings. The panel, action bar, on-site decoration tools and self-teleport require an online player. Examples use in-game syntax.

## What to do during a slowdown

1. Check `/pulse status` and `/pulse history`. After startup or a reload, allow 200 ticks for warmup. Look for sustained high tick times or isolated spikes.
2. Compare `/pulse doctor` and `/pulse incidents` with chunk activity, heap usage, GC and load changes around the same time.
3. Run `/pulse trace start 60` as you reproduce the problem. Repeat the same route, machine cycle or farm activity. Use `/pulse trace status` to find frequently sampled calls.
4. Save a snapshot with `/pulse report` before changing settings or reloading. Make one change and use the two-run procedure below to check the result.

## Panel and action bar

- `/pulse panel` opens a read-only menu with 12 entries. Hover for a snapshot taken when the panel opened. Clicking closes it and prints current details in chat. Clicking does not change settings or start a recording.
- `/pulse watch` toggles your action bar. After warmup it updates every 100 ticks with the load band, mean MSPT, P95, P99 and heap use. Logging out ends the subscription.
- `/pulse help` lists commands. Use `/pulse status` for a console overview.

MSPT measures milliseconds per game tick. At 20 TPS the budget is about 50 ms per tick. P95 means roughly 95% of sampled ticks took that long or less. When the mean looks stable but P99 or the peak is high, try to reproduce a short stall. Tick-based windows span more real time as TPS falls.

## Common queries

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
| `/pulse core` | Optional [Core](core.md) status, transformed sites, fingerprint skips and errors. These are class-load counts. They cannot measure how often the changed code ran or how much time it saved. |
| `/pulse engine` | Show the command for a read-only offline settings preview and whether the server supports asynchronous generation-state queries. This command leaves server files untouched. |

## Locate a busy chunk

`/pulse hot` shows up to 10 chunk and event-type pairs. It uses the last complete 200-tick window unless that whole window was empty, in which case it uses the current window. Filter by type with commands such as `/pulse hot piston`. Coordinates are chunk X/Z. High event counts alone cannot establish CPU cost.

| Type | Collection settings |
|---|---|
| `chunks`, `natural`, `spawner`, `piston`, `tnt`, `firework` | `telemetry.events` enables this group. An individual chunk limit also registers its required listener. Spawns use `limits.mob-types`. TNT covers redstone ignition and fireworks cover dispenser launches. |
| `redstone`, `drops`, `hopper` | Use `telemetry.redstone`, `telemetry.drops` and `telemetry.hopper` respectively. Hoppers count inventory searches. Enabling machine observation alone does not enable these chunk counters. |

Fresh installs leave these counters off. Edit [settings.yml](config.md), run `/pulse reload`, then reproduce the workload. For example, set only `telemetry.redstone` to `true` to investigate redstone and check `/pulse hot redstone`. Disable that listener again when finished.

Players can use `/pulse inspect` for the current chunk. From the console, try `/pulse inspect world -20 31`. Divide block coordinates by 16 and round down. Block X = −310 falls in chunk X = −20. This command checks one already-loaded chunk only when its entities are ready. It prints a total and the eight most numerous entity types. Successful inspections share a three-second server-wide cooldown.

## Sample slow ticks

`/pulse trace start` defaults to 60 seconds. Choose 10 to 300 seconds of wall time. Only one session can run at a time. `/pulse trace status` shows the current or last session, and `/pulse trace stop` ends the recording early and prints results.

The background sampler waits about 25 ms between checks. It reads the main thread stack only once the active tick has lasted at least `diagnostics.trace-after-ms`, which defaults to 75 ms. It tracks up to 256 distinct labels and shows the eight most frequent. Labels contain class and method names. The sampler does not record arguments or chat.

A long stall can appear in multiple samples, while a short spike can fall between checks. Use these locations to guide further profiling. If you need a full call tree, record the same workload with Paper's spark profiler. Keep sampling conditions consistent across performance comparisons.

## Compare two runs

1. Choose one [optional control](gameplay.md). Set `mode` to `observe` in the file, enable the control and reload. Once load stabilizes, run `/pulse bench a 120`.
2. Confirm A is complete with `/pulse bench status`. Run `/pulse mode adaptive`, allow the control to reach its trigger conditions and use the module query to confirm that an adjustment actually happened.
3. Reproduce the same player count, movement, machine inputs and duration. Run `/pulse bench b` and wait for it to finish. Use `/pulse bench` to see both results and B − A.
4. Export the report before deciding whether to keep the change. Use `/pulse mode observe` to end the temporary intervention. Edit the file to make a persistent change.

A accepts 10 to 600 seconds and defaults to 120. The duration is converted at 20 ticks per second. A value of 120 means 2,400 valid ticks. B reuses A's tick count. Neither run changes modes automatically. Results include mean player count, mean tick time, P95, P99 and the fraction of ticks over 50 ms. Negative time differences mean lower tick times. Share differences use percentage points. Compare item output, arrival times and player experience too.

`/pulse bench cancel`, changing modes or a successful reload cancels the active run. Completed results stay in memory. Completing a new A clears the old B. To compare Core or offline changes across restarts, export separate reports for each run. Caches, storage state and player activity can all affect the result.

## Save reports and roll back

`/pulse report` takes a main-thread snapshot and writes `plugins/PulseGuard/reports/pulse-<timestamp-in-ms>.html` in the background. Check the server log for completion after the queue confirmation. Exports share a 10-second cooldown with one writer at a time. Each report includes up to 360 sample windows and module summaries. Open the file offline. PulseGuard does not upload or rotate old reports.

**Check sensitive information before sharing.** Reports may contain world names, chunk and machine coordinates, pre-generation boundaries, player counts, plugin classes and call sites. Redact a copy before posting publicly.

`/pulse mode observe` stops optional event interventions and attempts to restore world settings, player send distances and monster spawn intervals. Verify with `/pulse worlds` and `/pulse network`. Temporary modes are in memory only. `/pulse reload` reads the file again, restarts warmup, clears recent load history and trace results, and retains the pre-generation job on success.

Separate administrator actions have their own controls. Use `/pulse pregen pause` or `/pulse pregen stop` for [chunk jobs](chunks.md). `/pulse travel world -310 90 509` takes block coordinates, as described in [travel and chunk preparation](travel.md). `/pulse decor preview` inspects the current chunk. `/pulse decor freeze` makes a persistent change to eligible static armor stands. Run `/pulse decor thaw` in each affected chunk before removing the plugin. Mode changes also leave Core and offline settings in place.

[Wiki home](home.md)
