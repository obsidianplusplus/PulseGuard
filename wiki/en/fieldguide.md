# Server operator's validation guide
[简体中文](../zh-CN/fieldguide.md) · [English](../en/fieldguide.md)

Start with a problem you can reproduce. Change one thing at a time and measure what players actually accomplish. Count items delivered by a sorter or time how long terrain takes to appear on a flight route. A lower average MSPT cannot justify lost items, slower arrivals or a broken protection rule.

## Establish a repeatable baseline

1. Copy the world, settings and plugins to an isolated test server. Keep an untouched backup. Fix the Paper build, Java arguments, player count, route, time of day and machine input. Use separate ports and storage so test plugins cannot write to production databases.
2. The in-game commands below require `pulseguard.admin`. Substitute your actual `world`, coordinates and UUIDs. Record `/pulse status`, `/pulse worlds` and `/pulse core`. After startup or a reload, wait at least 200 valid ticks and let the workload stabilize. `/pulse reload` reads plugin settings. A successful reload restarts warmup and cancels a trial in progress.
3. With the current settings, run `/pulse bench a 120` and repeat the planned workload. Confirm completion with `/pulse bench status`. Run `/pulse report` and wait for the log to confirm the write. The argument 120 gives 2,400 valid ticks. At low TPS this takes longer, so record elapsed time too.
4. Within the same server process, wait for A to finish, change one condition and let it take effect. Run `/pulse bench b` and repeat the workload. Read B − A and average player counts in `/pulse bench`. Mean, P95 and P99 are in milliseconds. The difference in the share of ticks over 50 ms is in percentage points. The command leaves the mode unchanged. Repeat a trial interrupted by a mode change, reload or large population shift.
5. **For changes requiring a restart**, run `/pulse bench a 120` separately on each boot and label the two exported reports. A previous process's A cannot be used for B. Compare cold loads and warm-cache repeats separately. Reverse the test order if possible. Record the result as inconclusive if the apparent gain is smaller than the variation between repeats.

Run `plan`, `regions`, `apply` and `undo` from the server root. Before using `--offline`, make a backup, shut down cleanly and disable automatic restarts. The flag records your confirmation. The tool cannot check for running servers or stop them. Test only changes offered by `plan`. Skip existing custom values and settings already at the proposed value.

## 01　Everyone freezes briefly despite a healthy average

1. Run `/pulse history`, `/pulse incidents` and `/pulse doctor`. Note the wall-clock time of the stall and what players were doing. Check `/pulse chunks` for matching bursts of terrain generation or repeated loads.
2. Before reproducing the issue, run `/pulse trace start 60`. Repeat the action, check `/pulse trace status` and save the evidence with `/pulse report`. Sampling uses real time. By default it checks the main thread only once a tick has run for at least 75 ms. A single long stall may yield multiple samples.
3. **Check** whether the same call site keeps appearing. If so, test that workload next. For an empty trace, check spike duration and sampling times before ruling out networking or storage. Keep sampling conditions equal between trials.
4. **Stop** with `/pulse trace stop` if sampling itself raises P99. Repeat without sampling. Run a fixed pulse sequence through a machine and compare inputs and outputs to rule out a stopped machine or departing players as the reason for recovery.

## 02　Elytra flights slow down over new terrain

1. Fix the starting point, speed and route on a world copy. Use `/pulse chunks` to distinguish new chunks from loads. Check API availability with `/pulse engine`. For a fully generated route, start with section 04 or 05.
2. Take another identical starting copy. During a quiet period, run `/pulse pregen region world 0 0 8`. The center and radius use **chunk coordinates**. The example covers 17 × 17 targets and must fit entirely inside the border. For an almost empty map use `/pulse pregen fresh world 0 0 8` instead. Choose one command.
3. **Check** `/pulse pregen status` and `/pulse chunks`. Load-related waits are expected. Skips for loaded chunks and fully generated status do not submit additional load requests. After completion, restart as in the baseline and fly the same route. Compare new chunks, time to visible terrain, P99, file growth, generated structures and terrain seams.
4. **Stop** with `/pulse pregen pause` if spikes worsen, players are affected or free disk space gets low. Use `/pulse pregen save` to resume later or `/pulse pregen stop` to abandon the task. Submitted work can still finish. Restore the original copy to undo generated terrain. Observation mode leaves manual tasks running.

## 03　Several administrators teleport to one base slowly

1. Pick a safe, already generated destination that is currently unloaded. Verify full ground, air at foot and head height, border and elevation. Record the chunk preparation counters in `/pulse status`.
2. Have two administrators run `/pulse travel world -310 90 509` in game at nearly the same time. Stay still while waiting. These are **block coordinates** in chunk (-20, 31). Read `/pulse status` again after arriving.
3. **Check** for coalesced requests if the first read was still pending. An already loaded target increases memory hits. Verify each arrival time, position, facing direction and teleport protection. Separately test moving while a request is still pending and confirm cancellation.
4. **Stop** using this command and return to the previous workflow if timeouts or rejections increase, another plugin changes destinations unexpectedly or permission checks differ. Coalescing counts cannot establish the number of physical disk reads saved. Vanilla `/tp` and plugins outside the API do not join these requests.

