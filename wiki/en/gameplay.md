# Optional automatic controls and vanilla behavior
[简体中文](../zh-CN/gameplay.md) · [English](../en/gameplay.md)

A fresh `settings.yml` uses `mode: adaptive` with the gameplay controls below disabled. Each feature has its own switch. Review the [configuration](config.md) after upgrades because migration can carry earlier settings forward. Servers that rely on vanilla output and timing can leave these controls off and use [Core](core.md), [chunk tools](chunks.md) and [travel preparation](travel.md) independently.

P01 uses a 64-bit set of open drop positions per event. Full and consumed stacks leave future searches. Hashes only select candidate materials. The similarity and original-item checks still apply. Ninety 64-stack comparisons covered the high bit, mixed materials, ineligible items, 16 and 64 caps and identity of retained objects.

## Try a change safely

1. On a copy of the world, change one feature at a time. Set `mode` to `observe` in the file, enable the feature and run `/pulse reload`. Add case-sensitive world names to `excluded-worlds` as needed.
2. Query the module to confirm coverage. Observation does not cancel events. The machine module can predict overruns and the drops module estimates candidate stacks. Other modules may not count hypothetical interventions. High-frequency listeners add work even in observation mode.
3. Run `/pulse mode adaptive` for a temporary trial. Compare tick times, production and machine timing under equivalent load. Run `/pulse mode observe` to stop intervention, then verify distances and spawn intervals. Cancelled events cannot be replayed. See [two-run testing and reports](admin.md).

## When load triggers a change

After 200 ticks of warmup, the controller evaluates the latest 200 ticks every 100 ticks. By default it needs two consecutive qualifying evaluations to move up one band and four to move down one band. Times below use the default thresholds in milliseconds.

| Transition | Condition |
|---|---|
| NORMAL → BUSY | P95 ≥ 41 and either mean ≥ 41 or P95 ≥ 52 |
| BUSY → CRITICAL | P95 ≥ 52 and either mean ≥ 52 or P95 ≥ 78 |
| CRITICAL → BUSY | Mean < 41 and P95 < 52 |
| BUSY → NORMAL | Mean ≤ 32 and P95 < 41 |

After warmup, if at least 8 of the latest 20 ticks reach 125 ms, burst protection temporarily treats enabled event controls as CRITICAL and pauses new pre-generation work. It remains active for about 80 ticks after the count drops below the threshold. World distances, monster spawn intervals and player send distances still use the regular load band. Set `diagnostics.burst-ms` to 0 to disable this protection.

## World distances and chunk pressure

`distance.view` controls world view distance and `distance.simulation` controls simulation distance. Each setting moves by at most one chunk every 200 ticks. The default target reduction is 1 chunk in BUSY and 3 in CRITICAL. The default floors are 6 for view distance and 5 for simulation distance. A lower starting value stays below the floor. The current simulation distance also constrains the view target. Empty worlds and recovering worlds move back toward their original settings.

`chunks.adaptive` adds local pressure to enabled distance controls. It cannot turn those switches on. Every 200 ticks each world gains one point for meeting any of these conditions, up to 4 points. Two consecutive quiet windows remove one point.

- At least 1,800 chunk loads or 240 newly generated chunks.
- Loaded chunk count reaches `chunks.loaded-limit`. Zero disables this check by default. `chunks.world-limits` can override it for individual worlds.
- Heap use reaches 88% and loads exceed unloads by more than 64 chunks.

A score of 2 or 3 adds one chunk of reduction. A score of 4 adds two. This can happen while the global band is NORMAL. Simulation distance affects active entities and farms. The suggested reduction in `/pulse chunks` only applies when its controls are enabled. PulseGuard relinquishes settings changed by another owner. Check `/pulse worlds` for conflicts. Pending world restorations are retried every 1,200 ticks while the world stays loaded.

## Player network

**P06 Queue rotation and reads**　Runs with `network.enabled`. Rotate existing nodes via Java 21 sequenced views and `putLast`. Moving players skip idle and ping reads. Idle or normal-load cases skip ping reads. Reuse the client distance within one adjustment. On 4,096 fixed inputs, decisions and strike counts matched. Ping reads fell from 4,096 to 1,110 and idle reads from 4,096 to 3,318. These figures count API reads.

With `network.enabled` on, the plugin checks up to 12 players every 5 ticks. The same player is checked at least 60 ticks apart. Each reduction is at most 2 chunks. Only outbound chunk distance changes. The player's simulation and loading radii remain unchanged.

