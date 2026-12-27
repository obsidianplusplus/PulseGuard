package io.pulseguard;

import java.util.Locale;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.UUID;
import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.command.CommandSender;

/** Main-thread only. The parent command checks pulseguard.admin. */
final class Pregenerator {
    private static final String USAGE =
            "用法 /pulse pregen start|region|fresh|circle <世界名> <中心区块X> <中心区块Z> <半径1..128>"
            + " 或 /pulse pregen ring <世界名> <区块X> <区块Z> <外半径> <已覆盖内半径> 或 /pulse pregen <pause|resume|stop|status|save|restore>";
    private final Queue queue = new Queue();
    private final Path checkpoint;
    Pregenerator(Path checkpoint) {this.checkpoint=checkpoint;}

    record Snapshot(UUID world,int x,int z,int radius,int completed,boolean region,boolean fresh,int inner) {
        Snapshot(UUID world,int x,int z,int radius,int completed,boolean region,boolean fresh) {
            this(world,x,z,radius,completed,region,fresh,Area.SQUARE);
        }
        Snapshot {
            Area area=new Area(world,"",x,z,radius,inner);
            if(area.round()&&(!region||fresh))throw new IllegalArgumentException("圆形与环形只支持区域遍历");
            if(completed<0 || completed>=area.total())throw new IllegalArgumentException("无有效剩余任务");
        }
        String encode(){
            if(inner!=Area.SQUARE)return "PG6D "+world+" "+x+" "+z+" "+radius+" "+completed+" "+inner;
            return (fresh?"PG3F ":region?"PG3R ":"PG2 ")+world+" "+x+" "+z+" "+radius+" "+completed;}
        static Snapshot parse(String text) {
            String[] a=text.strip().split(" ");
            if(a.length==7&&a[0].equals("PG6D")){
                int inner=Integer.parseInt(a[6]);
                if(inner< -1)throw new IllegalArgumentException("内半径无效");
                return new Snapshot(UUID.fromString(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]),
                        Integer.parseInt(a[4]),Integer.parseInt(a[5]),true,false,inner);
            }
            if(a.length!=6 || (!a[0].equals("PG2") && !a[0].equals("PG3R") && !a[0].equals("PG3F")))throw new IllegalArgumentException("进度格式错误");
            return new Snapshot(UUID.fromString(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]),
                    Integer.parseInt(a[4]),Integer.parseInt(a[5]),!a[0].equals("PG2"),a[0].equals("PG3F"));
        }
    }
    private void store() throws IOException {
        Snapshot s=queue.snapshot();
        Path tmp=Files.createTempFile(checkpoint.getParent(),"pg-",".tmp");
        try {
            Files.writeString(tmp,s.encode());
            try {Files.move(tmp,checkpoint,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,checkpoint,StandardCopyOption.REPLACE_EXISTING);}
        } finally {Files.deleteIfExists(tmp);}
    }
    private void restore(CommandSender sender) throws IOException {
        if(!Files.isRegularFile(checkpoint,LinkOption.NOFOLLOW_LINKS) || Files.size(checkpoint)>256) {
            sender.sendMessage("进度文件不存在或无效。");return;
        }
        Snapshot snap=Snapshot.parse(Files.readString(checkpoint));
        World world=Bukkit.getWorld(snap.world());
        if(world==null){sender.sendMessage("进度对应的世界尚未加载。");return;}
        Area area=new Area(snap.world(),world.getName(),snap.x(),snap.z(),snap.radius(),snap.inner());
        if(!insideBorder(world,area)){sender.sendMessage("原范围已超出世界边界。");return;}
        if(!queue.from(snap,world.getName())){sender.sendMessage("请先停止当前任务并等待在途请求结束。");return;}
        sender.sendMessage(status()+"。请核对后执行 /pulse pregen resume。");
    }

    void command(CommandSender sender, String[] args) {
        boolean ring=args.length==7&&"ring".equalsIgnoreCase(args[1]);
        boolean circle=args.length==6&&"circle".equalsIgnoreCase(args[1]);
        if (ring||circle||(args.length == 6 && ("start".equalsIgnoreCase(args[1])||"region".equalsIgnoreCase(args[1])||"fresh".equalsIgnoreCase(args[1])))) {
            try {
                int x = Integer.parseInt(args[3]);
                int z = Integer.parseInt(args[4]);
                int radius = Integer.parseInt(args[5]);
                World world = Bukkit.getWorld(args[2]);
                if (world == null && args[2].contains(":")) {
                    NamespacedKey key = NamespacedKey.fromString(args[2]);
                    if (key != null) world = Bukkit.getWorld(key);
                }
                if (world == null) {
                    sender.sendMessage("找不到已加载的世界 " + args[2]);
                    return;
                }
                int hole=ring?Integer.parseInt(args[6]):circle?-1:Area.SQUARE;
                if(ring&&hole<0)throw new IllegalArgumentException("已覆盖内半径必须为 0 到外半径减一");
                Area area = new Area(world.getUID(), world.getName(), x, z, radius,hole);
                if (!insideBorder(world, area)) {
                    sender.sendMessage("预生成范围超出世界边界，请缩小半径或移动中心。");
                } else if (!queue.start(area,!"start".equalsIgnoreCase(args[1]),"fresh".equalsIgnoreCase(args[1]))) {
                    sender.sendMessage("无法开始新任务。" + status());
                } else {
                    sender.sendMessage(status() + "。停止任务不会撤销已生成的区块。");
                }
            } catch (NumberFormatException ex) {
                sender.sendMessage("请使用整数区块坐标及半径。" + USAGE);
            } catch (IllegalArgumentException ex) {
                sender.sendMessage(ex.getMessage());
            }
            return;
        }
        if (args.length != 2) {
            sender.sendMessage(USAGE);
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "save", "restore" -> {
                try {
                    if(args[1].equalsIgnoreCase("save")){store();sender.sendMessage("已保存预生成进度，仅保留最近一次手动保存。");}
                    else restore(sender);
                } catch (IOException | IllegalArgumentException | IllegalStateException ex) {
                    sender.sendMessage("预生成进度操作失败。"+ex.getMessage());
                }
                return;
            }
            case "pause" -> queue.pause(true);
            case "resume" -> queue.pause(false);
            case "stop" -> queue.stop("已停止");
            case "status" -> { }
            default -> {
                sender.sendMessage(USAGE);
                return;
            }
        }
        sender.sendMessage(status());
    }

    void tick(boolean safe) {
        if (!queue.active) {
            // Only a draining request or a recent stop needs work while idle.
            if (queue.pending != null || queue.cooldown > 0) queue.advance(safe);
            return;
        }
        Area area = queue.area;
        World world = Bukkit.getWorld(area.id());
        if (world == null) {
            queue.unload(area.id());
            return;
        }
        Point next = queue.advance(safe);
        if (next == null) return;
        try {
            if (!insideBorder(world, area)) {
                queue.stop("世界边界已变化，任务终止");
                return;
            }
            // No plugin tickets, synchronous generation checks or forced unloads.
            queue.dispatch(next,new GenerationProbe.PaperAccess(world));
        } catch (RuntimeException ex) {
            queue.stop("区块请求失败，任务终止 (" + ex.getClass().getSimpleName() + ")");
        }
    }

    private static boolean insideBorder(World world, Area area) {
        WorldBorder border = world.getWorldBorder();
        Location center = border.getCenter();
        return area.inside(center.getX(), center.getZ(), border.getSize());
    }

    String status() {
        return queue.status();
    }

    void unload(UUID world) { queue.unload(world); }

    void close() {
        queue.close();
    }

    record Point(int x, int z) {}

    record Area(UUID id, String name, int x, int z, int radius,int inner) {
        static final int SQUARE=-2;
        private static final int[] DISK=diskCounts();
        Area(UUID id,String name,int x,int z,int radius){this(id,name,x,z,radius,SQUARE);}
        private static int[] diskCounts(){
            int[] a=new int[129];
            for(int r=0;r<a.length;r++)for(int dx=-r;dx<=r;dx++)
                a[r]+=2*(int)Math.sqrt(r*r-dx*dx)+1;
            return a;
        }
        boolean round(){return inner!=SQUARE;}
        boolean includes(int cx,int cz){
            if(!round())return true; // RegionWalk has already clipped to the square.
            int dx=cx-x,dz=cz-z,d2=dx*dx+dz*dz;
            return d2<=radius*radius && (inner==-1||d2>inner*inner);
        }
        private static final int LIMIT = 29_999_984;

        Area {
            if (radius < 1 || radius > 128) throw new IllegalArgumentException("区块半径必须在 1 到 128 之间。");
            if(inner<SQUARE||inner>=radius)throw new IllegalArgumentException("已覆盖内半径必须小于外半径");
            if (!fits(x, radius, 0, LIMIT) || !fits(z, radius, 0, LIMIT)) {
                throw new IllegalArgumentException("预生成范围超出游戏坐标上限。");
            }
        }

        private static boolean fits(int chunk, int radius, double center, double halfSize) {
            long min = ((long) chunk - radius) * 16;
            long end = ((long) chunk + radius + 1) * 16;
            return min >= center - halfSize && end <= center + halfSize;
        }

        boolean inside(double centerX, double centerZ, double size) {
            return fits(x, radius, centerX, size / 2) && fits(z, radius, centerZ, size / 2);
        }

        int total() {
            if(round())return DISK[radius]-(inner<0?0:DISK[inner]);
            int side = radius * 2 + 1;
            return side * side;
        }

        // Walk square rings from the center outwards, with constant memory.
        Point at(int index) {
            Objects.checkIndex(index, total());
            if (index == 0) return new Point(x, z);
            int r = ((int) Math.sqrt(index) + 1) / 2;
            int edge = 2 * r;
            int offset = index - (edge - 1) * (edge - 1);
            int step = offset % edge + 1;
            return switch (offset / edge) {
                case 0 -> new Point(x - r + step, z - r);
                case 1 -> new Point(x + r, z - r + step);
                case 2 -> new Point(x + r - step, z + r);
                default -> new Point(x - r, z + r - step);
            };
        }
    }

    /** Polling avoids retaining plugin, world or sender references in completion callbacks. */
    static final class Queue {
        private static final int INTERVAL = 4;
        static final long BUDGET_NS = 250_000L;
        private final LongSupplier nanos;
        private final ProbeWindow probes = new ProbeWindow();
        private int queries, remaining;
        private long tick, deadline;
        Queue() { this(System::nanoTime); }
        Queue(LongSupplier nanos) { this.nanos = nanos; }
        private Area area;
        private CompletableFuture<?> pending;
        private RegionWalk region;
        private int completed,alreadyLoaded,alreadyGenerated,requests;
        private boolean checking,forceLoad,probeFailed,fresh;
        private int cooldown;
        private boolean active;
        private boolean paused;
        private boolean safe;
        private boolean closed;
        private String outcome = "空闲";

        Snapshot snapshot() {
            if(!active || area==null)throw new IllegalStateException("没有可保存的活动任务。");
            return new Snapshot(area.id,area.x,area.z,area.radius,completed,region!=null,fresh,area.inner);
        }
        boolean from(Snapshot snap,String name) {
            if(!start(new Area(snap.world,name,snap.x,snap.z,snap.radius,snap.inner),snap.region,snap.fresh))return false;
            completed=snap.completed;
            paused=true;
            return true;
        }

        boolean start(Area request) {return start(request,false);}
        boolean start(Area request,boolean regional) {return start(request,regional,false);}
        boolean start(Area request,boolean regional,boolean blankMap) {
            if (closed || active || pending != null) return false;
            if(request.round()&&(!regional||blankMap))throw new IllegalArgumentException("错误的圆形遍历方式");
            fresh=blankMap;
            probes.reset(regional && !blankMap);
            queries=0;
            region=regional?new RegionWalk(request):null;
            alreadyLoaded=alreadyGenerated=requests=0;
            checking=forceLoad=probeFailed=false;
            area = request;
            completed = 0;
            active = true;
            paused = false;
            safe = true;
            return true;
        }

        void pause(boolean value) {
            if (active) paused = value;
        }

        void stop(String reason) {
            if (active) {
                active = false;
                outcome = reason;
                probes.clear();
            }
        }

        private void finishPoint(){
            forceLoad=false;
            remaining--;
            if(++completed==area.total())stop("已完成");
        }
        void skipLoaded(){
            cooldown=0;
            alreadyLoaded++;
            finishPoint();
        }
        void checking(CompletableFuture<?> future){
            checking(future,tick+ProbeWindow.TIMEOUT);
        }
        private void checking(CompletableFuture<?> future,long expires){
            checking=true;
            deadline=expires;
            pending=Objects.requireNonNull(future);
            cooldown=0;
        }
        void submitted(CompletableFuture<?> future) {
            if (!closed) {
                requests++; forceLoad=false;
                pending = Objects.requireNonNull(future);
            }
        }

        void unload(UUID id) {
            if (area==null || !area.id().equals(id)) return;
            stop("世界已卸载，任务终止");
            pending=null;
        }

        Point advance(boolean safe) {
            if (closed) return null;
            this.safe = safe;
            tick++;
            remaining = ProbeWindow.CAPACITY;
            if (cooldown > 0) cooldown--;
            if (pending != null) {
                if (!pending.isDone() && (!checking || tick < deadline)) return null;
                CompletableFuture<?> result = pending;
                pending = null;
                if (!active) return null;
                if(checking){
                    checking=false;
                    resolveState(result);
                } else try {
                    if (result.getNow(null) == null) {
                        stop("未取得区块，任务终止");
                    } else finishPoint();
                } catch (CancellationException | CompletionException ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    stop("生成失败，任务终止 (" + cause.getClass().getSimpleName() + ")");
                }
            }
            return next();
        }

        private Point at(int index) {return region==null?area.at(index):region.at(index);}

        // Do not advance time here. A batch of adjacent skips counts as one tick.
        private Point next() {
            if (!active || paused || !safe || cooldown!=0 || remaining<=0) return null;
            cooldown = INTERVAL;
            return at(completed);
        }

        private void resolveState(CompletableFuture<?> future) {
            boolean complete = false;
            if (!future.isDone()) {
                // A timeout drops only our reference. Paper may still own that work.
                probeFailed = true;
            } else {
                try {
                    complete = GenerationProbe.full(future.getNow(null));
                } catch (CancellationException | CompletionException failure) {
                    probeFailed = true;
                }
            }
            probes.resolved(complete);
            if (complete) {
                alreadyGenerated++;
                finishPoint();
            } else forceLoad = true;
        }

        // Called after advance() and a single border validation. Only metadata can run
        // concurrently. Each accepted entry covers exactly one contiguous walk index.
        void dispatch(Point point,GenerationProbe.Access io) {
            final long started = nanos.getAsLong();
            int planned = 0;
            final boolean supports = !fresh && !probeFailed && io.supportsState();
            while (point!=null && active && !paused && safe) {
                if (!forceLoad && supports && !probeFailed) {
                    while (probes.canAdd() && planned<ProbeWindow.CAPACITY
                            && completed+probes.size()<area.total()) {
                        if (planned>0 && nanos.getAsLong()-started>=BUDGET_NS) break;
                        Point p=probes.size()==0?point:at(completed+probes.size());
                        if (io.loaded(p)) probes.add(null,tick);
                        else {
                            CompletableFuture<?> state;
                            try { state=io.state(p); }
                            catch (RuntimeException unavailable) {state=null;}
                            if (state==null) {
                                probeFailed=true;
                                break;
                            }
                            queries++;
                            probes.add(state,tick);
                        }
                        planned++;
                    }
                    if (probes.size()==0 && !probeFailed) {
                        // Exhausted this tick's planning budget. Don't convert a deferred
                        // status query into an expensive unconditional chunk load.
                        cooldown=0;
                        return;
                    }
                }
                if (!forceLoad && probes.size()>0) {
                    long expires=probes.deadline();
                    CompletableFuture<?> state=probes.take();
                    if (state==null) skipLoaded();
                    else if (!state.isDone() && tick<expires) {
                        checking(state,expires);
                        return;
                    } else {
                        cooldown=0;
                        resolveState(state);
                    }
                } else if (io.loaded(point)) {
                    // Recheck after a negative asynchronous probe. Neighbor generation
                    // may have loaded this target in the meantime.
                    skipLoaded();
                } else {
                    submitted(io.load(point));
                    return;
                }
                if (remaining<=0 || nanos.getAsLong()-started>=BUDGET_NS) return;
                point=next();
            }
        }

        String status() {
            String state = !active ? outcome : paused ? "手动暂停" : safe ? "运行中" : "等待负载降低";
            String progress = area == null ? "" : " " + area.name() + " 中心区块 (" + area.x() + ", "
                    + area.z() + ") 半径 " + area.radius() + "，已处理 " + completed + "/" + area.total();
            return "区块预生成 " + state + progress + (area==null?"":(area.round()?(area.inner==-1?" 圆形":" 环形，跳过内半径 "+area.inner):fresh?" 新图区域曲线":region==null?" 同心环":" 区域曲线")+
                    " | 本次跳过已载入 "+alreadyLoaded+" 已生成 "+alreadyGenerated+" 异步加载请求 "+requests+
                    " 状态查询 "+queries+" 前瞻暂存 "+(probes.size()+(checking&&pending!=null?1:0))+
                    (probeFailed?" 状态查询失败或超时，已回退":"")) + (pending == null ? "" : "，等待 1 个在途请求");
        }

        void close() {
            active = false;
            closed = true;
            probes.clear();
            outcome = "已停用";
            pending = null;
            region=null;
            area = null;
        }
    }
}
