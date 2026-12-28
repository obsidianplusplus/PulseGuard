package io.pulseguard;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

/** Paper main-thread API. Shares only in-flight reads, never retains loaded chunks as a cache. */
public final class ChunkBroker {
    public enum Result { READY, UNAVAILABLE, OUTSIDE, BUSY, TIMEOUT, UNLOADED, FAILED, CLOSED }
    static final int MAX_READS = 32, MAX_WAITERS = 64, TIMEOUT = 200;
    private static final int LIMIT = 29_999_984;
    private static final String PERMISSION = "pulseguard.admin";
    private final Map<Key, Read> reads = new HashMap<>();
    private final Map<UUID, Travel> travels = new HashMap<>();
    private final Set<UUID> unloading = new HashSet<>();
    private long now, hits, submitted, shared, rejected, expired;
    private boolean closed;
    private record Key(UUID id, int x, int z) {}
    private static final class Read {
        final Key key;
        final long deadline;
        final ArrayList<CompletableFuture<Result>> clients = new ArrayList<>(2);
        CompletableFuture<Chunk> source;
        Read(Key key, long deadline) {this.key = key; this.deadline = deadline;}
        CompletableFuture<Result> attach() {
            var waiter = new CompletableFuture<Result>();
            clients.add(waiter);
            return waiter;
        }
    }

    /**
     * Prepare one existing chunk, never request generation. Coordinates are chunk coordinates.
     * READY is an instantaneous observation, not a ticket. Use the result on the main thread
     * and check isChunkLoaded again before use. Do not join or get on the server thread.
     * Cancelling a returned future does not cancel the underlying Paper request.
     */
    public CompletableFuture<Result> prepare(World world, int chunkX, int chunkZ) {
        if (!Bukkit.isPrimaryThread()) throw new IllegalStateException("prepare 只允许在主线程调用");
        if (closed) return done(Result.CLOSED);
        if (world == null) return done(Result.UNLOADED);
        UUID id = world.getUID();
        if (unloading.contains(id) || Bukkit.getWorld(id) != world) return done(Result.UNLOADED);
        Key key = new Key(id, chunkX, chunkZ);
        if (!intersects(world, key)) return done(Result.OUTSIDE);
        Read current = reads.get(key);
        if (current != null) {
            if (current.clients.size() >= MAX_WAITERS) {
                current.clients.removeIf(CompletableFuture::isDone);
                if(current.clients.size()>=MAX_WAITERS)return busy();
            }
            shared++;
            return current.attach();
        }
        if (world.isChunkLoaded(chunkX, chunkZ)) {
            hits++;
            return done(Result.READY);
        }
        if (reads.size() >= MAX_READS) return busy();
        Read read = new Read(key, now + TIMEOUT);
        var waiter = read.attach();
        reads.put(key, read);
        try {
            submitted++;
            // No callbacks attached to Paper's future: an expired read cannot retain this plugin.
            read.source = world.getChunkAtAsync(chunkX, chunkZ, false);
            if (read.source == null) complete(read, Result.FAILED);
        } catch (RuntimeException ex) {
            complete(read, Result.FAILED);
        }
        return waiter;
    }

    private static CompletableFuture<Result> done(Result r) { return CompletableFuture.completedFuture(r); }
    private CompletableFuture<Result> busy() { rejected++; return done(Result.BUSY); }

    void tick() {
        if (closed) return;
        now++;
        if (!reads.isEmpty()) {
            // Completion handlers may re-enter prepare(), unload() or close().
            ArrayList<Read> finished = null;
            for (Read read : reads.values()) {
                if (read.source != null && (read.source.isDone() || now >= read.deadline)) {
                    if (finished == null) finished = new ArrayList<>();
                    finished.add(read);
                }
            }
            if (finished != null) for (Read read : finished) {
                if (reads.get(read.key) != read) continue;
                // A cancelled caller has no result consumer. Keep the Paper request
                // shareable until it finishes, but skip the world and border lookups.
                read.clients.removeIf(CompletableFuture::isDone);
                if(read.clients.isEmpty()){
                    reads.remove(read.key,read);
                    read.source=null;
                    continue;
                }
                Result result;
                try { result = resolve(read); }
                catch (RuntimeException ex) { result = Result.FAILED; }
                complete(read, result);
            }
        }
        if (!travels.isEmpty()) for (Travel travel : travels.values().toArray(Travel[]::new)) {
            if (travels.get(travel.player) != travel) continue;
            try { check(travel); }
            catch (RuntimeException ex) {
                discard(travel);
                Player p = travel.session.get();
                if (p != null && p.isOnline()) p.sendMessage("目标状态无法确认，已停止传送。");
            }
        }
    }

