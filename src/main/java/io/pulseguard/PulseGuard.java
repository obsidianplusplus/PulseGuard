package io.pulseguard;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.destroystokyo.paper.event.server.ServerTickStartEvent;
import org.bukkit.entity.Player;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.*;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import io.pulseguard.lab.ComputeEngine;
import org.bukkit.plugin.ServicePriority;
import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

public class PulseGuard extends JavaPlugin implements Listener {
    private static final List<String> COMMANDS=List.of("status","worlds","hot","history","report",
            "inspect","mode","pregen","reload","help","panel","watch","trace","bench","doctor","network",
            "farms","machines","drops","chunks","incidents","core","decor","travel","engine");
    private final ArrayDeque<Governor.Sample> history=new ArrayDeque<>();
    private final AtomicBoolean reporting=new AtomicBoolean();
    private final ChunkBroker broker=new ChunkBroker();
    public ChunkBroker chunks(){return broker;}
    private ComputeEngine computations;
    private WorldTuner tuner;
    private Sensors sensors;
    private Suite suite;
    private final Trial trial=new Trial();
    private Panel panel;
    private Governor governor;
    private Pregenerator generation;
    private Settings cfg;
    private Settings.Mode mode;
    private int phase;
    private long lastReport;
    private long lastInspect;
    private long overheadNanos, peakNanos, adjustments;

