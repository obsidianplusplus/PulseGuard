package io.pulseguard;

import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.*;
import org.bukkit.plugin.Plugin;
import org.bukkit.command.CommandSender;

/** Construct and validate the full candidate before touching the active instance. */
final class Suite {
    final Options options;
    final boolean lean,trackFarm,trackDrop,hasSensors;
    final boolean worldTuning,sharedRedstone,sharedHopper;
    final FarmGuard farms;
    final DropGuard drops;
    final MachineGuard machines;
    final ClientBudget clients;
    final ChunkFlow flow;
    final LagTrace trace;
    final Vitals vitals;
    final BurstFuse burst;
    final Sensors sensors;
    final List<Listener> handlers;
    long elapsed;
    Suite(Settings base,YamlConfiguration advanced) {
        for(String section:List.of("network","chunks","diagnostics"))
            if(advanced.contains(section) && !advanced.isConfigurationSection(section))
                throw new IllegalArgumentException(section+" 必须是配置节");
        options=Options.read(advanced);
        lean=!Options.flag(advanced,"telemetry.events",false);
        boolean needHeat=!lean || base.redstone() || base.drops() || base.hopper() ||
                base.limits().values().stream().anyMatch(v->v>0);
        hasSensors=needHeat||base.pathGap()>0;
        worldTuning=base.view() || base.simulation() || base.pacing();
        trackFarm=Options.flag(advanced,"farm.enabled",true);
        trackDrop=Options.flag(advanced,"drops.enabled",true);
        burst=new BurstFuse(Options.number(advanced,"diagnostics.burst-ms",125,0,2000),
                Options.number(advanced,"diagnostics.burst-ticks",8,3,20),
                Options.number(advanced,"diagnostics.burst-hold",80,10,600));
        Set<String> excluded=base.excluded();
        farms=new FarmGuard(advanced,excluded);
        drops=new DropGuard(advanced,excluded);
        machines=new MachineGuard(advanced,excluded);
        clients=new ClientBudget(options,excluded);
        sensors=new Sensors(base,!needHeat,!lean);
        flow=new ChunkFlow(options,excluded,lean?null:sensors);
        sharedRedstone=base.redstone();sharedHopper=base.hopper();
        trace=new LagTrace(options.traceMs());
        vitals=new Vitals(options);
        List<Listener> active=new ArrayList<>();
        if(trackFarm)farms.subscribe(active);
        if(trackDrop)drops.subscribe(active);
        if(options.clients())active.add(clients);
        active.add(flow);
        handlers=List.copyOf(active);
        mode(Governor.Band.NORMAL,base.mode()==Settings.Mode.ADAPTIVE);
    }
    void attach(Plugin plugin) {
        try {
            sensors.register(plugin,machines);
            for (Listener listener : handlers)plugin.getServer().getPluginManager().registerEvents(listener,plugin);
            machines.registerExtras(plugin,sharedRedstone,sharedHopper);
            if(options.clients())clients.load(plugin.getServer().getOnlinePlayers());
        } catch(RuntimeException ex) {close();throw ex;}
    }
    void mode(Governor.Band band,boolean adaptive) {

        if (burst.active()) band=Governor.Band.CRITICAL;
        if(hasSensors)sensors.update(adaptive && band==Governor.Band.CRITICAL);
        machines.tick(elapsed,band,adaptive);
        if(trackFarm)farms.tick(elapsed,band,adaptive);
        if(trackDrop)drops.tick(elapsed,band,adaptive);
    }
    void advance(Governor.Band band,boolean adaptive,double ms) {
        elapsed++;
        if(elapsed>200 && burst.update(ms))vitals.burst(elapsed);
        mode(band,adaptive);
        if(options.clients())clients.tick(elapsed,band,adaptive);
    }
    void unload(UUID world) {
        flow.unload(world);farms.unload(world);drops.unload(world);machines.unload(world);
    }
    void close() {
        trace.stop();
        handlers.forEach(HandlerList::unregisterAll);
        sensors.unregister();
        clients.restore();farms.close();drops.close();machines.close();
    }
    List<String> module(String sub) {
        return switch(sub){
            case "network"->List.of(clients.summary());
            case "chunks"->flow.lines();
            case "farms"->farms.lines();
            case "drops"->drops.lines();
            case "machines"->machines.lines();
            case "incidents"->vitals.history();
            case "trace"->trace.lines();
            default->List.of();
        };
    }
    void traceCommand(CommandSender sender,String[] args){
        String op=args.length>1?args[1].toLowerCase(Locale.ROOT):"status";
        switch(op){
            case "stop"->trace.stop();
            case "start"->{
                int seconds=60;
                if(args.length>2)try{seconds=Integer.parseInt(args[2]);}catch(NumberFormatException ex){seconds=0;}
                if(!trace.start(seconds)){sender.sendMessage("采样正在运行或时长超出 10–300 秒。");return;}
                sender.sendMessage("已开启 "+seconds+" 秒本地主线程采样，阈值 "+options.traceMs()+" ms。");
                return;
            }
            case "status"->{}
            default->{sender.sendMessage("/pulse trace <start [秒]|stop|status>");return;}
        }
        trace.lines().forEach(sender::sendMessage);
    }
}
