package io.pulseguard;

import java.lang.management.*;
import java.util.*;

final class Vitals {
    record Point(long tick,double mean,double p95,double p99,double max,int late,String stage,int heap,
                 long gc,int players,int chunks,int loads,int created) {}
    private final List<GarbageCollectorMXBean> collectors=ManagementFactory.getGarbageCollectorMXBeans();
    private final ArrayDeque<Point> series=new ArrayDeque<>();
    private final ArrayDeque<String> incidents=new ArrayDeque<>();
    private long previousGC;
    private int heap;
    private long used,limit,delta;
    private long lastSpike=-200,spikeCount;
    private double maxSpike;
    private final Options opts;
    Vitals(Options opts){this.opts=opts;memory();delta=0;}
    private void memory() {
        Runtime rt=Runtime.getRuntime();
        used=(rt.totalMemory()-rt.freeMemory())>>20;
        limit=Math.max(1,rt.maxMemory()>>20);
        heap=(int)Math.min(100,used*100/limit);
        long total=0;
        for(var bean:collectors) total+=Math.max(0,bean.getCollectionTime());
        delta=Math.max(0,total-previousGC);
        previousGC=total;
    }
    void spike(long tick,double duration) {
        if(duration<opts.spikeMs())return;
        spikeCount++;
        if(tick-lastSpike>=100) {
            lastSpike=tick;maxSpike=duration;
            note(String.format(Locale.ROOT,"#%d  慢 tick %.1f ms",tick,duration));
        } else if(duration>maxSpike) {
            maxSpike=duration;
            if (!incidents.isEmpty() && incidents.getLast().startsWith("#"+lastSpike+"  慢 tick")) {
                incidents.removeLast();note(String.format(Locale.ROOT,"#%d  慢 tick 峰值 %.1f ms",lastSpike,maxSpike));
            }
        }
    }
    private void note(String value){if(incidents.size()>=32)incidents.removeFirst();incidents.addLast(value);}
    void burst(long tick){note("#"+tick+"  连续慢帧，触发快速保护窗口。");}
    void add(Governor.Sample sample,double p99,int players,ChunkFlow chunks,Governor.Band previous) {
        memory();
        if(series.size()>=360)series.removeFirst();
        series.addLast(new Point(sample.ticks(),sample.average(),sample.p95(),p99,sample.peak(),
                sample.late(),sample.band().name(),heap,delta,players,chunks.total(),chunks.loads(),chunks.fresh()));
        if(sample.band()!=previous)
            note("#"+sample.ticks()+"  "+previous+" → "+sample.band()+"   玩家 "+players+"   堆 "+heap+"%   GC "+delta+" ms   "+chunks.summary());
    }
    int heap(){return heap;}
    List<Point> copy(){return List.copyOf(series);}
    List<String> history(){return incidents.isEmpty()?List.of("暂无过载或慢 tick 事件。"):incidents.reversed().stream().limit(12).toList();}
    String summary(){
        return "JVM 堆 "+used+" / "+limit+" MiB ("+heap+"%)   GC 增量 "+delta+" ms   慢峰 "+spikeCount+
                (series.isEmpty()?"":String.format(Locale.ROOT,"   P99 %.2f ms",series.getLast().p99()));
    }
    List<String> advice(ChunkFlow chunks,Governor.Band band) {
        List<String> list=new ArrayList<>();
        if(heap>=opts.memoryCeiling())list.add("堆占用达预警线，预生成将暂停。结合 GC 回落和存活对象排查，避免手动反复 GC。");
        if(delta>=150)list.add("本窗 GC 累计时间偏高，检查频繁分配或大对象。GC 统计不等于全停顿时间。");
        if(ChunkFlow.above(chunks.fresh(),opts.generated()))list.add("新地形生成密集。建议限制集中跑图，空闲时分区预生成。");
        if(ChunkFlow.above(chunks.loads(),opts.loads()) && chunks.fresh()*5L<chunks.loads())
            list.add("区块载入以已有地形为主，请检查频繁传送、跨世界移动和区块加载器。");
        if(!series.isEmpty()) {
            Point p=series.getLast();
            if(p.max>=opts.spikeMs() && p.p95<45)list.add("尖峰集中在少数 tick。用 /pulse trace start 60 捕获卡顿时的调用位置。");
        }
        if(band!=Governor.Band.NORMAL)list.add("持续过载。先执行 /pulse hot 和 /pulse farms，结合慢栈复核高频事件与真实耗时。");
        if(list.isEmpty())list.add(series.isEmpty()?"采样预热中。":"未触发压力规则。可用 /pulse bench a 120 建立基线。");
        return list;
    }
}
