# Native settings, region sampling and static decorations
[简体中文](../zh-CN/tools.md) · [English](../en/tools.md)

PulseGuard 7.0.0 can preview, apply or reverse nine individual native settings on the server host. It can also read a sample of region file headers. In-game decoration commands affect armor stands in the administrator's current chunk. Applying settings, freezing stands and thawing them can leave persistent changes. Switching to observation or removing the JAR does not reverse them. Back up the configuration and world first.

## Offline configuration tool

### Preview and apply

Open a terminal in the **server root**, the directory containing `server.properties` and `config`. Use the server account and its Java environment. The examples assume the original JAR filename. In game, `/pulse engine` only shows help and reports chunk status API support.

```sh
java -jar plugins/PulseGuard-7.0.0.jar plan
```

`plan` is read-only. Check each file, key, current value and proposed value. Leave matching or customized values alone. Measure the current workload before choosing one change to evaluate.

The following example suits a server where chunk compression is expensive, spare disk space is available and map tools support LZ4. **Stop the server normally and check that the control panel will not restart it.** The `--offline` flag indicates your confirmation that the server is stopped. The utility neither stops the server nor checks for a running instance.

```sh
java -jar plugins/PulseGuard-7.0.0.jar apply lz4 --offline
```

Run `plan` again, review the file diff, then restart and repeat the same workload. Compare CPU usage, disk space and save latency. Substitute another option for `lz4` as needed. Changing one setting at a time makes the results easier to interpret.

### Nine supported changes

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

### Validate against your workload

- **Chunk delivery and networking**. `send` reduces excess chunk delivery without changing simulation distance. `transport` affects network I/O. `threshold` determines which packets undergo compression and `compression` sets the level for those packets. Neither changes the region file format. Compare networking thread CPU, outbound bytes per second and latency using the same player count, client view distances and flight route. Measure the connection from a proxy to its players separately. Keep existing settings if bandwidth is tight.
- **Compression defaults across versions**. In the two builds checked, connection initialization passes `-1` for `default` to the underlying compressor. Behavior can vary between implementations. The separate property `network-compression-threshold=-1` disables packet compression, leaving no benefit from changing the level. The utility preserves custom thresholds. If level 1 fails to reduce CPU cost, increases traffic or causes proxy issues, stop the server and run `undo compression --offline`.
- **Map colors**. When plugins use Paper's map color matching API, the cache can map 24-bit RGB to a palette index by direct lookup. The table alone uses about 16 MiB. Loading, building and storing it have additional costs. Compare first and subsequent renders of the same image set and check heap usage. Plugins supplying palette indices or doing their own color matching may see no benefit. Undo leaves generated cache files in place.
- **Player name cache**. Consider `usercache` if updates write `usercache.json` frequently. Compare write counts and clean shutdown time for the same series of joins and name lookups. An abnormal exit can require fresh profile lookups. This setting leaves player saves, permissions, the whitelist and authentication rules intact. Undo restores the timing of future writes. It cannot recover lost entries.
- **Chunk storage and explosions**. Read performance from `lz4` changes gradually as records are written or updated. `cache` keeps region files open without keeping all their chunks loaded. Track save latency, disk growth, open handles and resident memory after repeated travel. Test `explosions` on a world copy with the same TNT layout, timing, damage and block outcomes. Revert if behavior changes.

### Choosing between current and legacy file locations

We checked the configuration implementations in Paper 1.21.11 build 133 and 26.4.1 build 90. The locations for `palette` and `usercache` differ between those builds. The utility checks the existing `config/paper-global.yml` first. A matching global key takes priority. If a modern top-level `players` section is present but the target is missing, the utility refuses the change. It checks Bukkit or Spigot files only for the legacy layout. A comment containing the exact key name may also cause it to skip a change. Avoid duplicating fields across files.

Undo records for these two settings are tied to the original file and section. If you intend to restore the old values, undo before upgrading or migrating. After migration, the utility rejects a record referencing the old location. Compare your backup with the active settings and keep the record intact.

### Rollback and troubleshooting

Stop the server again and run the matching option in the same server root to restore its previous value.

```sh
java -jar plugins/PulseGuard-7.0.0.jar undo lz4 --offline
```

- Applying a setting creates `.pulseguard-<option>.undo` in the server root with the setting identifier, old and new values and original file digest. Rollback checks the record format and current field value, preserving later edits to other fields. The record cannot restore the entire file or distinguish a field that was changed and later set back to the same value. Keep records on their original server.
- **Undoing LZ4 affects subsequent writes only.** Neither applying nor undoing the setting recompresses the entire world. Old and new formats may coexist.
- The utility expects regular UTF-8 files of up to 2 MiB in their standard locations, with one existing occurrence of the key. Use standard two-space YAML indentation or simple single-line properties. Missing or duplicate keys, symbolic links, complex syntax, custom values or a pre-existing undo record may prevent an edit. Keep custom settings intact.
- The tool writes a temporary file in the same directory, verifies the contents and rechecks the source for concurrent changes before an atomic replacement. Keep your backup if the filesystem lacks atomic moves or permissions differ. Verify access permissions, extended attributes and effective values after replacement.

## Read-only region sampling

**P04 Header access order**　Reuse the location table and check record headers and overlaps in physical sector order. Comparisons with the prior algorithm covered 1,000 synthetic tables including overlaps, out-of-range offsets and external flags. This offline change is excluded from server totals.

