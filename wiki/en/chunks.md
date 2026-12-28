# Chunk pregeneration
[简体中文](../zh-CN/chunks.md) · [English](../en/chunks.md)

Back up the world and try a small area before opening a new region to players. Pregeneration starts only on an administrator's request. Normal exploration never starts a job. To visit an existing destination, see [Chunk preparation and travel](travel.md).

Regional jobs share the traversal order of complete tiles. For a square at (0,0) with radius 128, 64 full tiles cover all but 513 of 66,049 targets. Only those 513 need individual short coordinates. A small directory and shared order table are also required. P02 reduces index construction and retained storage with the same order, checkpoints and coverage.

## Check coordinates first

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

## Choose a traversal

Only one job can run at a time. Pick one command for the job. All five are available with the plugin alone. The startup flag `-Dpulseguard.core.disable=chunk` applies only to [Core](core.md) chunk changes.

| Command | Best fit | Traversal and checks |
|---|---|---|
| `/pulse pregen region world 0 0 8` | Filling holes or extending an existing map | Region order with adaptive lookahead when async generation status is available |
| `/pulse pregen fresh world 0 0 8` | Mostly ungenerated terrain | Region order without the extra generation status query |
| `/pulse pregen start world 0 0 8` | Expanding from the center or continuing an older job | Square rings with at most one pending status query |
| `/pulse pregen circle world 0 0 8` | Circular play area or uncertain inner coverage | Process only the disk, using the same state queries as `region` |
| `/pulse pregen ring world 0 0 8 4` | Extending a complete radius-4 disk to radius 8 | Supply outer radius first, then the already covered inner radius. Process only the difference between the two disks |

All five check for loaded targets first. `fresh` uses normal chunk loading and does not erase existing terrain.

## How it saves work

### Omit unneeded targets before querying Paper

`circle` computes `d² = dx² + dz²` from integer offsets between chunk centers and keeps `d² ≤ outer²`. The extra condition for `ring` is `d² > inner²`. The outer boundary is included and the inner boundary is skipped. The inner radius must be an integer from 0 through the outer radius minus one. A value of 0 skips just the center chunk. The square rings used by `start` still cover all four corners.

The plugin clips the traversal before it schedules checks or loads. It counts the points in each disk row by row once, subtracts the inner count for a ring, and allocates space for the resulting target count. For example, complete the 49 targets in `/pulse pregen circle world 0 0 4`, then use `/pulse pregen ring world 0 0 8 4`. The second job skips the 49 covered targets and the 92 outside the larger disk, leaving 148 targets. **Use a full `circle` if the inner area may have gaps.** This cuts direct checks and requests. Actual writes and elapsed time depend on generation and nearby terrain.

`ShapeWalkTest` independently checks counts for every outer radius from 1 to 128 and every valid inner radius. It also samples region order across negative coordinates, boundary cases and checkpoint recovery.

### Keep nearby requests in the same region

`region`, `fresh`, `circle` and `ring` group chunks into 32×32 regions. Inside a region they follow a Hilbert curve and omit every position outside the requested shape. This reduces transitions between region files. The deterministic order also lets a checkpoint store a single progress position instead of a full queue.

### Check in parallel and commit in order

When Paper provides `World.getChunkGenerationStateAsync`, `region`, `circle` and `ring` start with a window of 2 positions. A streak of complete results as long as the window doubles its size. An incomplete result halves it. The size stays between 1 and 8. Results that finish early cannot advance progress past an unresolved position.

- Loaded targets count as complete. Otherwise, only an explicit `GENERATED` status lets the job skip loading the chunk.
- For missing, partial, outdated or unknown states, the job checks again in case nearby generation loaded the target, then requests `getChunkAtAsync(x, z, true)` if needed.
- Paper versions without the status API use loaded checks and normal async loads. If a query fails or remains unfinished 100 ticks after submission, this job stops issuing new status queries and processes buffered results in order. The server thread never blocks on a status result.

### Leave room in each tick

A tick starts at most 8 new status queries and confirms at most 8 targets. The dispatch loop has a soft budget of 250 microseconds. An individual API call already in progress can take longer. Only one actual load or generation request may be pending, with at least 4 ticks between submissions. Lookahead reduces time spent waiting for successive checks. Creating new terrain still requires normal world generation.

In `ProbeWindowTest`, a simulated area had 289 fully generated targets. Every query returned on the next tick, with a fixed clock to remove real CPU time from the experiment. The job took 41 simulated ticks, peaked at 8 new queries in one tick and requested zero chunk loads. This checks scheduling and bounds. It does not predict disk latency.

## Pause, save and restore

| Action | Command | Effect |
|---|---|---|
| Pause | `/pulse pregen pause` | Stop dispatching new work. An outstanding request can still complete |
| Save | `/pulse pregen save` | Replace the previous manual checkpoint in `plugins/PulseGuard/pregen.checkpoint` with the active job's contiguous progress |
| Stop | `/pulse pregen stop` | Drop future work and let Paper finish requests it already received. Wait for the current request to drain before starting another job |
| Restore | `/pulse pregen restore` | Check the world UUID and border, then restore in a paused state |
| Resume | `/pulse pregen resume` | Clear the manual pause and wait for load conditions to allow dispatch |

Before a planned shutdown, pause, check progress and save. After restart, run `restore`, `status` and `resume` in that order. The `PG6D` checkpoint stores the world UUID, center, outer radius, consecutive completed count and inner radius marker. A disk uses `-1` to include the center. A ring uses `0` or a positive radius for the excluded disk. Existing `PG2` square rings, `PG3R` square regions and `PG3F` fresh maps retain their traversal order. Unconfirmed positions are checked again. Saving and resuming are manual. Discard old progress after restoring, replacing or resetting a world.

## Verify the job

1. Use `/pulse pregen status` to compare processed targets, loaded skips, fully generated skips, async load submissions and buffered positions. After restore, total progress includes the checkpoint. Other counters cover the current run.
2. If progress stalls, check `/pulse chunks` for the reason. The default warmup lasts 200 ticks. The scheduler checks rolling average and P95 tick times and waits for recent slow ticks, bursts, heap usage and chunk pressure to subside. In `settings.yml`, `chunks.pregen-max-players` set to 0 disables the player count check. Manual jobs can still run while observing. Use `pause` to suspend them.
3. A world unload, a border that no longer contains the task, or an actual load failure ends the job. Resolve the cause, then restore a valid checkpoint or start checking the same area again.
4. Compare runs on identical world copies, holding player counts, cache conditions and generator settings steady. Check coverage, actual loads, elapsed time and P99. Skip counts alone cannot predict a TPS gain.

[Home](home.md) · [Configuration](config.md)
