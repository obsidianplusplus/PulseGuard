package io.pulseguard;

import java.util.*;
import java.util.function.LongSupplier;
import java.util.function.LongConsumer;
import java.util.logging.Logger;
import org.bukkit.World;
import org.bukkit.entity.SpawnCategory;

/** A property is owned only between our first change and its rollback. */
final class WorldTuner {
    static final class Knob {
        private long original, last;
        private boolean owned, conflict;

        boolean conflict() { return conflict; }
        boolean owned() { return owned; }
        long baseline(long live) { return owned ? original : live; }

        void revise(LongSupplier read, LongConsumer write, int reduction, int floor,
                    int multiplier, boolean immediate) {
            if (conflict) return;
            long current = read.getAsLong();
            if (owned && current != last) {
                conflict=true;
                owned=false;
                return;
            }
            if (!owned) original=current;
            if (original <= 0) return;
            long target = multiplier > 1 ? Math.max(original, Math.min(1200L,
                    Math.min(1200L,original)*multiplier)) :
                    Math.min(original, Math.max((long)floor, original-reduction));
            if (target == current) return;
            long next = immediate ? target : current+Long.compare(target,current);
            write.accept(next);
            last=next;
            owned=next!=original;
            if (read.getAsLong()!=last) { conflict=true; owned=false; }
        }
        void release(LongSupplier read, LongConsumer write) {
            if (!owned) return;
            if (read.getAsLong()==last) write.accept(original);
            else conflict=true;
            owned=false;
        }
    }

    private static final class Values {
        final Knob view = new Knob(), sim = new Knob(), spawn = new Knob();
        boolean disabled, rollback;
        boolean owned() { return view.owned() || sim.owned() || spawn.owned(); }
        int conflicts() {
            return (view.conflict()?1:0)+(sim.conflict()?1:0)+(spawn.conflict()?1:0);
        }
    }

    private final Map<UUID,Values> values = new HashMap<>();
    private final Logger logger;
    WorldTuner(Logger logger) { this.logger=logger; }

    void step(World w, Settings s, Governor.Band band) {
        step(w,s,band,0);
    }
    void step(World w, Settings s, Governor.Band band, int localReduction) {
        if (s.excluded().contains(w.getName())) return;
        Values v = values.computeIfAbsent(w.getUID(),id -> new Values());
        if (v.disabled) return;
        int before=v.conflicts();
        try {
            boolean empty=w.getPlayerCount()==0;
            if (empty) band=Governor.Band.NORMAL;
            int reduction=switch (band) {
                case NORMAL -> 0;
                case BUSY -> s.mild();
                case CRITICAL -> s.severe();
            };
            if(!empty) reduction=Math.min(30, reduction+localReduction);
            int factor=switch (band) {
                case NORMAL -> 1;
                case BUSY -> s.slow();
                case CRITICAL -> s.slower();
            };
            // Never lower the view distance below the effective simulation distance.
            boolean restoring = v.view.owned() && v.view.baseline(w.getViewDistance())-reduction > w.getViewDistance();
            if (restoring && s.view()) adjustView(w,s,v,reduction);
            if (s.simulation()) {
                v.sim.revise(w::getSimulationDistance, x -> w.setSimulationDistance((int)x),
                        reduction,s.minSim(),1,false);
            }
            if (!restoring && s.view()) adjustView(w,s,v,reduction);
            if (s.pacing()) {
                v.spawn.revise(() -> w.getTicksPerSpawns(SpawnCategory.MONSTER),
                        x -> w.setTicksPerSpawns(SpawnCategory.MONSTER,(int)x),0,0,factor,true);
            }
            if (v.conflicts()>before)
                logger.warning(w.getName()+" 外部改动或 API 限制，已停止调节冲突项，直至重载。");
        } catch (RuntimeException ex) {
            v.disabled=true;
            logger.warning(w.getName()+" 调节失败，尝试还原并暂停该世界。"+ex);
            restore(w,v);
            v.rollback=v.owned();
        }
    }

    private void adjustView(World w, Settings s, Values v, int reduction) {
        v.view.revise(w::getViewDistance, x -> w.setViewDistance((int)x),
                reduction,Math.max(s.minView(),w.getSimulationDistance()),1,false);
    }
    private void attempt(World w, Runnable action) {
        try { action.run(); }
        catch (RuntimeException e) { logger.warning(w.getName()+" 还原失败，请检查世界设置。"+e); }
    }
    private void restore(World w, Values v) {
        attempt(w,() -> v.view.release(w::getViewDistance,x -> w.setViewDistance((int)x)));
        attempt(w,() -> v.sim.release(w::getSimulationDistance,x -> w.setSimulationDistance((int)x)));
        attempt(w,() -> v.spawn.release(() -> w.getTicksPerSpawns(SpawnCategory.MONSTER),
                x -> w.setTicksPerSpawns(SpawnCategory.MONSTER,(int)x)));
    }
    void release(World w) {
        Values v = values.get(w.getUID());
        if (v==null) return;
        restore(w,v);
        if (!v.owned()) values.remove(w.getUID());
        else { v.disabled=true; v.rollback=true; }
    }
    void releaseAll(List<World> worlds) {
        for (World w:worlds) release(w);
    }
    void retry(List<World> worlds) {
        for (World w:worlds) {
            Values v=values.get(w.getUID());
            if (v!=null && v.rollback) release(w);
        }
    }
    void unload(World w) {
        release(w);
        // A reloaded world with the same UUID is a new instance with fresh settings.
        values.remove(w.getUID());
    }
    String summary(World w) {
        Values v=values.get(w.getUID());
        if (v==null) return "未接管";
        if (v.rollback) return "还原待重试";
        if (!v.owned() && !v.disabled && v.conflicts()==0) return "原始设置";
        return (v.disabled?"暂停 ":"")+"接管 "+(v.view.owned()?"视距 ":"")+(v.sim.owned()?"模拟 ":"")
                +(v.spawn.owned()?"刷怪 ":"")+"冲突 "+v.conflicts();
    }
}