- After 240 idle seconds, the target cap is 4 chunks, even in NORMAL.
- For active players in BUSY or CRITICAL, ping ≥ 220 ms adds one point and ping ≤ 176 ms removes one, within a 0–5 range. At 3 points the target cap is 7 chunks. Normal load resets this score.
- Flying, gliding, riding, `pulseguard.network.bypass` permission or a known individual distance override can prevent control or trigger release. PulseGuard checks client view distance and yields to external changes.

Use `/pulse network` to see how many players are actually under management. Sending fewer chunks may delay distant terrain appearing. It cannot fix the underlying network latency.

## Machines, redstone and hoppers

Start by changing the existing `machines.piston.action` to `observe`. Reload and run `/pulse machines`. Each world has separate budgets by signal and cubic cell. `side` sets the edge length, `rate` is the refill per 20 ticks and `burst` is the number of events a full bucket can cover at once. Pistons default to side 8, refill 12 and capacity 18. Pistons in the same cell share this allowance.

| Signal | Available actions |
|---|---|
| `piston` extension, `dispenser` pre-dispense, `note` playback, `bell` without an initiating entity | `'off'`, `observe`, `critical`, `busy` |
| `redstone` current change, `hopper` inventory search, `fluid` water or lava flow | Only `'off'` and `observe` |

`critical` intervenes in CRITICAL. `busy` intervenes in BUSY and CRITICAL. Keep the quotes around `'off'`. Three overruns in the same cell within 20 ticks trigger a cooldown of 20 ticks by default. The first event after cooldown gets through. A rapid recurrence can extend the cooldown up to eightfold. When the table is full or slots collide, a new location passes through and counts as missed. Compare predicted overruns with actual cancellations. Cancelling events can change the sequence of precise machines.

The independent `limits.piston`, `limits.redstone-tnt` and `limits.dispenser-firework` settings cover piston extensions, redstone ignition of TNT and dispenser-launched fireworks. Each counts per chunk over 200 ticks. Excess events may be cancelled in CRITICAL. Zero disables a limit. Setting a machine action to observe still leaves these independent chunk limits in effect.

## Spawning, pathfinding and farms

- `monster-pacing.enabled` changes positive MONSTER spawn intervals in occupied worlds to 2× the original value in BUSY and 3× in CRITICAL. Longer intervals affect production.
- `limits.natural` and `limits.spawner` count the entities listed in `limits.mob-types` by source. All listed types share the same allowance for each source. The window counts attempts per chunk over 200 ticks. Excess attempts may be cancelled and aborted in CRITICAL. `limits.idle-path-gap` can suppress frequent path requests by listed mobs without targets, even when destination blocks differ. Zero disables each control.
- `farm.enabled` tracks activity in 16×16×16 sections. Villagers form one group. Cows, pigs, chickens and sheep share another. Two adjacent 100-tick windows separately estimate distinct active UUIDs. The larger estimate is used. Collisions and sampling gaps may undercount. `/pulse farms` shows activity density and may miss stationary entities.
- In CRITICAL, default activity thresholds are 16 villagers or 24 livestock. Above or at the threshold, repeat requests from the same adult to the same destination block are checked at gaps of 6 and 8 ticks respectively. Exemptions include trading, sleeping, named, leashed, riding and breeding-ready mobs, plus requests with an entity target. Damage or interaction grants 120 ticks of protection by default.
- `farm.breeding-limit`, `farm.natural-limit` and `farm.spawner-limit` default to 0. Positive limits count separately by dense section, group and 100-tick window. The breeding check skips events with an explicit breeder. Natural and spawner checks cover only the listed livestock. Budgeted sampling defaults to 1,200 events per tick with a 450-microsecond soft budget. Further events pass through once a budget is exhausted.

## Coalescing drops

`drops.enabled` combines matching plain items from an allowlist within the same event, starting in BUSY by default. Sources include selected mob loot, ores or crops from one block, berry harvesting and sheep shearing by players or dispensers. It skips player deaths and never scans items on the ground. XP handling only observes native merge events.

For plain items stackable to 64, a single event with 40 + 40 + 40 may produce 64 + 56. The total stays the same, but entity count, spread and pickup order can change. The default limits are 32 stacks per event and 256 per tick shared across worlds. If the budget is insufficient, the entire event is skipped. With custom loot plugins, check `/pulse drops` in observation mode first and disable individual sources as needed. Check hopper collection and how downstream plugins process the result.

[Wiki home](home.md)