## 04　Storage gets busy during saves or repeated region crossings

1. Record save time, disk traffic, open handles and CPU along one route. After shutdown use the actual world directory in the following commands. The second samples headers only.

```sh
java -jar plugins/PulseGuard-7.1.0.jar plan
java -jar plugins/PulseGuard-7.1.0.jar regions world/region --offline
```

2. If compression is expensive, Deflate records are common and your map tools are compatible, test `java -jar plugins/PulseGuard-7.1.0.jar apply lz4 --offline`. If repeated opens dominate and handle limits permit, separately test `java -jar plugins/PulseGuard-7.1.0.jar apply cache --offline`.
3. **Check** the same number of chunk edits and a clean save. After restart verify blocks, containers, entities and backup readability. LZ4 gradually affects newly written records. Compare save latency against disk growth, or file open and close counts against resident memory. Unreferenced sectors in the sample cannot be counted as reclaimable capacity.
4. **Revert** if space runs out quickly, handles approach the limit, loading fails or latency increases. Stop the server and run `java -jar plugins/PulseGuard-7.1.0.jar undo lz4 --offline`. Replace `lz4` with `cache` for the file cache trial. Undoing LZ4 affects future writes only. Use the original backup if you need the previous format throughout.

## 05　Networking threads run hot and old terrain appears slowly

1. Use `/pulse network` and `/pulse worlds` to identify existing distance management. Fix client view distances, route and proxy chain. Record time until all terrain appears, networking CPU, outgoing traffic and latency. Rule out new terrain generation first.
2. Run `java -jar plugins/PulseGuard-7.1.0.jar plan` from the server root. Evaluate `send` first for clients with low view distances receiving excess chunks. If many 256–511 byte packets consume compression CPU and bandwidth is available, separately test `java -jar plugins/PulseGuard-7.1.0.jar apply threshold --offline`. If compression of larger packets dominates, run a different trial replacing `threshold` with `compression`.
3. **Check** both sides of any proxy independently. Test reconnects, world changes, quick turns and missing chunks after arrival. Verify simulation distance and farm output from the same position. Lower networking CPU still counts as a regression if outgoing traffic queues or terrain arrives later.
4. **Revert** after shutdown with `java -jar plugins/PulseGuard-7.1.0.jar undo threshold --offline`, substituting the option actually applied. Keep existing settings if bandwidth is already saturated.

## 06　A busy redstone array must keep precise timing

1. On a copy enable only `telemetry.redstone`. Keep `limits.piston` at 0 and machine actions off. Run `/pulse reload`. After a stable cycle use `/pulse hot redstone` to locate the chunk, then `/pulse inspect world -20 31` on the loaded target. Substitute the coordinates you found.
2. Keep listeners identical for both trials. Feed the same pulse sequence to copies with and without the [Core startup argument](core.md). Use `/pulse core` to check loading and horizontal traversal changes. Horizontal traversal reuses the existing direction order. Site counts cannot predict speedup.
3. **Check** piston extension and retraction order, observer pulses, comparator output, items delivered by the sorter and P99 in four orientations. Compare each orientation with its own baseline. Hotspot rankings identify where events occurred.
4. **Revert** if timing changes, items disappear or slow ticks increase. Stop the server, remove `-javaagent:PulseGuard-Core-7.0.0.jar` and restart to verify. Restore the original `telemetry.redstone` value and run `/pulse reload` after diagnosis to remove ongoing listener cost.

## 07　Crowds of entities cross pressure plates, webs or bubble columns

1. Fix entity types, counts, direction and speed. First test the original plugin combination. Record pressure plate activation and release, web slowdown, bubble column movement and existing protection rules for the interactions.
2. After enabling Core check `/pulse core` and repeat on the same course. The `EntityInsideBlockEvent` shortcut applies only with an empty listener list. If your test server has listeners for this event, keep them and compare callbacks and existing cancellation outcomes. Leave production protections enabled.
3. **Check** positions, movement, trigger order and protection results. To investigate the case without listeners, take another isolated copy and compare Core on and off within that copy. Keep the cost of removed plugins separate from any Core gain.
4. **Revert** immediately for missed triggers, ignored cancellations or unexpected positions. Remove the Core startup argument and restart. Record the blocks, entities, plugin combination and route required to reproduce the issue.

## 08　A trading hall and iron farm use too much CPU

1. Check settings and entities with `/pulse farms`, `/pulse worlds` and an on-site `/pulse inspect`. Keep `farm.enabled` off and `limits.idle-path-gap` at 0. Fix player position, simulation distance, villager count, beds and workstations. Record iron output over multiple matching periods.
2. With Core off and on, record `/pulse core` and `/pulse bench a 120` separately. Nearby golem checks can end on the first qualifying entity. The optimization reduces stream overhead on supported lists while preserving the predicate, short-circuit result and AI frequency.
3. **Check** conditions with a golem nearby and with none nearby. Verify work, sleep, return to schedule, golem spawn locations and longer-term output. A short tick sample cannot represent daily output. Also test sleeping through the night with the same player count and enchantment effects in matching equipment slots.
4. **Revert** for reproducible behavior differences or sustained increases in CPU and tail latency. Stop the server, remove the Core argument and restart. Restore comparable village state before retesting to account for villager memories and random variation.