    @Override public void onEnable() {
        panel=new Panel(this,this::info);
        tuner=new WorldTuner(getLogger());
        generation=new Pregenerator(getDataFolder().toPath().resolve("pregen.checkpoint"));
        try { configure(); }
        catch (IOException | InvalidConfigurationException | RuntimeException ex) {
            getLogger().severe("无法启用，请检查 settings.yml 或原版配置。"+ex.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        startComputations();
        getServer().getPluginManager().registerEvents(this,this);
        getServer().getPluginManager().registerEvents(panel,this);
        getLogger().info("模式 "+mode+"，/pulse status 查看负载，/pulse mode observe 可还原并停止自动调节。");
    }
    private void startComputations() {
        try {
            String proof = System.getProperty("pulseguard.compute", "");
            if (proof.isBlank()) return;
            ComputeEngine engine = ComputeEngine.open(getFile().toPath(), proof);
            getServer().getServicesManager().register(ComputeEngine.class, engine, this, ServicePriority.Normal);
            computations = engine;
            getLogger().info("计算接口已注册，可用 " + engine.enabled().size() + " 项。仅在其他插件调用时执行。");
        } catch (IOException | RuntimeException | LinkageError ex) {
            getLogger().warning("计算接口未开启。请重新离线验证同一 JAR 与 Java 版本。"
                    + ex.getClass().getSimpleName());
        }
    }

    private void configure() throws IOException, InvalidConfigurationException {
        var input=ConfigFile.read(this);
        var yaml=input.values();
        Settings parsed=Settings.parse(yaml);
        Suite candidate=new Suite(parsed,yaml);
        input.commit(this);
        candidate.attach(this);
        if (suite!=null) suite.close();
        trial.cancel();
        tuner.releaseAll(getServer().getWorlds());
        cfg=parsed;
        mode=cfg.mode();
        suite=candidate;
        sensors=candidate.sensors;
        governor=new Governor(cfg.recover(),cfg.busy(),cfg.critical(),cfg.rise(),cfg.fall());
        phase=0;
        history.clear();
        peakNanos=overheadNanos=adjustments=0;
    }
    @Override public void onDisable() {
        if (computations != null) {
            computations.close();
            getServer().getServicesManager().unregister(ComputeEngine.class, computations);
            computations = null;
        }
        broker.close();
        if (generation!=null) generation.close();
        if (suite!=null) suite.close();
        if(panel!=null)panel.close();
        if (tuner!=null) tuner.releaseAll(getServer().getWorlds());
        HandlerList.unregisterAll((Listener)this);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void unload(WorldUnloadEvent e) {
        broker.unload(e.getWorld().getUID());
        generation.unload(e.getWorld().getUID());
        suite.unload(e.getWorld().getUID());
        tuner.unload(e.getWorld());
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void start(ServerTickStartEvent event) {suite.trace.begin();}

    @EventHandler(priority=EventPriority.MONITOR)
    public void tick(ServerTickEndEvent event) {
        suite.trace.end();
        broker.tick();
        Governor.Band old=governor.band();
        double duration=event.getTickDuration();
        boolean evaluated=governor.record(duration);
        boolean adaptive=mode==Settings.Mode.ADAPTIVE;
        int online=getServer().getOnlinePlayers().size();
        if(trial.recording())trial.tick(duration,online,mode.name());
        suite.advance(governor.band(),adaptive,duration);
        suite.vitals.spike(suite.elapsed,duration);
        if (++phase>=200) {
            phase=0;
            sensors.rotate();
            List<World> loaded=getServer().getWorlds();
            suite.flow.rotate(loaded,suite.vitals.heap());
            if (suite.elapsed%1200==0)tuner.retry(loaded);
            if (adaptive && suite.worldTuning && governor.sample()!=null) {
                long then=System.nanoTime();
                for (World w : loaded) tuner.step(w,cfg,governor.band(),suite.flow.reduction(w.getUID()));
                long elapsed=System.nanoTime()-then;
                overheadNanos+=elapsed;
                peakNanos=Math.max(peakNanos,elapsed);
                adjustments++;
            }
        }
        if (evaluated) {
            if (history.size()>=60) history.removeFirst();
            history.addLast(governor.sample());
            suite.vitals.add(governor.sample(),governor.p99(),online,suite.flow,old);
            if (old!=governor.band() && suite.options.notices())
                getLogger().info(mode+" 负载切换 "+old+" → "+line(governor.sample()));
            panel.refresh(governor.sample(),governor.p99(),suite.vitals.heap());
        }
        generation.tick(suite.flow.safe(governor.safeToGenerate() && !suite.burst.active(),suite.vitals.heap(),online));
    }
    private static String line(Governor.Sample s) {
        if (s==null) return "预热中，需 200 tick";
        return String.format(Locale.ROOT,"#%d %s  平均 %.2f / P95 %.2f / 峰值 %.2f ms  超过 50 ms 的 tick %d/200",
                s.ticks(),s.band(),s.average(),s.p95(),s.peak(),s.late());
    }
    private List<String> status() {
        return List.of("PulseGuard "+mode+"  "+line(governor.sample()),
                "本轮累计拦截 "+sensors.denials()+"  热点表超限漏记 "+sensors.missed(),
                String.format(Locale.ROOT,"世界调节 %d 次，平均 %.3f ms，峰值 %.3f ms",
                        adjustments,overheadNanos/1e6/Math.max(adjustments,1),peakNanos/1e6),
                suite.vitals.summary(),suite.burst.summary(),suite.flow.summary(),broker.summary(),generation.status());
    }
    private List<String> worlds() {
        List<String> lines=new ArrayList<>();
        for (World w:getServer().getWorlds()) {
            lines.add(w.getName()+"  玩家 "+w.getPlayerCount()+"  区块 "+w.getChunkCount()+
                    "  实体 "+w.getEntityCount()+"  方块实体 "+w.getTileEntityCount()+
                    "  视距/模拟 "+w.getViewDistance()+"/"+w.getSimulationDistance()+
                    "  "+(cfg.excluded().contains(w.getName())?"已排除":tuner.summary(w)));
        }
        return lines;
    }
    private List<String> hot(Hotspots.Kind filter) {
        List<String> lines=new ArrayList<>();
        if(!suite.hasSensors)return List.of("区块热点关闭。可在 settings.yml 启用 telemetry.events。");
        lines.add("上个 200 tick 窗口的事件次数（空窗时显示当前窗口），坐标为区块 X/Z");
        for (var entry:sensors.top(10,filter)) {
            World w=getServer().getWorld(entry.world());
            lines.add((w==null?"已卸载 "+entry.world():w.getName())+"  "+entry.x()+"/"+entry.z()+
                    "  "+entry.kind()+"  "+entry.count());
        }
        if (lines.size()==1) lines.add("暂无匹配事件");
        return lines;
    }
    private void inspect(CommandSender sender, String[] args) {
        World w;
        int x,z;
        if (args.length==1 && sender instanceof org.bukkit.entity.Player player) {
            Location pos=player.getLocation();
            w=player.getWorld();
            x=pos.getBlockX()>>4; z=pos.getBlockZ()>>4;
        } else if (args.length==4) {
            w=getServer().getWorld(args[1]);
            if (w==null && args[1].contains(":")) {
                NamespacedKey key=NamespacedKey.fromString(args[1]);
                if (key!=null) w=getServer().getWorld(key);
            }
            try { x=Integer.parseInt(args[2]); z=Integer.parseInt(args[3]); }
            catch (NumberFormatException ex) { sender.sendMessage("区块坐标必须为整数。"); return; }
        } else { sender.sendMessage("/pulse inspect <世界名> <区块X> <区块Z>"); return; }
        if (w==null || Math.abs((long)x)>1875000 || Math.abs((long)z)>1875000 || !w.isChunkLoaded(x,z)) {
            sender.sendMessage("世界或区块未加载，或坐标越界。不会为诊断加载区块。"); return;
        }
        long now=System.currentTimeMillis();
        if (now-lastInspect<3000) { sender.sendMessage("单区块检查冷却 3 秒。"); return; }
        Chunk chunk=w.getChunkAt(x,z,false);
        if (!chunk.isEntitiesLoaded()) { sender.sendMessage("区块的实体尚未加载，跳过本次检查。"); return; }
        lastInspect=now;
        var entities=chunk.getEntities();
        Map<String,Integer> counts=new HashMap<>();
        for (var entity:entities) counts.merge(entity.getType().name(),1,Integer::sum);
        sender.sendMessage(w.getName()+"  区块 "+x+"/"+z+"  实体 "+entities.length+"，数量前 8 类");
        counts.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey())).limit(8)
                .forEach(e -> sender.sendMessage(e.getKey()+"  × "+e.getValue()));
    }
    private List<String> info(String key) {
        return switch(key) {
            case "status" -> status();
            case "core" -> CoreInfo.lines();
            case "worlds" -> worlds();
            case "hot" -> hot(null);
            case "doctor" -> suite.vitals.advice(suite.flow,governor.band());
            case "bench" -> trial.lines();
            default -> suite.module(key);
        };
    }
    private void bench(CommandSender sender,String[] args) {
        String verb=args.length==1?"status":args[1].toLowerCase(Locale.ROOT);
        switch(verb) {
            case "a","b" -> {
                int seconds=120;
                if(args.length>2 && verb.equals("a"))try{seconds=Integer.parseInt(args[2]);}
                catch(NumberFormatException e){seconds=0;}
                sender.sendMessage(trial.start(verb.equals("b"),seconds,mode.name()));
                return;
            }
            case "cancel" -> trial.cancel();
            case "status" -> { }
            default -> {sender.sendMessage("/pulse bench <a [秒]|b|cancel|status>");return;}
        }
        trial.lines().forEach(sender::sendMessage);
    }
    private void report(CommandSender sender) {
        long now=System.currentTimeMillis();
        if (now-lastReport<10000 || !reporting.compareAndSet(false,true)) {
            sender.sendMessage("报告正在生成或处于 10 秒冷却期。"); return;
        }
        lastReport=now;
        try {
            Map<String,List<String>> groups=new LinkedHashMap<>();
            String[] keys={"status","doctor","worlds","chunks","network","farms","drops","machines","hot","incidents","trace","bench","core"};
            String[] labels={"负载概览","诊断建议","世界与视距","区块压力","网络","农场","物品合批","机器","区块热点","异常记录","主线程慢栈","对照测试","底层优化"};
            for(int i=0;i<keys.length;i++)groups.put(labels[i],List.copyOf(info(keys[i])));
            var series=suite.vitals.copy();
            String time=Instant.ofEpochMilli(now).toString();
            Path path=getDataFolder().toPath().resolve("reports").resolve("pulse-"+now+".html");
            Logger log=getLogger();
            getServer().getScheduler().runTaskAsynchronously(this,() -> {
                try {
                    Files.createDirectories(path.getParent());
                    String html=LocalReport.render(groups,series,time);
                    Files.writeString(path,html,StandardOpenOption.CREATE_NEW);
                    log.info("报告已写入 "+path);
                } catch (IOException | RuntimeException ex) {
                    log.warning("无法写入报告 "+ex);
                } finally { reporting.set(false); }
            });
            sender.sendMessage("已排队写入 "+path+"，结果见服务器日志。");
        } catch (RuntimeException ex) {
            reporting.set(false);
            sender.sendMessage("报告排队失败 "+ex.getMessage());
        }
    }
    private void mode(CommandSender sender,String[] args) {
        if (args.length!=2) { sender.sendMessage("/pulse mode <observe|adaptive>"); return; }
        Settings.Mode next;
        try { next=Settings.Mode.valueOf(args[1].toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) { sender.sendMessage("模式只能是 observe 或 adaptive"); return; }
        if (next==Settings.Mode.OBSERVE) {
            suite.clients.restore();
            tuner.releaseAll(getServer().getWorlds());
        }
        if(mode!=next) trial.cancel();
        mode=next;
        suite.mode(governor.band(),mode==Settings.Mode.ADAPTIVE);
        sender.sendMessage("当前模式 "+mode+"，重载或重启后按配置执行。独立预生成任务请用 /pulse pregen stop 停止。");
    }
    @Override public boolean onCommand(CommandSender sender, Command cmd,String label,String[] args) {
        if (!sender.hasPermission("pulseguard.admin")) { sender.sendMessage("需要 pulseguard.admin 权限"); return true; }
        String sub=args.length==0?"status":args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "status" -> status().forEach(sender::sendMessage);
            case "worlds" -> worlds().forEach(sender::sendMessage);
            case "inspect" -> inspect(sender,args);
            case "history" -> {
                if (history.isEmpty()) sender.sendMessage("尚未完成预热。");
                history.stream().skip(Math.max(0,history.size()-10)).forEach(s -> sender.sendMessage(line(s)));
            }
            case "hot" -> {
                try {
                    var k=args.length<2?null:Hotspots.Kind.valueOf(args[1].toUpperCase(Locale.ROOT));
                    hot(k).forEach(sender::sendMessage);
                } catch (IllegalArgumentException ex) { sender.sendMessage("可选类型 "+Arrays.toString(Hotspots.Kind.values())); }
            }
            case "mode" -> mode(sender,args);
            case "pregen" -> generation.command(sender,args);
            case "decor" -> Decor.command(sender,args);
            case "travel" -> broker.command(sender,args);
            case "engine" -> {
                sender.sendMessage("原生选项由离线工具单独配置，插件不会自行写服务器配置。停服后在服务器根目录运行");
                sender.sendMessage("java -jar plugins/PulseGuard-7.0.0.jar plan");
                sender.sendMessage("区块生成状态查询 "+(GenerationProbe.available()?"已支持":"本版 API 不支持，使用已加载检查和异步生成"));
            }
            case "report" -> report(sender);
            case "network","doctor","incidents","farms","machines","drops","chunks" -> info(sub).forEach(sender::sendMessage);
            case "bench" -> bench(sender,args);
            case "trace" -> suite.traceCommand(sender,args);
            case "profile" -> sender.sendMessage("已改用 settings.yml 独立开关，/pulse reload 生效。");
            case "core" -> CoreInfo.lines().forEach(sender::sendMessage);
            case "watch","panel" -> {
                if(sender instanceof Player p){
                    if(sub.equals("watch"))panel.toggle(p);
                    else panel.open(p);
                } else sender.sendMessage("游戏内玩家可以使用此命令，控制台可用 /pulse status。");
            }
            case "reload" -> {
                try {
                    configure();
                    sender.sendMessage("已按配置重载并重新预热。模式 "+mode+"，预生成任务保留。");
                } catch (IOException | InvalidConfigurationException | RuntimeException ex) {
                    sender.sendMessage("未应用新配置。"+ex.getMessage());
                }
            }
            default -> {
                sender.sendMessage("/pulse engine | decor <preview|freeze|thaw> | travel <世界> <X> <Y> <Z>");
                sender.sendMessage("/pulse panel | watch | doctor | incidents | chunks | network");
                sender.sendMessage("/pulse farms | machines | drops | bench | trace");
                sender.sendMessage("/pulse status | worlds | hot [类型] | history | report");
                sender.sendMessage("/pulse inspect [世界名 区块X 区块Z]");
                sender.sendMessage("/pulse mode <observe|adaptive> | core | reload");
                sender.sendMessage("/pulse pregen start|region|fresh|circle|ring <世界> <区块X> <区块Z> <外半径> [ring 已覆盖内半径] | pause | resume | stop | status | save | restore");
            }
        }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender sender,Command cmd,String alias,String[] args) {
        if (!sender.hasPermission("pulseguard.admin") || args.length==0) return List.of();
        List<String> options=List.of();
        if (args.length==1) options=COMMANDS;
        if (args.length==2) options=switch (args[0].toLowerCase(Locale.ROOT)) {
            case "decor" -> List.of("preview","freeze","thaw");
            case "inspect","travel" -> getServer().getWorlds().stream().map(World::getName).toList();
            case "bench" -> List.of("a","b","cancel","status");
            case "trace" -> List.of("start","stop","status");
            case "mode" -> List.of("observe","adaptive");
            case "hot" -> Arrays.stream(Hotspots.Kind.values()).map(k -> k.name().toLowerCase(Locale.ROOT)).toList();
            case "pregen" -> List.of("start","region","fresh","circle","ring","stop","pause","resume","status","save","restore");
            default -> List.of();
        };
        if (args.length==3 && args[0].equalsIgnoreCase("pregen") && (args[1].equalsIgnoreCase("start")||args[1].equalsIgnoreCase("region")||args[1].equalsIgnoreCase("fresh")||args[1].equalsIgnoreCase("circle")||args[1].equalsIgnoreCase("ring")))
            options=getServer().getWorlds().stream().map(World::getName).toList();
        String prefix=args[args.length-1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
