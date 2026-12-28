# PulseGuard 7.1.0 · Release notes

[简体中文](CHANGELOG.md) · [English](CHANGELOG.en.md)　/　[Wiki HTML](Wiki.html#en/changelog) · [Wiki Markdown](wiki/en/changelog.md)

[Paper performance toolkit](README.en.md) · [Command and settings reference](REFERENCE.en.md) · [Operator handbook](OPERATIONS.en.md) · [Technical handbook](TECHNICAL.en.md) · [200 compute operations](COMPUTE.en.md)

<a id="pg-changelog"></a>

## Release notes and upgrades

### 7.1.0

- [200 compute operations](wiki/en/compute.md) are available through the main plugin service. All are disabled by default. The example uses four. Others require integrations. Existing configuration and Core 7.0.0 startup options remain valid.
- Adds a separate verifier and read-only example. Only the main plugin is required under plugins. Restart after refreshing or removing optional compute arguments.

#### Upgrading to 7.0

7.0.0 keeps the 4.x through 6.x single settings file and commands. Upgrades retain existing interventions. Keep old JARs, launch arguments and configuration backups. Test with a world copy first.

### 7.0.0

- [51 new server optimizations](wiki/en/directions.md), with 50 or 51 per checked build. P01–P03, P05 and P06 run in the plugin. Offline P04 and eight conditional changes are listed separately. No added profiles or continuous monitoring tasks.
- 13 [entity and path](wiki/en/mob7.md), 9 [world and section](wiki/en/world7.md), 12 [packet and encoding](wiki/en/network7.md) and 12 [common algorithm](wiki/en/foundation7.md) optimizations. Each new group can be excluded at startup.
- Upgrade the plugin and Core together, retaining `settings.yml` and checkpoints. Test tracking edges, maps, mob behavior, item totals and generation on a copy. See [rollback](wiki/en/core.md).
- [Measurements](wiki/en/performance.md) separate new results and historical evidence, including microbenchmarks, skipped classes and replay tools.

### 6.0.0

- [Entity AI and paths](wiki/en/brainpaths.md) add on-demand visible item selection, single activity lookup and linear reconstruction. [Collision](wiki/en/collision.md) reduces rejected projection work, redundant boolean sweep searches and temporary vectors.
- [Hoppers and redstone](wiki/en/hopperwire.md) gain early mixed-slot returns, receiver scan elimination, conductor reuse and dust shape reuse.
- [Section and protocol code](wiki/en/networkio.md) adds packed extraction, ID reuse, wide writes, length calculation and bitset copy elimination. `/pulse core` reports seven new groups with startup exclusions.
- [Pregeneration](wiki/en/chunks.md) gains `circle` and `ring`. The round `PG6D` checkpoint requires 6.0 or later. Complete or separately back up the task before downgrading. Square checkpoints remain compatible.
- Both language editions, the offline Wiki, verification programs and [benchmark records](wiki/en/performance.md) are updated.

### 5.0.0

- Core expands from 38–39 to 104–110 sites per build. Adds 32–36 horizontal loops, 26 empty-handler branches, 5–6 object hash methods and 3 short-circuit queries. `/pulse core` separates the five counters.
- The plugin registers individual drop sources. Disabling merge statistics removes item and XP listeners. Farm interventions subscribe according to limits. Disabling farms releases the path and activity indexes. Idle path control alone avoids the chunk heat table.
- Native settings expand from five to nine with `threshold`, `compression`, `palette` and `usercache`. New `regions` command reads a sample of region metadata. Map palette and name cache settings support two schema locations.
- README contains the full catalog, commands, settings, method coverage, experiments and research. Separate handbooks and twelve operator cases are included. Both languages share offline search, theme switching and copy controls. Plugin and CLI messages remain in Chinese.

### 4.x and earlier

4.0 introduced optional Core, read-only enum reuse, empty path and spawn event guards, unified settings.yml and region probe lookahead. It retired profile switching. Versions 1.x–3.x migrate effective legacy values on first load. See [configuration and migration](wiki/en/config.md).

### Upgrade steps

1. Save pre-generation and export reports to keep. Stop Paper, back up worlds and settings, move the old plugin out of plugins and install the 7.0.0 plugin.
2. If using Core, replace its file and argument together. Avoid loading two versions. Remove the argument to opt out. Keep `settings.yml` and check active modules.
3. Start normally and check `/pulse status`, `/pulse core` and `/pulse worlds`. Verify machines, protections, travel and output using the [field guide](wiki/en/fieldguide.md). Disable Core first if issues appear.
4. Stop the server to revert binaries. Native settings and frozen decor require separate reversals. Generated terrain survives restarts. See [uninstall](wiki/en/faq.md).