Run from the server root after a clean shutdown. Select an existing directory for the world and version you use. The two paths below illustrate different layouts. Quote paths containing spaces.

```sh
java -jar plugins/PulseGuard-7.0.0.jar regions world/region --offline
java -jar plugins/PulseGuard-7.0.0.jar regions "world/dimensions/minecraft/overworld/region" --offline
```

- **Scope**. Use a relative directory inside the server root at most 12 components deep. It must end in `region` for terrain, `entities` for entities or `poi` for points of interest. Absolute paths, `.`, `..` and links are rejected. The tool examines at most 4,096 directory entries and 64 candidates named like `r.-1.2.mca` in filesystem order. The maximum file size is 512 MiB. Skipped candidates count toward the limit. The scan stays in that directory.
- **Reads**. The tool reads the 4,096-byte location table and the first five bytes of each record, up to 1,024 per region. It never decompresses NBT, loads chunks, reads external `.mcc` payloads or writes data. Invalid offsets, overlapping allocations, inconsistent lengths or changes detected during inspection exclude the entire file. Oversized files, links, non-regular files and read errors are also skipped.
- **Output**. Total records include external references. Internal records are grouped into GZip, Deflate, raw, LZ4 and custom or unknown. Internal payload bytes exclude length fields, codec markers, padding and external files. Total accepted file bytes include headers and padding. Multiply unreferenced sectors by 4,096 to obtain bytes outside the active allocations and header. Future writes can reuse this space. It cannot be assumed reclaimable.
- **Decisions**. Mixed Deflate and LZ4 records can result from gradual rewrites. If Deflate is common and profiling shows high compression CPU, test `lz4` independently. If opening and closing files dominates, check handle limits and test `cache`. The sample cannot predict savings for the entire world. For unexpected results, verify shutdown, paths and backups first. This command does not validate NBT integrity, repair files or compact regions.

## Static decorations

**P05 Repeated positions**　Preview and freeze use 32 slots for exact bubble-column results within one synchronous command, world and chunk. Collisions or other chunks force a read. An exception disables reuse. Thaw builds no table. In a test with 128 stands interleaved across four blocks, bubble checks fell from 128 to four. The same 64 stands qualified. Other state checks still run. Scattered stands may yield few hits.

### Select and preview

Choose permanent, stationary displays that you control and that play no role in animation or gameplay. A player with `pulseguard.admin` must be there in person. Vanilla `/tag` requires its own permission. Record the world and chunk coordinates first, then substitute one verified entity UUID for the placeholder.

```text
/tag <UUID> add pulse.static
/pulse decor preview
```

Preview examines only the current loaded chunk, once its entities are ready. It reports eligible stands, existing ownership markers, conflicts and failures without changing entities. The `pulse.static` tag is case-sensitive. Eligible stands must be valid, alive, persistent, ticking, invulnerable markers with gravity disabled and no motion.

Stands are skipped if mounted, carrying passengers, leashed, falling, swimming, gliding, burning, displaying flames, accumulating freeze ticks, in water, lava or a bubble column, or under potion effects. Avoid vehicles, NPCs, machinery and models managed by other plugins.

### Freeze and thaw

After reviewing the count, run `/pulse decor freeze`. It rechecks **every eligible stand** in the current chunk. PulseGuard stores each entity's own UUID under the persistent key `pulseguard:decor_tick_v1` before calling Paper's `setCanTick(false)`. This skips much of the routine tick work. Equipment updates and death handling can still occur, and clients still render the stands.

**Before removing the plugin or reusing a display, visit each affected chunk, thaw the stands and check the result.**

```text
/pulse decor thaw
/pulse decor preview
```

Recovery requires a matching UUID in PulseGuard's ownership marker. It still works after removing the original tag or changing the stand's attributes. If a stand moved, go to its new location. Verify that the ownership, conflict and failure counts are all zero. You can then remove the tag with `/tag <UUID> remove pulse.static`.

Stands already disabled by another plugin without PulseGuard ownership stay untouched. If UUIDs differ, the marker type is wrong or another plugin also controls ticking, check your backup and third-party settings first. Thaw explicitly sets ticking to `true`. The public API has no operation to clear the override and restore inheritance from the world default.

## References

- [Mojang's region compression notes](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-20-5) explain storage costs and the treatment of existing chunks.
- Paper documents [server properties](https://docs.papermc.io/paper/reference/server-properties/), [global settings](https://docs.papermc.io/paper/reference/global-configuration/) and [world settings](https://docs.papermc.io/paper/reference/world-configuration/). Check the files generated by your installed version.
- [Bukkit settings](https://docs.papermc.io/paper/reference/bukkit-configuration/) and [Spigot settings](https://docs.papermc.io/paper/reference/spigot-configuration/) cover the older map color and player name cache fields. Check the [Paper global configuration source](https://github.com/PaperMC/Paper/blob/main/paper-server/src/main/java/io/papermc/paper/configuration/GlobalConfiguration.java) for recent fields. The main branch can change.
- The [region file format guide](https://minecraft.wiki/w/Region_file_format) covers location tables, sectors and external references.
- The [Paper ArmorStand API](https://jd.papermc.io/paper/1.21.11/org/bukkit/entity/ArmorStand.html) provides `canTick` and `setCanTick`.

[Home](home.md) · [Plugin configuration](config.md) · [Core optimizations](core.md)
