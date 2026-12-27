package io.pulseguard;

import com.destroystokyo.paper.event.entity.EntityPathfindEvent;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.player.PlayerInteractEntityEvent;

/** No entity scans or AI flag writes. All decisions use local event evidence. */
final class FarmGuard implements Listener {
    // Subscribe only to requested sources. The suite owns and unregisters each listener.
    void subscribe(List<Listener> target){
        if(!enabled)return;
        target.add(new Listener(){
            @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
            public void onPath(EntityPathfindEvent e){path(e);}
            @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
            public void onAdded(CreatureSpawnEvent e){added(e);}
        });
        if(villagerGap>0||animalGap>0||breeding>0||natural>0||spawner>0) target.add(new Listener(){
            @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
            public void onInteract(PlayerInteractEntityEvent e){interact(e);}
            @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
            public void onHurt(EntityDamageEvent e){hurt(e);}
        });
        if(breeding>0) target.add(new Listener(){
            @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
            public void onBreed(EntityBreedEvent e){breed(e);}
        });
        if(natural>0||spawner>0) target.add(new Listener(){
            @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
            public void onSpawn(CreatureSpawnEvent e){spawn(e);}
        });
    }

    private final Set<String> excluded;
    private final boolean enabled;
    private final int villagers, livestock, villagerGap, animalGap, grace, breeding, natural, spawner;
    private final int eventCap;
    private final long nanos;
    private final FarmCells index;
    private final FarmCells.Paths paths;
    private boolean active;
    private int work;
    private long now, spent, dropped, skippedPaths, preventedBreeding, preventedNatural, preventedSpawner;
    private long seen, exempt;

    FarmGuard(YamlConfiguration yaml, Set<String> excluded) {
        this.excluded=Set.copyOf(excluded);
        if (yaml.contains("farm") && !yaml.isConfigurationSection("farm"))
            throw new IllegalArgumentException("farm 必须是配置节");
        if (yaml.contains("farm.enabled") && !yaml.isBoolean("farm.enabled"))
            throw new IllegalArgumentException("farm.enabled 必须是布尔值");
        enabled=yaml.getBoolean("farm.enabled",true);
        villagers=number(yaml,"villager-density",16,2,256);
        livestock=number(yaml,"livestock-density",24,2,256);
        villagerGap=number(yaml,"villager-repeat-ticks",6,0,40);
        animalGap=number(yaml,"livestock-repeat-ticks",8,0,40);
        grace=number(yaml,"interaction-grace",120,20,1200);
        breeding=number(yaml,"breeding-limit",0,0,10000);
        natural=number(yaml,"natural-limit",0,0,10000);
        spawner=number(yaml,"spawner-limit",0,0,10000);
        eventCap=number(yaml,"max-events-per-tick",1200,16,50000);
        nanos=number(yaml,"budget-micros",450,50,10000)*1000L;
        int cap=number(yaml,"max-sections",2048,64,16384);
        index=enabled?new FarmCells(cap):null;
        paths=enabled?new FarmCells.Paths():null;
    }
    private static int number(YamlConfiguration cfg,String key,int def,int min,int max) {
        String path="farm."+key;
        if (!cfg.contains(path)) return def;
        int n=cfg.getInt(path);
        if (!cfg.isInt(path) || n<min || n>max)
            throw new IllegalArgumentException(path+" 必须是 "+min+" 到 "+max+" 的整数");
        return n;
    }

    void tick(long tick,Governor.Band band,boolean adaptive) {
        boolean next=enabled && adaptive && band==Governor.Band.CRITICAL;
        if (active && !next) paths.forget();
        active=next;
        if (tick!=now) {
            now=tick;
            work=0;
            spent=0;
        }
    }
    void unload(UUID id) { if(!enabled)return; index.unload(id); paths.forget(); }
    void close() { if(!enabled)return; index.clear(); paths.forget(); active=false; }
    List<String> lines() {
        if (!enabled) return List.of("农场控制已关闭");
        List<String> out=new ArrayList<>();
        out.add("农场 "+(active?"严重档干预":"采样中")+"  累计寻路 "+seen+"  抑制重复 "+skippedPaths+"  豁免 "+exempt);
        out.add("累计限制  繁殖 "+preventedBreeding+"  自然 "+preventedNatural+"  刷怪笼 "+preventedSpawner+
                "  预算放行 "+dropped+"  容量漏记 "+index.overflow());
        out.add("活跃密度前 5（区块 X/Z、分层 Y，最近两个窗口的活跃 UUID 估计，非存量）");
        for (var row:index.leaders(now,5)) {
            var k=row.key();
            out.add(k.name()+" "+k.x()+"/"+k.z()+" Y "+(k.y()*16)+"~"+(k.y()*16+15)+
                    (k.villagers()?" 村民 ":" 牲畜 ")+row.distinct()+"  寻路 "+row.paths()+"  抑制 "+row.skipped());
        }
        return out;
    }

