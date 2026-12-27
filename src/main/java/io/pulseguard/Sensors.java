package io.pulseguard;

import com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent;
import com.destroystokyo.paper.event.entity.PreSpawnerSpawnEvent;
import org.bukkit.*;
import com.destroystokyo.paper.event.entity.EntityPathfindEvent;
import org.bukkit.entity.Mob;
import org.bukkit.block.Block;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.HopperInventorySearchEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.Plugin;
import java.util.*;
import static io.pulseguard.Hotspots.Kind.*;

/** Every event is synchronous. No chunk access, nearby-entity queries or world scans. */
final class Sensors {
    private final Settings cfg;
    private final boolean all;
    private final Hotspots heat;
    private final List<Listener> listeners=new ArrayList<>();
    private final long[] denied=new long[Hotspots.Kind.values().length];
    private boolean curtail;
    private long missed, skippedPaths, tick;
    private final PathBudget paths;
    Sensors(Settings settings) {this(settings,false,true);}
    Sensors(Settings settings,boolean lean,boolean all) {
        this.all=all;
        cfg=settings;
        paths=settings.pathGap()>0 ? new PathBudget(settings.pathGap()) : null;
        heat=lean?null:new Hotspots(cfg.capacity());
    }
    private void add(Plugin plugin, Listener l) {
        listeners.add(l);
        plugin.getServer().getPluginManager().registerEvents(l,plugin);
    }
    void register(Plugin plugin,MachineGuard machines) {
        if(heat==null&&paths==null)return;
        if(all||cfg.limits().get(NATURAL)>0||cfg.limits().get(SPAWNER)>0)add(plugin,new Listener(){
            @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
            public void spawn(PreCreatureSpawnEvent e){mob(e);}
        });
        if(all||cfg.limits().get(PISTON)>0)add(plugin,new Listener(){
            @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
            public void extend(BlockPistonExtendEvent e){piston(e);}
        });
        if(all||cfg.limits().get(TNT)>0)add(plugin,new Listener(){
            @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
            public void prime(TNTPrimeEvent e){tnt(e);}
        });
        if(all||cfg.limits().get(FIREWORK)>0)add(plugin,new Listener(){
            @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
            public void use(BlockDispenseEvent e){dispense(e);}
        });
        if (paths!=null) add(plugin,new Listener() {
            @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
            public void path(EntityPathfindEvent e) {
                if (!curtail || e.getTargetEntity()!=null || !(e.getEntity() instanceof Mob m)) return;
                if (!cfg.mobs().contains(m.getType().name()) || cfg.excluded().contains(m.getWorld().getName())) return;
                if (m.getTarget()!=null || m.customName()!=null || m.isLeashed() || m.isInsideVehicle()
                        || !m.isEmpty() || m instanceof org.bukkit.entity.Tameable) return;
                if (paths.suppress(m.getUniqueId(),tick)) { e.setCancelled(true); skippedPaths++; }
            }
        });
        if (cfg.redstone()) add(plugin,new Listener() {
            @EventHandler(priority=EventPriority.MONITOR)
            public void redstone(BlockRedstoneEvent e) { block(e.getBlock(),REDSTONE); machines.observeRedstone(e); }
        });
        if (cfg.drops()) add(plugin,new Listener() {
            @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
            public void drops(ItemSpawnEvent e) { at(e.getLocation(),DROPS); }
        });
        if (cfg.hopper()) add(plugin,new Listener() {
            @EventHandler(priority=EventPriority.MONITOR)
            public void hopper(HopperInventorySearchEvent e) { block(e.getBlock(),HOPPER); machines.observeHopper(e); }
        });
    }
    void unregister() {
        listeners.forEach(HandlerList::unregisterAll);
        listeners.clear();
    }
    void rotate() { if(heat==null)return; missed+=heat.missed(); heat.rotate(); }
    void update(boolean enabled) {
        tick++;
        if (curtail && !enabled && paths!=null) paths.clear();
        curtail=enabled;
    }
    List<Hotspots.Row> top(int n, Hotspots.Kind filter) { return heat==null?List.of():heat.top(n,filter); }
    long missed() { return heat==null?0:missed+heat.missed(); }
    String denials() {
        StringJoiner j=new StringJoiner(" ");
        for (var k:Hotspots.Kind.values()) if (denied[k.ordinal()]>0) j.add(k+"="+denied[k.ordinal()]);
        if (skippedPaths!=0) j.add("PATH="+skippedPaths);
        return j.length()==0?"0":j.toString();
    }

    private int hit(World w, int x, int z, Hotspots.Kind k) {
        if (w==null || cfg.excluded().contains(w.getName())) return 0;
        return heat.hit(w.getUID(),x,z,k);
    }
    private int at(Location location, Hotspots.Kind k) {
        return hit(location.getWorld(),location.getBlockX()>>4,location.getBlockZ()>>4,k);
    }
    private int block(Block b, Hotspots.Kind k) {
        return hit(b.getWorld(),b.getX()>>4,b.getZ()>>4,k);
    }
    private boolean deny(Hotspots.Kind k, int count) {
        if (!curtail || count==0) return false;
        int limit=cfg.limits().getOrDefault(k,0);
        if (limit<=0 || count<=limit) return false;
        denied[k.ordinal()]++;
        return true;
    }

    void load(ChunkLoadEvent e) {
        Chunk c=e.getChunk();
        hit(e.getWorld(),c.getX(),c.getZ(),CHUNKS);
    }
    private void mob(PreCreatureSpawnEvent e) {
        boolean spawner=e instanceof PreSpawnerSpawnEvent;
        if (!spawner && e.getReason()!=SpawnReason.NATURAL) return;
        if (!cfg.mobs().contains(e.getType().name())) return;
        var k=spawner?SPAWNER:NATURAL;
        Location l=spawner?((PreSpawnerSpawnEvent)e).getSpawnerLocation():e.getSpawnLocation();
        if (deny(k,at(l,k))) {
            e.setCancelled(true);
            e.setShouldAbortSpawn(true);
        }
    }
    private void piston(BlockPistonExtendEvent e) {
        if (deny(PISTON,block(e.getBlock(),PISTON))) e.setCancelled(true);
    }
    private void tnt(TNTPrimeEvent e) {
        if (e.getCause()==TNTPrimeEvent.PrimeCause.REDSTONE &&
                deny(TNT,block(e.getBlock(),TNT))) e.setCancelled(true);
    }
    private void dispense(BlockDispenseEvent e) {
        if (e.getBlock().getType()==Material.DISPENSER && e.getItem().getType()==Material.FIREWORK_ROCKET
                && deny(FIREWORK,block(e.getBlock(),FIREWORK))) e.setCancelled(true);
    }
}
