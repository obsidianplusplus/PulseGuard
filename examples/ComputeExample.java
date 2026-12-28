package example.pulseguard;

import io.pulseguard.lab.ComputeEngine;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Read-only Paper example for /pgsnapshot. Compile against the Paper API and
 * PulseGuard 7.1+ as compile-only dependencies. Package example-plugin.yml as
 * plugin.yml. Never copy the PulseGuard classes into this plugin.
 *
 * This is a consumer example for a test server. It does not constitute a benchmark.
 * It installs no event hooks, captures no persistent data and does not load chunks.
 */
public final class ComputeExample extends JavaPlugin {
    private static final int WIDTH = 9;
    private static final double RADIUS = 64;

    private record Peer(String name, Location pos, GameMode mode) {}
    private record Snapshot(Location origin, Peer[] peers, boolean[] loaded,
                            int[] slots, int[] room, String material, int quantity) {}
    private record Report(int nearby, String survival, String creative, int centers, int accepted) {}

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equals("pgsnapshot") || args.length != 0) return false;
        if (!Bukkit.isPrimaryThread()) return true;
        if (!(sender instanceof Player p) || !p.hasPermission("pgexample.snapshot") || !p.isOnline()) {
            sender.sendMessage("An online player with pgexample.snapshot is required.");
            return true;
        }
        Snapshot snapshot = capture(p);
        Report report;
        try {
            Ops ops = getServer().getPluginManager().isPluginEnabled("PulseGuard")
                    ? Bridge.resolve() : new Ops();
            report = evaluate(snapshot, ops);
        } catch (LinkageError | RuntimeException unavailable) {
            // A service may have disappeared or rejected this request. Recompute
            // from the same snapshot and never issue a second world query.
            report = evaluate(snapshot, new Ops());
        }
        p.sendMessage("Mutually visible players within 64 blocks (exclusive) = " + report.nearby
                + ". Nearest by block position in survival = " + report.survival
                + ", creative = " + report.creative + ".");
        p.sendMessage("Loaded 3x3 centers in local 9x9 = " + report.centers + "/49.");
        p.sendMessage("Storage space for an extra stack of " + snapshot.material + " = "
                + report.accepted + "/" + snapshot.quantity + ". No items moved.");
        return true;
    }

    private static Snapshot capture(Player viewer) {
        Location here = viewer.getLocation();
        World world = viewer.getWorld();
        List<Peer> peers = new ArrayList<>();
        for (Player peer : world.getPlayers()) {
            if (peer.getUniqueId().equals(viewer.getUniqueId()) || !peer.isOnline()
                    || !viewer.canSee(peer) || !peer.canSee(viewer)) continue;
            Location pos = peer.getLocation();
            if (pos.getWorld() == world && Double.isFinite(pos.getX())
                    && Double.isFinite(pos.getY()) && Double.isFinite(pos.getZ())) {
                peers.add(new Peer(peer.getName(), pos, peer.getGameMode()));
            }
        }
        peers.sort(Comparator.comparingDouble((Peer peer) -> peer.pos.getX()).thenComparing(Peer::name));

        boolean[] loaded = new boolean[WIDTH*WIDTH];
        int x0 = (here.getBlockX() >> 4) - WIDTH/2, z0 = (here.getBlockZ() >> 4) - WIDTH/2;
        for (int z = 0; z < WIDTH; z++) for (int x = 0; x < WIDTH; x++)
            loaded[z*WIDTH+x] = world.isChunkLoaded(x0 + x, z0 + z);

        var inv = viewer.getInventory();
        ItemStack sample = inv.getItemInMainHand();
        if (sample.getType().isAir()) sample = new ItemStack(Material.STONE);
        int cap = Math.min(sample.getMaxStackSize(), inv.getMaxStackSize());
        ItemStack[] storage = inv.getStorageContents();
        int[] slots = new int[storage.length], room = new int[storage.length];
        for (int i = 0; i < storage.length; i++) {
            ItemStack stack = storage[i];
            if (stack == null || stack.getType().isAir()) {
                slots[i] = -1;
                room[i] = cap;
            } else if (sample.isSimilar(stack)) {
                slots[i] = 0;
                room[i] = Math.max(0, cap - stack.getAmount());
            } else slots[i] = 1;
        }
        return new Snapshot(here, peers.toArray(Peer[]::new), loaded, slots, room,
                sample.getType().name(), sample.getMaxStackSize());
    }

    private static Report evaluate(Snapshot s, Ops ops) {
        int n = s.peers.length;
        double[] x = new double[n], y = new double[n], z = new double[n];
        for (int i = 0; i < n; i++) {
            Location pos = s.peers[i].pos;
            x[i] = pos.getX();
            y[i] = pos.getY();
            z[i] = pos.getZ();
        }
        BitSet nearby = ops.nearby(x, y, z, s.origin);
        long[] groups = new long[n], squared = new long[n];
        for (int i = nearby.nextSetBit(0); i >= 0; i = nearby.nextSetBit(i+1)) {
            Peer peer = s.peers[i];
            groups[i] = peer.mode == GameMode.SURVIVAL ? 1L : peer.mode == GameMode.CREATIVE ? 2L : 0L;
            long dx = (long)peer.pos.getBlockX() - s.origin.getBlockX();
            long dy = (long)peer.pos.getBlockY() - s.origin.getBlockY();
            long dz = (long)peer.pos.getBlockZ() - s.origin.getBlockZ();
            squared[i] = dx*dx + dy*dy + dz*dz;
        }
        int[] best = ops.nearest(groups, squared);
        return new Report(nearby.cardinality(), best[0] < 0 ? "none" : s.peers[best[0]].name,
                best[1] < 0 ? "none" : s.peers[best[1]].name, ops.centers(s.loaded),
                s.quantity - ops.leftover(s.slots, s.room, s.quantity));
    }

    // Standalone reference behavior. No PulseGuard types in these signatures.
    private static class Ops {
        BitSet nearby(double[] x, double[] y, double[] z, Location here) {
            BitSet bits = new BitSet();
            for (int i = 0; i < x.length; i++) {
                double dx = x[i]-here.getX(), dy = y[i]-here.getY(), dz = z[i]-here.getZ();
                if (dx*dx+dy*dy+dz*dz < RADIUS*RADIUS) bits.set(i);
            }
            return bits;
        }
        int[] nearest(long[] groups, long[] squared) {
            int[] best = {-1, -1};
            for (int g = 0; g < 2; g++) for (int i = 0; i < groups.length; i++)
                if ((groups[i] & (1L<<g)) != 0 && (best[g] < 0 || squared[i] < squared[best[g]])) best[g] = i;
            return best;
        }
        int centers(boolean[] loaded) {
            int count = 0;
            for (int z = 1; z < WIDTH-1; z++) for (int x = 1; x < WIDTH-1; x++) {
                boolean all = true;
                for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++)
                    all &= loaded[(z+j)*WIDTH+x+i];
                if (all) count++;
            }
            return count;
        }
        int leftover(int[] slots, int[] room, int quantity) {
            for (int wanted = 0; wanted >= -1; wanted--) for (int i = 0; i < slots.length; i++) {
                if (slots[i] == wanted && room[i] > 0) quantity -= Math.min(quantity, room[i]);
                if (quantity == 0) return 0;
            }
            return quantity;
        }
    }

    // Isolate linkage so a missing plugin or older API can use the standalone path.
    private static final class Bridge extends Ops {
        private final ComputeEngine engine;
        private Bridge(ComputeEngine engine) { this.engine = engine; }

        static Ops resolve() {
            var engine = Bukkit.getServicesManager().load(ComputeEngine.class);
            return engine == null ? new Ops() : new Bridge(engine);
        }
        @Override BitSet nearby(double[] x, double[] y, double[] z, Location here) {
            if (!engine.available("N014")) return super.nearby(x, y, z, here);
            BitSet hits = new BitSet();
            engine.nearbyReceivers(x, y, z, here.getX(), here.getY(), here.getZ(), RADIUS, hits::set);
            return hits;
        }
        @Override int[] nearest(long[] groups, long[] squared) {
            if (!engine.available("E017")) return super.nearest(groups, squared);
            return engine.nearestByNeed(groups, squared, 2);
        }
        @Override int centers(boolean[] loaded) {
            if (!engine.available("W003")) return super.centers(loaded);
            return engine.completeCenters(WIDTH, WIDTH, loaded, 1).cardinality();
        }
        @Override int leftover(int[] slots, int[] room, int quantity) {
            if (!engine.available("M002")) return super.leftover(slots, room, quantity);
            return engine.planInsertion(slots, room, 0, quantity).leftover();
        }
    }
}
