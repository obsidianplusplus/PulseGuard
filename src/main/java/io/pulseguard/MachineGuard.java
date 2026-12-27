package io.pulseguard;

import io.papermc.paper.event.block.BlockPreDispenseEvent;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BellRingEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.block.NotePlayEvent;
import org.bukkit.event.inventory.HopperInventorySearchEvent;
import org.bukkit.plugin.Plugin;

import java.util.*;

/** Local, per-mechanism overload protection. The observer path never edits a block or inventory. */
final class MachineGuard implements Listener {
    enum Action {
        OFF, OBSERVE, CRITICAL, BUSY;
        boolean enforce(Governor.Band band) {
            return switch (this) {
                case BUSY -> band!=Governor.Band.NORMAL;
                case CRITICAL -> band==Governor.Band.CRITICAL;
                default -> false;
            };
        }
    }

    enum Signal {
        PISTON("活塞伸展",8,12,18,true,Action.OBSERVE),
        DISPENSER("发射预检",8,16,24,true,Action.OBSERVE),
        NOTE("音符",16,48,96,true,Action.OBSERVE),
        BELL("无实体钟声",1,6,12,true,Action.OBSERVE),
        REDSTONE("红石变化",1,24,32,false,Action.OBSERVE),
        HOPPER("漏斗查找",8,250,500,false,Action.OFF),
        FLUID("水与熔岩",8,140,280,false,Action.OFF);

        final String key,title;
        final int side,rate,burst;
        final boolean controllable;
        final Action fallback;
        Signal(String title,int side,int rate,int burst,boolean controllable,Action fallback) {
            this.key=name().toLowerCase(Locale.ROOT);
            this.title=title; this.side=side;
            this.rate=rate; this.burst=burst;
            this.controllable=controllable; this.fallback=fallback;
        }
    }

    private static final Signal[] SIGNALS=Signal.values();
    private static final Set<String> PROPERTIES=Set.of("action","side","rate","burst");
    private final List<Listener> extras=new ArrayList<>();
    private final Set<String> excluded;
    private final MachineBudget[] budgets=new MachineBudget[SIGNALS.length];
    private final Action[] actions=new Action[SIGNALS.length];
    private final long[] denied=new long[SIGNALS.length];
    private boolean active,closed;
    private Governor.Band band=Governor.Band.NORMAL;
    private long clock;

