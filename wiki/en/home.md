# Getting started
[简体中文](../zh-CN/home.md) · [English](../en/home.md)

7.1 adds [200 callable operations and selective activation](compute.md). The service starts disabled. Existing 7.0 functionality remains independent.

PulseGuard 7.1.0 targets standard Paper servers. The plugin prepares selected terrain, skips complete chunks and shares reads for the same destination. Optional Core optimizes entity decisions, path reconstruction, collisions, hoppers, redstone, section conversion and packet encoding. A fresh install retains gameplay timing.

Start with [51 changes in 7.0](directions.md), then see [entities and paths](mob7.md), [terrain and light](world7.md), [tracking and packets](network7.md) or [common methods](foundation7.md). P01–P03, P05 and P06 run in the plugin. Another 46 changes require [Core](core.md).

Start with the [feature catalog](features.md) or [twelve practical cases](fieldguide.md). Find [commands and permissions](commands.md), [all 98 settings](settings.md) and [every Core site](sites.md). Check the [release notes](changelog.md) before upgrading.

## First launch

1. Back up worlds and configuration, stop the server and remove older PulseGuard JARs. Put only `PulseGuard-7.1.0.jar` in `plugins/`. Keep Core outside this directory.
2. Start Paper as usual. Run `/pulse status` or open `/pulse panel` in game. Fresh defaults preserve distances, simulation, spawning, redstone, hoppers and items.
3. After an upgrade, review `plugins/PulseGuard/settings.yml`. Existing installations retain their effective settings. See [Configuration and migration](config.md).
4. To reduce temporary objects in server code, follow the [Core instructions](core.md) on a staging server and add the JVM startup option. The plugin never installs Core automatically.

## Pick a starting point

| Workload | First step | Page |
|---|---|---|
| Many nearby drops or long paths | Inspect sensing and path reconstruction | [AI and paths](brainpaths.md) |
| Dense collisions or complex blocks | Distinguish ray, sweep and nearest-point queries | [Collision geometry](collision.md) |
| Sorters or stepped dust | Reduce container and conductor queries while preserving timing | [Hoppers and dust](hopperwire.md) |
| Section conversion or packet CPU | Separate I/O waits, palette work and protocol writes | [Chunks and packets](networkio.md) |
| Filling gaps or opening new areas | Region order, lookahead and checkpoints | [Pregeneration](chunks.md) |
| Concurrent travel to the same location | Share pending reads | [Travel and API](travel.md) |
| Costly saves, explosions or galleries | Test individual Paper settings or opt in static decor | [Native tools](tools.md) |
| Dense farms, drops or machines | Decide which behavior changes are acceptable before enabling features | [Optional controls](gameplay.md) |
| Unknown lag | Review slow ticks and stacks, then compare equivalent workloads | [Operations](admin.md) |

## Supported environments

Targets standard main-thread Paper from 1.21.11 to 26.4.1. Eight specific builds across seven versions were checked. On other builds Core still validates every class fingerprint. No client installation is required. Folia is outside the supported scope. See [Compatibility and verification](compatibility.md).

## Using this guide

Switch between English and Chinese at the top. The offline HTML includes search, section links, light and dark themes, and code copying. Press `/` to focus search and `Esc` to close an overlay. Language selection is for documentation. In-game messages remain in Chinese. See [Troubleshooting](faq.md) or [Build and verification](build.md).

Review the [allocation experiments](performance.md) or explore [open-source and commercial research](research.md) to distinguish implemented techniques from candidates.