## 09　Wool item entities pile up during shearing

1. On a copy set `mode` to `observe`, turn on `drops.enabled` and `drops.shearing`, temporarily set `drops.activate-at` to `NORMAL` and disable other drop sources and unrelated automatic controls so the mode change affects this test alone. Run `/pulse reload`. Test hand shearing and dispenser shearing with the same numbers and colors of sheep.
2. Read `/pulse drops` and complete trial A. If there are consistently no removable stacks, end the test. Otherwise run `/pulse mode adaptive` and wait until `/pulse drops` indicates active processing before trial B. Compare counter changes for candidates, actual reductions, budget skips and incompatibilities.
3. **Check** actual wool of each color, hopper collection, wool landing outside the collection area and pickup plugin behavior. Repeat to account for random yields. Combining eligible stacks within one event can change scatter and item entity counts.
4. **Revert** immediately with `/pulse mode observe` if collection drops, pickup rules fail or checks cost more than they save. Restore the original settings and run `/pulse reload`. Reverting leaves previously combined stacks intact.

## 10　A lobby contains many static armor stands

1. Visit the display as an administrator. Use `/pulse inspect` to verify the chunk. Record the location and UUIDs of displays you manage. Use `/tag <UUID> add pulse.static` only for stands meeting the [static display requirements](tools.md). Vanilla tag permission is also required.
2. Run `/pulse decor preview`. If counts match the inventory and there are no conflicts, run `/pulse decor freeze` and preview again. The operation applies to every eligible stand in that chunk. Exclude animated models, NPCs and machinery.
3. **Check** ownership, equipment and appearance after re-entering the chunk and after a clean restart. Compare server tick costs with the same player count and positions. Clients still render the stands, so client FPS alone cannot establish a server benefit.
4. **Revert** for unexpected behavior, repurposing or before uninstalling. Visit every affected chunk and run `/pulse decor thaw` followed by `/pulse decor preview`. Confirm zero owned stands, conflicts and failures before optionally running `/tag <UUID> remove pulse.static`. Visit moved stands at their new locations. Removing the tag or plugin alone leaves stands frozen.

## 11　Repeated image map refreshes consume CPU

1. Confirm the image plugin calls the server's map color matching API. Keep originals with gradients and transparent regions. Fix resolution, viewer count and refresh count. Measure the first render, later refreshes and heap separately.
2. Run `java -jar plugins/PulseGuard-7.1.0.jar plan`. Only if `palette` is offered, stop the server and run `java -jar plugins/PulseGuard-7.1.0.jar apply palette --offline`. If already enabled, check whether the image plugin converts colors itself.
3. **Check** palette colors, transparent regions, text edges and refresh order. Time first cache construction separately from repeated rendering. The lookup table itself takes about 16 MiB, with extra loading and construction costs.
4. **Revert** after shutdown with `java -jar plugins/PulseGuard-7.1.0.jar undo palette --offline` if only memory grows, GC increases or images change unexpectedly. Generated cache files remain.

## 12　Login waves repeatedly write the player name cache

1. Confirm that frequent writes actually target `usercache.json`. Separately record time waiting on authentication, player saves and permission databases. Use the same authorized accounts to measure initial login, repeat login and clean shutdown.
2. Run `java -jar plugins/PulseGuard-7.1.0.jar plan`. If repeating profile lookups after an abnormal exit is acceptable, shut down and run `java -jar plugins/PulseGuard-7.1.0.jar apply usercache --offline`. Start normally, run the test, shut down cleanly and restart to check.
3. **Check** whether runtime writes decrease and shutdown remains acceptable. Verify names and UUIDs, inventories, whitelist and permissions. This changes when profile data is cached on disk. Authentication and access control should stay intact.
4. **Revert** after shutdown with `java -jar plugins/PulseGuard-7.1.0.jar undo usercache --offline` if shutdown slows, forced restarts are common or another component is the bottleneck. A crash can lose new cache records. Undo cannot recover lost entries. Never simulate a crash on production.

## Keep an auditable record

Fill in one row per trial. Keep reports local and check world names, coordinates, plugin class names and other sensitive details before sharing.

| Trial and single change | Copy, players and input | Mean, P95, P99 and slow tick share | CPU, memory, network or disk | Completion time and vanilla behavior | Decision or rollback |
|---|---|---|---|---|---|
| A baseline | Record | Record | Record | Record | Keep report |
| B one change | Record | Record | Record | Record | Keep, revert or retest |

Retain only reproducible improvements. Check whether gains in one area cost more CPU, memory, bandwidth, storage or waiting time elsewhere. If results conflict, restore the previous settings and keep both reports, reproduction steps and observed differences.

[Home](home.md) · [Administration and diagnosis](admin.md) · [Native tools](tools.md) · [Core](core.md)