    private boolean admitted() {
        if (work>=eventCap || spent>=nanos) { dropped++; return false; }
        work++;
        return true;
    }
    private static boolean farmEntity(Entity e) {
        return switch (e.getType()) {
            case VILLAGER,COW,PIG,CHICKEN,SHEEP -> true;
            default -> false;
        };
    }
    private static FarmCells.Key key(Entity e) {
        World w=e.getWorld();
        return new FarmCells.Key(w.getUID(),w.getName(),
                Location.locToBlock(e.getX())>>4,Location.locToBlock(e.getY())>>4,
                Location.locToBlock(e.getZ())>>4,e instanceof Villager);
    }
    private boolean dense(FarmCells.Cell cell, FarmCells.Key key) {
        return cell!=null && cell.distinct()>=(key.villagers()?villagers:livestock);
    }
    @SuppressWarnings("deprecation") // isMarkedInvulnerable is absent in the 1.21.11 API.
    private boolean protectedMob(Mob m) {
        return m instanceof Tameable || m.customName()!=null || m.isLeashed() || m.isInsideVehicle()
                || !m.isEmpty() || !m.getPersistentDataContainer().isEmpty() || !m.getScoreboardTags().isEmpty()
                || m.isInvulnerable() || m.hasMetadata("NPC") || m.getFireTicks()>0 || m.getNoDamageTicks()>0
                || m.getTarget()!=null || m.isInWater() || m.isInLava()
                || (m instanceof Villager v && (v.isTrading() || v.isSleeping()))
                || paths.protectedAt(m.getUniqueId(),now);
    }
    private boolean ordinaryParent(LivingEntity e) {
        return farmEntity(e) && e instanceof Mob m && !protectedMob(m)
                && (!(e instanceof Animals a) || a.getBreedCause()==null);
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void interact(PlayerInteractEntityEvent e) {
        if (enabled && farmEntity(e.getRightClicked()) && !excluded.contains(e.getRightClicked().getWorld().getName()))
            paths.protect(e.getRightClicked().getUniqueId(),now,grace);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void hurt(EntityDamageEvent e) {
        if (enabled && farmEntity(e.getEntity()) && !excluded.contains(e.getEntity().getWorld().getName()))
            paths.protect(e.getEntity().getUniqueId(),now,grace);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void path(EntityPathfindEvent e) {
        if (!enabled || !(e.getEntity() instanceof Mob m) || !farmEntity(m) ||
                excluded.contains(m.getWorld().getName()) || !admitted()) return;
        long start=System.nanoTime();
        try {
            seen++;
            FarmCells.Key k=key(m);
            FarmCells.Cell c=index.get(k,now,true);
            if (c==null) return;
            c.touch(m.getUniqueId(),true);
            if (!active || !dense(c,k)) return;
            int gap=k.villagers()?villagerGap:animalGap;
            if (gap==0) return;
            Location goal=e.getLoc();
            if (e.getTargetEntity()!=null || goal==null || goal.getWorld()!=m.getWorld()
                    || !(m instanceof Ageable age) || !age.isAdult()
                    || (m instanceof Animals a && a.isLoveMode()) || protectedMob(m)) {
                exempt++;
                return;
            }
            if (paths.repeated(m.getUniqueId(),k.world(),goal.getBlockX(),goal.getBlockY(),
                    goal.getBlockZ(),now,gap)) {
                e.setCancelled(true);
                c.skip();
                skippedPaths++;
            }
        } finally { spent+=System.nanoTime()-start; }
    }

    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void breed(EntityBreedEvent e) {
        if (!active || breeding==0 || e.getBreeder()!=null || !farmEntity(e.getEntity()) ||
                excluded.contains(e.getEntity().getWorld().getName()) || !admitted()) return;
        long start=System.nanoTime();
        try {
            // The child's position may still be uninitialised. Attribute to the mother.
            var k=key(e.getMother());
            var c=index.get(k,now,false);
            if (dense(c,k) && ordinaryParent(e.getMother()) && ordinaryParent(e.getFather())
                    && e.getEntity() instanceof Mob child && !protectedMob(child)
                    && c.excess(FarmCells.Cause.BREED,breeding)) {
                e.setCancelled(true);
                preventedBreeding++;
            }
        } finally { spent+=System.nanoTime()-start; }
    }

    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void spawn(CreatureSpawnEvent e) {
        if (!active || !(e.getEntity() instanceof Animals a) || !farmEntity(a)) return;
        boolean cage=e.getSpawnReason()==SpawnReason.SPAWNER;
        if (!cage && e.getSpawnReason()!=SpawnReason.NATURAL) return;
        int limit=cage?spawner:natural;
        if (limit==0 || excluded.contains(a.getWorld().getName()) || !admitted()) return;
        long start=System.nanoTime();
        try {
            var k=key(a);
            var c=index.get(k,now,false);
            if (dense(c,k) && !protectedMob(a) && c.excess(cage?FarmCells.Cause.SPAWNER:FarmCells.Cause.NATURAL,limit)) {
                e.setCancelled(true);
                if (cage) preventedSpawner++;
                else preventedNatural++;
            }
        } finally { spent+=System.nanoTime()-start; }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void added(CreatureSpawnEvent e) {
        if (!enabled || !farmEntity(e.getEntity()) ||
                excluded.contains(e.getEntity().getWorld().getName()) || !admitted()) return;
        long start=System.nanoTime();
        try {
            var c=index.get(key(e.getEntity()),now,true);
            if (c!=null) c.touch(e.getEntity().getUniqueId(),false);
        } finally { spent+=System.nanoTime()-start; }
    }
}