    MachineGuard(YamlConfiguration c, Set<String> excluded) {
        this.excluded=Set.copyOf(excluded);
        Set<String> names=new HashSet<>(Set.of("capacity","cooldown-ticks"));
        for (Signal s:SIGNALS) names.add(s.key);
        section(c,"machines",names);
        int cap=number(c,"machines.capacity",1024,64,8192);
        if (Integer.bitCount(cap)!=1) throw new IllegalArgumentException("machines.capacity 必须是 2 的幂");
        int pause=number(c,"machines.cooldown-ticks",20,1,100);
        for (Signal s:SIGNALS) {
            String path="machines."+s.key;
            section(c,path,PROPERTIES);
            int side=number(c,path+".side",s.side,1,16);
            if (Integer.bitCount(side)!=1) throw new IllegalArgumentException(path+".side 只允许 1、2、4、8、16");
            int rate=number(c,path+".rate",s.rate,1,100000);
            int burst=number(c,path+".burst",s.burst,1,100000);
            Action a;
            try {
                a=Action.valueOf(c.getString(path+".action",s.fallback.name()).toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException bad) {
                throw new IllegalArgumentException(path+".action 应为 off、observe、critical 或 busy");
            }
            if (!s.controllable && (a==Action.BUSY || a==Action.CRITICAL))
                throw new IllegalArgumentException(path+".action 仅允许 off 或 observe");
            actions[s.ordinal()]=a;
            if (a!=Action.OFF)
                budgets[s.ordinal()]=new MachineBudget(cap,Integer.numberOfTrailingZeros(side),rate,burst,pause);
        }
    }

    private static void section(YamlConfiguration c,String name,Set<String> keys) {
        if (!c.contains(name)) return;
        ConfigurationSection child=c.getConfigurationSection(name);
        if (child==null) throw new IllegalArgumentException(name+" 必须为配置段");
        for (String key:child.getKeys(false))
            if (!keys.contains(key)) throw new IllegalArgumentException("未知配置项 "+name+"."+key);
    }
    private static int number(YamlConfiguration c,String path,int fallback,int min,int max) {
        if (!c.contains(path)) return fallback;
        if (!c.isInt(path) || c.getInt(path)<min || c.getInt(path)>max)
            throw new IllegalArgumentException(path+" 必须为 "+min+" 到 "+max+" 的整数");
        return c.getInt(path);
    }

    void tick(long tick,Governor.Band band,boolean adaptive) {
        this.clock=tick;
        this.active=adaptive;
        this.band=band;
    }

    private void track(Block block,Signal signal,Cancellable event) {
        if (closed || (event!=null && event.isCancelled())) return;
        var world=block.getWorld();
        String name=world.getName();
        if (excluded.contains(name)) return;
        int i=signal.ordinal();
        if (!budgets[i].hit(world.getUID(),name,block.getX(),block.getY(),block.getZ(),clock)) return;
        if (event!=null && active && actions[i].enforce(band)) {
            event.setCancelled(true);
            denied[i]++;
        }
    }
    private boolean enabled(Signal signal) { return budgets[signal.ordinal()]!=null; }

    private void add(Plugin plugin,Listener l) {
        extras.add(l);
        plugin.getServer().getPluginManager().registerEvents(l,plugin);
    }

    void observeRedstone(BlockRedstoneEvent e) {
        if(enabled(Signal.REDSTONE)&&e.getOldCurrent()!=e.getNewCurrent())track(e.getBlock(),Signal.REDSTONE,null);
    }
    void observeHopper(HopperInventorySearchEvent e) {
        if(enabled(Signal.HOPPER))track(e.getBlock(),Signal.HOPPER,null);
    }
    void registerExtras(Plugin plugin) {registerExtras(plugin,false,false);}
    void registerExtras(Plugin plugin,boolean sharedRedstone,boolean sharedHopper) {
        if (closed || !extras.isEmpty()) throw new IllegalStateException("机器监听器已关闭或已注册");
        try {
            if (enabled(Signal.PISTON)) add(plugin,new Listener() {
                @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
                public void onExtend(BlockPistonExtendEvent e) { track(e.getBlock(),Signal.PISTON,e); }
            });
            if (enabled(Signal.DISPENSER)) add(plugin,new Listener() {
                @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
                public void onDispense(BlockPreDispenseEvent e) { track(e.getBlock(),Signal.DISPENSER,e); }
            });
            if (enabled(Signal.NOTE)) add(plugin,new Listener() {
                @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
                public void onNote(NotePlayEvent e) { track(e.getBlock(),Signal.NOTE,e); }
            });
            if (enabled(Signal.BELL)) add(plugin,new Listener() {
                @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
                public void onBell(BellRingEvent e) {
                    if (e.getEntity()==null) track(e.getBlock(),Signal.BELL,e);
                }
            });
            if (!sharedRedstone && enabled(Signal.REDSTONE)) add(plugin,new Listener() {
                @EventHandler(priority=EventPriority.MONITOR)
                public void onRedstone(BlockRedstoneEvent e) {
                    if (e.getOldCurrent()!=e.getNewCurrent()) track(e.getBlock(),Signal.REDSTONE,null);
                }
            });
            if (!sharedHopper && enabled(Signal.HOPPER)) add(plugin,new Listener() {
                @EventHandler(priority=EventPriority.MONITOR)
                public void onSearch(HopperInventorySearchEvent e) { track(e.getBlock(),Signal.HOPPER,null); }
            });
            if (enabled(Signal.FLUID)) add(plugin,new Listener() {
                @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
                public void onFlow(BlockFromToEvent e) {
                    Material m=e.getBlock().getType();
                    if (m==Material.WATER || m==Material.LAVA) track(e.getBlock(),Signal.FLUID,null);
                }
            });
        } catch (RuntimeException error) {
            close();
            throw error;
        }
    }

    void unload(UUID world) {
        for (MachineBudget budget:budgets) if (budget!=null) budget.unload(world);
    }

    void close() {
        closed=true;
        extras.forEach(HandlerList::unregisterAll);
        extras.clear();
        for (MachineBudget budget:budgets) if (budget!=null) budget.clear();
    }

    List<String> lines() {
        List<String> result=new ArrayList<>();
        result.add("局部机器 | "+(active?"自动":"观察")+" "+band+" | 累计事件/超额/拦截，热点按本窗与上窗合计");
        for (Signal s:SIGNALS) {
            int i=s.ordinal();
            MachineBudget budget=budgets[i];
            if (budget==null) continue;
            var h=budget.hottest(clock);
            String loc=h==null?"":"  "+h.world()+" ("+h.x()+","+h.y()+","+h.z()+") 边长 "+h.side()
                    +" 事件 "+h.count()+" 超额 "+h.hits()+(h.waiting()>0?" 冷却 "+h.waiting()+"t":"");
            result.add(s.title+" "+actions[i]+" "+budget.total+"/"+budget.hits+"/"+denied[i]
                    +" 熔断触发 "+budget.trips+" 漏记 "+budget.missed+loc);
        }
        if (result.size()==1) result.add("所有机器监听均已关闭");
        return result;
    }
}