    private Result resolve(Read read) {
        if (!read.source.isDone()) { expired++; return Result.TIMEOUT; }
        Chunk chunk = read.source.getNow(null);
        if (chunk == null) return Result.UNAVAILABLE;
        Key k = read.key;
        World world = Bukkit.getWorld(k.id);
        if (world == null || chunk.getWorld() != world) return Result.UNLOADED;
        if (chunk.getX() != k.x || chunk.getZ() != k.z) return Result.FAILED;
        if (!intersects(world, k)) return Result.OUTSIDE;
        return world.isChunkLoaded(k.x, k.z) ? Result.READY : Result.UNAVAILABLE;
    }

    private void complete(Read read, Result result) {
        if (!reads.remove(read.key, read)) return;
        read.source = null;
        for (var waiter : read.clients) waiter.complete(closed ? Result.CLOSED : result);
        read.clients.clear();
    }

    void unload(UUID world) {
        if (!unloading.add(world)) return;
        try {
            for (Travel t : travels.values().toArray(Travel[]::new)) {
                if (t.origin.equals(world) || t.target.equals(world)) discard(t);
            }
            for (Read r : reads.values().toArray(Read[]::new)) {
                if (r.key.id.equals(world)) complete(r, Result.UNLOADED);
            }
        } finally { unloading.remove(world); }
    }

    void close() {
        closed = true;
        travels.clear();
        for (Read r : reads.values().toArray(Read[]::new)) complete(r, Result.CLOSED);
    }

    String summary() {
        return "区块准备 · 在途 " + reads.size() + " · 已加载命中 " + hits + " · 异步提交 " + submitted
                + " · 合并 " + shared + " · 满载拒绝 " + rejected + " · 超时 " + expired;
    }

    private static boolean intersects(World world, Key k) {
        long x = (long) k.x * 16, z = (long) k.z * 16;
        if (x < -LIMIT || x >= LIMIT || z < -LIMIT || z >= LIMIT) return false;
        WorldBorder border = world.getWorldBorder();
        Location center = border.getCenter();
        double span = border.getSize() * .5 + 8;
        return Math.abs(x + 8 - center.getX()) < span && Math.abs(z + 8 - center.getZ()) < span;
    }

    private static boolean inside(World world, int x, int y, int z) {
        if (x < -LIMIT || x >= LIMIT || z < -LIMIT || z >= LIMIT
                || y <= world.getMinHeight() || y >= world.getMaxHeight() - 1) return false;
        WorldBorder border = world.getWorldBorder();
        Location center = border.getCenter();
        double margin = border.getSize() * .5 - .5;
        return Math.abs(x + .5 - center.getX()) <= margin && Math.abs(z + .5 - center.getZ()) <= margin;
    }

    private record Travel(UUID player, WeakReference<Player> session, UUID origin,
                          double sx, double sy, double sz, UUID target, int x, int y, int z,
                          CompletableFuture<Result> result) {}

