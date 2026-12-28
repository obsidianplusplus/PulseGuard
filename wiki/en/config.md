# Configuration and migration
[简体中文](../zh-CN/config.md) · [English](../en/config.md)

7.1 adds [200 callable operations and selective activation](compute.md). The service starts disabled. Existing 7.0 functionality remains independent.

Version 7 stores plugin settings in `plugins/PulseGuard/settings.yml`. Enable features individually, save and use `/pulse reload`. There is no profile selection step. Field names and command arguments are the same in both languages.

Four groups are new in 7.0. Check the [catalog](directions.md) when isolating a subsystem. Earlier item sensing belongs to `ai`, full neighbor ranking to `mob`. Use `-Dpulseguard.core.disable=ai,mob` to isolate both. Earlier integer encoding uses `packet`, new tracking differences use `network`. The groups are independent.

## Upgrading

| Existing files | First load |
|---|---|
| Fresh installation | Creates a commented settings.yml. Distances, entities, items and machines keep their existing behavior |
| 1.0 with config.yml only | Preserves basic settings and telemetry. New network, farm and drop controls stay off |
| 2.0 or 3.0 with both old files | Expands the effective legacy settings and writes a new file. Old files stay unchanged |
| Existing settings.yml | Takes precedence. Editing the old files has no effect. Do not add profile to the new file |

Back up the plugin directory and test migration on a staging copy. Settings from an active legacy preset such as dense may still affect gameplay. If advanced.yml exists alone, the old profile name is invalid or validation fails, read the log and restore a complete backup. The legacy `/pulse profile` command only prints a migration notice.

## Common switches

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

## Disk and ring pregeneration

Choose the shape with each command. No YAML keys are needed. `/pulse pregen circle world 0 0 8` checks the entire radius-8 disk. If the inner radius of 4 is fully covered, `/pulse pregen ring world 0 0 8 4` checks only the 148 outer targets. The inner radius must be smaller than the outer radius. Both use chunk coordinates. See [coordinates, shapes and recovery](chunks.md).

All five job types check these conditions even with `chunks.adaptive` off. Manual jobs can continue in `observe` mode. Use `/pulse pregen pause` to suspend them.

| Setting | Default | When new requests pause |
|---|---|---|
| `chunks.pregen-max-players` | 0 | Online players exceed a positive limit. Zero disables the player count check |
| `chunks.heap-percent` | 88 | Heap use reaches the threshold |
| `chunks.loads-per-window` | 1,800 | Loads across monitored worlds reach the threshold in the current 200-tick window |
| `chunks.new-per-window` | 240 | Newly generated chunks reach the threshold in the same window |

Warmup, bursts and sustained chunk pressure can also pause dispatch. Check `/pulse chunks` for the reason and the [settings reference](settings.md) for ranges and validation.

## Eleven Core startup exclusions

The plugin works independently. [Core 7.0.0](core.md) attempts all matching changes by default. To isolate a conflict, add `-Dpulseguard.core.disable=group` before `-jar` in your existing launch command. Use commas for multiple groups. This example also excludes mob because that group changes both pathfinding and collision checks.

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
| `mob` | [Neighbors, attributes, collisions, paths and hoppers](mob7.md) |
| `world` | [Terrain, sky light, sections, fluids and structures](world7.md) |
| `network` | [Tracking, packets, NBT and identifiers](network7.md), independent of `network.enabled` |
| `foundation` | [Spatial, text, inventory, ticks, maps and weights](foundation7.md) |

- Matching an excluded group preserves the **entire original class**, including any other sites in it. Generic optimizations in other classes can still run. Disabling `chunk` leaves manual pregeneration available. Disabling `packet` leaves `network.enabled` unchanged.
- An unknown group leaves Core inactive for the launch. Check the log and `/pulse core` for disabled groups, retained classes, fingerprint mismatches and errors.
- Restart fully after changing exclusions. Remove `-Dpulseguard.core.disable=…` to restore defaults. To turn Core off completely, also remove `-javaagent:PulseGuard-Core-7.0.0.jar`. Plugin reloads and mode changes leave startup switches untouched.

## Checking redstone activity alone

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

## Temporary pause and rollback

- `/pulse mode observe` suspends automatic controls and attempts to return distances. `/pulse mode adaptive` resumes enabled controls. Neither command persists across restarts. Cancelled events cannot be replayed.
- Reload starts a new warmup, clears current counters, stops stack sampling and cancels incomplete comparisons. Pregeneration continues independently. Invalid changes are rejected.
- Remove Core startup options and restart to disable it. Pregeneration, decor edits and offline settings have separate controls. See [Uninstallation](faq.md).
