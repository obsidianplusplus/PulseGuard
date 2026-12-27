package io.pulseguard;

import java.util.*;
import org.bukkit.World;
import org.bukkit.event.*;
import org.bukkit.event.world.*;

/** One fixed-size set of counters per active world, no loaded-chunk walks. */
final class ChunkFlow implements Listener {
    static final class Pressure {
        int score, silent;
        void sample(boolean hot) {
            if (hot) { score=Math.min(4,score+1); silent=0; }
            else if (++silent>=2) { score=Math.max(0,score-1); silent=0; }
        }
        boolean high(){return score>=2;}
        int extra(){return score==4?2:high()?1:0;}
    }
    private static final class WorldRate {
        final Pressure pressure=new Pressure();
        int loaded, fresh, retired, lastLoads, lastNew, lastRetired, now, limit;
        String name;
        long active;
        void commit(String name, int total, int limit,Options o,int heap) {
            this.name=name; this.now=total; this.limit=limit;
            lastLoads=loaded; lastNew=fresh; lastRetired=retired;
            boolean excess=above(loaded,o.loads()) || above(fresh,o.generated()) || above(total,limit);
            pressure.sample(excess || (heap>=o.memoryCeiling() && loaded>retired+64));
            if(pressure.high())active++;
            loaded=fresh=retired=0;
        }
    }
    private final Options o;
    private final Sensors heat;
    private final Set<String> excluded;
    private final Map<UUID,WorldRate> rates=new HashMap<>();
    private int lastLoads, lastNew, lastRetired, total, liveLoads, liveNew;
    private boolean paused;
    private String reason="等待首窗";
    ChunkFlow(Options options, Set<String> excluded) { this(options,excluded,null); }
    ChunkFlow(Options options, Set<String> excluded,Sensors sensors) { this.o=options; this.excluded=excluded; this.heat=sensors; }
    static boolean above(int value,int limit){return limit>0 && value>=limit;}
    @EventHandler(priority=EventPriority.MONITOR)
    public void load(ChunkLoadEvent e) {
        World w=e.getWorld();
        if(excluded.contains(w.getName())) return;
        WorldRate r=rates.computeIfAbsent(w.getUID(),id->new WorldRate());
        if(heat!=null)heat.load(e);
        r.loaded++; liveLoads++;
        if(e.isNewChunk()){ r.fresh++; liveNew++; }
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void discard(ChunkUnloadEvent e) {
        World w=e.getWorld();
        if(!excluded.contains(w.getName())) rates.computeIfAbsent(w.getUID(),id->new WorldRate()).retired++;
    }
    void unload(UUID id) { rates.remove(id); }
    void rotate(List<World> worlds,int heap) {
        lastLoads=lastNew=lastRetired=total=0;
        paused=false;
        for (World w:worlds) {
            if(excluded.contains(w.getName())) continue;
            WorldRate r=rates.computeIfAbsent(w.getUID(),id -> new WorldRate());
            int limit=o.budgets().getOrDefault(w.getName(),o.maxLoaded());
            r.commit(w.getName(),w.getChunkCount(),limit,o,heap);
            lastLoads+=r.lastLoads;lastNew+=r.lastNew;lastRetired+=r.lastRetired;total+=r.now;
            if(r.pressure.high()) paused=true;
        }
        liveLoads=liveNew=0;
    }
    int reduction(UUID id) {
        WorldRate r=rates.get(id);
        return !o.chunkAssist() || r==null?0:r.pressure.extra();
    }
    boolean safe(boolean ticksOK,int heap,int players) {
        reason=!ticksOK?"负载或预热":heap>=o.memoryCeiling()?"堆占用":
                o.pregenPlayers()>0 && players>o.pregenPlayers()?"在线人数":
                paused||above(liveNew,o.generated())||above(liveLoads,o.loads())?"区块压力":"允许";
        return reason.equals("允许");
    }
    String reason(){return reason;}
    int total(){return total;}
    int fresh(){return lastNew;}
    int loads(){return lastLoads;}
    String summary(){return "受监测区块 "+total+"   加载 "+lastLoads+" / 新生成 "+lastNew+
            " / 卸载 "+lastRetired+"   预生成门控 "+reason;}
    List<String> lines() {
        List<String> out=new ArrayList<>();
        out.add(summary()); out.add("按 200 tick 统计，额外降距仅用于启用了距离调节的世界");
        rates.values().stream().filter(r->r.name!=null)
             .sorted(Comparator.comparingInt((WorldRate r)->r.lastNew).thenComparingInt(r->r.lastLoads).reversed())
             .limit(12).forEach(r->out.add(r.name+"  "+r.now+(r.limit==0?"":"/"+r.limit)+
                "  载入/新建/卸载 "+r.lastLoads+"/"+r.lastNew+"/"+r.lastRetired+
                "  压力 "+r.pressure.score+"/4  建议额外降距 "+r.pressure.extra()+"  高压窗 "+r.active));
        return out;
    }
}