    void command(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player) || !player.hasPermission(PERMISSION)) {
            sender.sendMessage("仅限有管理权限的玩家传送本人。"); return;
        }
        if (args.length != 5) {sender.sendMessage("用法 /pulse travel <世界> <方块X> <脚部Y> <方块Z>"); return;}
        int x, y, z;
        try {
            x = Integer.parseInt(args[2]); y = Integer.parseInt(args[3]); z = Integer.parseInt(args[4]);
        } catch (NumberFormatException ex) {sender.sendMessage("请使用整数方块坐标。"); return;}
        World world = Bukkit.getWorld(args[1]);
        if (world == null && args[1].contains(":")) {
            NamespacedKey key = NamespacedKey.fromString(args[1]);
            if (key != null) world = Bukkit.getWorld(key);
        }
        if (world == null) {sender.sendMessage("找不到已加载的世界。"); return;}
        if (!inside(world, x, y, z)) {sender.sendMessage("坐标超出世界边界或高度范围。"); return;}
        if (closed || travels.size() >= MAX_READS || travels.containsKey(player.getUniqueId())) {
            sender.sendMessage("已有传送请求或队列已满，请稍后再试。"); return;
        }
        Location from = player.getLocation();
        var result = prepare(world, x >> 4, z >> 4);
        Travel travel = new Travel(player.getUniqueId(), new WeakReference<>(player), from.getWorld().getUID(),
                from.getX(), from.getY(), from.getZ(), world.getUID(), x, y, z, result);
        if (closed) return;
        travels.put(travel.player, travel);
        if (!result.isDone()) sender.sendMessage("正在准备已生成的目标区块，移动将取消传送。");
    }

    private void discard(Travel t) {
        travels.remove(t.player, t);
        t.result.cancel(false);
    }

    private void check(Travel t) {
        Player player = t.session.get();
        if (player == null || !player.isOnline() || Bukkit.getPlayer(t.player) != player) { discard(t); return; }
        Location here = player.getLocation();
        if (!here.getWorld().getUID().equals(t.origin) || here.getX() != t.sx || here.getY() != t.sy
                || here.getZ() != t.sz || player.isDead() || !player.hasPermission(PERMISSION)) {
            discard(t); player.sendMessage("位置、状态或权限已变化，传送取消。"); return;
        }
        if (!t.result.isDone()) return;
        travels.remove(t.player, t);
        Result result = t.result.getNow(Result.FAILED);
        if (result != Result.READY) {
            player.sendMessage("未能准备区块 (" + result + ")，不会生成新地形。"); return;
        }
        World world = Bukkit.getWorld(t.target);
        if (world == null || !inside(world, t.x, t.y, t.z) || !world.isChunkLoaded(t.x >> 4, t.z >> 4)
                || player.isInsideVehicle() || !player.getPassengers().isEmpty() || player.isSleeping()
                || player.getHeight() > 2 || player.getWidth() > 1
                || !safeFloor(world.getBlockAt(t.x,t.y-1,t.z).getType())
                || !world.getBlockAt(t.x,t.y,t.z).getType().isAir()
                || !world.getBlockAt(t.x,t.y+1,t.z).getType().isAir()) {
            player.sendMessage("区块已卸载、玩家状态不符或落脚点不安全，传送取消。"); return;
        }
        // All three blocks are in the loaded target chunk. Commit in this same main-thread turn
        // to leave no second async window for movement between validation and teleport.
        Location target = new Location(world, t.x + .5, t.y, t.z + .5, here.getYaw(), here.getPitch());
        boolean ok = player.teleport(target, TeleportCause.COMMAND);
        player.sendMessage(ok ? "传送完成。" : "传送被取消或未能完成。");
    }

    // Accept known full, stable surfaces only. No guessing at slabs, hazards or neighboring chunks.
    static boolean safeFloor(Material type) {
        return switch (type) {
            case STONE, GRANITE, DIORITE, ANDESITE, GRASS_BLOCK, DIRT, COARSE_DIRT, PODZOL,
                 COBBLESTONE, STONE_BRICKS, SMOOTH_STONE, DEEPSLATE, COBBLED_DEEPSLATE,
                 END_STONE, NETHERRACK, BLACKSTONE, OBSIDIAN, BRICKS, BEDROCK,
                 OAK_PLANKS, SPRUCE_PLANKS, BIRCH_PLANKS, ACACIA_PLANKS, JUNGLE_PLANKS,
                 DARK_OAK_PLANKS, MANGROVE_PLANKS, CHERRY_PLANKS, BAMBOO_PLANKS,
                 WARPED_PLANKS, CRIMSON_PLANKS, PALE_OAK_PLANKS -> true;
            default -> false;
        };
    }
}
