package io.pulseguard;

import java.util.*;

final class Trial {
    record Result(int ticks,String mode,double mean,double p95,double p99,double late,double players) {
        String line(String name) {
            return String.format(Locale.ROOT,"%s %s · %d tick · 玩家均值 %.1f · 平均 / P95 / P99 %.2f / %.2f / %.2f ms · 慢 tick %.1f%%",
                    name,mode,ticks,players,mean,p95,p99,late);
        }
    }
    private Result a,b;
    private double[] values;
    private long playerTicks;
    private int pos,late;
    private double sum;
    private boolean second;
    private String mode,notice;
    boolean recording(){return values!=null;}
    String start(boolean second,int seconds,String mode) {
        if(recording())return "正在记录，先用 /pulse bench cancel 终止。";
        if(second && a==null)return "请先记录 A。";
        if(seconds<10 || seconds>600)return "长度为 10 到 600 之间的整数，按 20 TPS 换算。";
        this.second=second;this.mode=mode;
        values=new double[second?a.ticks():seconds*20];
        pos=late=0;playerTicks=0;sum=0;notice=null;
        return "已开始记录 "+(second?"B":"A")+"，采样 "+values.length+" tick，不会自动更改模式。";
    }
    void cancel() {if(values!=null){values=null;notice="本轮已取消，之前完整数据不变。";}}
    void tick(double ms,int players,String currentMode) {
        if(!recording())return;
        if(!mode.equals(currentMode)) { cancel(); notice="期间模式改变，已取消本次采样。";return; }
        if(!Double.isFinite(ms)||ms<0)return;
        values[pos++]=ms;playerTicks+=players;sum+=ms;
        if(ms>50)late++;
        if(pos==values.length) {
            Arrays.sort(values);
            Result r=new Result(pos,mode,sum/pos,values[(int)Math.ceil(pos*.95)-1],values[(int)Math.ceil(pos*.99)-1],
                    late*100.0/pos,playerTicks/(double)pos);
            if(second)b=r;else{a=r;b=null;}
            values=null;
        }
    }
    List<String> lines() {
        List<String> out=new ArrayList<>();
        if (values!=null)out.add("采样 "+(second?"B":"A")+"  "+pos+"/"+values.length);
        if (notice!=null)out.add(notice);
        if(a==null)out.add("先在观察模式用 /pulse bench a 120 记录，再切换策略并在相近负载下用 /pulse bench b 记录。");
        else {
            out.add(a.line("A"));
            if(b!=null) {
                out.add(b.line("B"));
                out.add(String.format(Locale.ROOT,"B − A   平均 %+.2f ms   P95 %+.2f ms   P99 %+.2f ms   慢 tick %+.2f 个百分点",
                         b.mean-a.mean,b.p95-a.p95,b.p99-a.p99,b.late-a.late));
                if(Math.abs(b.players-a.players)>Math.max(1,a.players*.15))out.add("注意，两轮玩家数差异较大。");
            }
        }
        return out;
    }
}
