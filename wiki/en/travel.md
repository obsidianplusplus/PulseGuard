# Chunk preparation and travel
[简体中文](../zh-CN/travel.md) · [English](../en/travel.md)

When several administrators travel to the same established outpost, PulseGuard shares the pending read for their destination chunk. Other plugins can opt into this API. Vanilla `/tp`, existing travel commands from other plugins and [pregeneration](chunks.md) keep their own behavior.

P03 reclaims completed or cancelled slots before rejecting a 65th caller. An abandoned read remains available to later callers. If nobody is waiting at completion or timeout, world, chunk and border resolution can be skipped. The cap of 64 live waiters remains unchanged.

## Travel to an existing location

Run this command in the game as a player with `pulseguard.admin`. The example places your feet at Y 90 in the center of the destination block. Substitute coordinates you have already checked.

```text
/pulse travel world -310 90 509
```

- Supply a loaded world name and three integer **block coordinates**. A namespaced world key also works. The command can only move the player running it.
- Stand still while waiting. Each tick checks your session, permission, life state, world and position. Moving, disconnecting, dying or losing permission cancels travel. Looking around is fine. Leaving and returning to the same spot within a single tick may go undetected.
- The target chunk must already exist. The read uses `gen=false`. If the target is unavailable, the command stops without searching for an alternative. After arrival, ordinary view distance rules may still cause nearby chunks to load or generate.

### Landing checks

The feet and head blocks must be air. The floor must be on the list of accepted solid surfaces, including stone, dirt, obsidian and common planks. Magma, slabs, liquids and unlisted surfaces are rejected. The entire destination block must fit inside the world border at a valid height. Travel also stops if you are asleep, riding, carrying passengers, taller than 2 blocks or wider than 1 block.

After confirming the chunk is still loaded, the main thread calls the native teleport once in that same check. It preserves current orientation and uses the `COMMAND` cause. Other plugins can still cancel or alter the teleport event. These checks cannot rule out nearby hostile mobs, traps or later changes.

## How reads are shared

The key combines the world UUID, chunk X and chunk Z. Matching coordinates in different worlds are independent. If a read is already underway, each new caller gets a separate result for that read. With no pending read, a loaded chunk returns `READY` immediately. Only the remaining cases require an async read from Paper.

| Limit | Behavior |
|---|---|
| 32 distinct pending destinations | Existing groups can still accept callers up to their own limit |
| 64 callers per destination | Includes the first caller. A cancelled waiter's slot is released when the group ends |
| 200 ticks from the first submission | Later callers share the original deadline. After timeout the underlying read may still finish |
| 32 pending administrator trips | Each player can have at most 1 pending trip |

PulseGuard holds no permanent chunk cache or plugin loading tickets. `READY` describes the instant of the check. World unload and plugin shutdown clear the relevant requests without forcibly cancelling work owned by Paper.

## Integrate another plugin

### Declare a dependency

Add the PulseGuard JAR as a compile-only dependency. For example, add `compileOnly files('libs/PulseGuard-7.0.0.jar')` to the calling project's Gradle `dependencies` block. Let the server load PulseGuard as a separate plugin at runtime. Keep its classes out of your own JAR. Declare the load order in your plugin's `plugin.yml`.

```yaml
depend: [PulseGuard]
```

### Request a chunk on the main thread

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

### Handle the result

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

## Verify sharing

Compare the chunk preparation counters in `/pulse status` before and after the test. They cover pending reads, loaded hits, async submissions, shared waits, capacity refusals and timeouts. Choose an existing, unloaded chunk and make several requests before the first read completes. A target already in memory will increase the loaded-hit counter instead.

In the `ChunkBrokerTest` simulation, 64 requests for a single destination made 1 Paper API submission, and each caller received `READY`. Paper may also coalesce lower-level work, so API calls alone cannot establish physical disk reads or a TPS gain.

[Home](home.md) · [Configuration](config.md)
