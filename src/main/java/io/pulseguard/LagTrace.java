package io.pulseguard;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** Opt-in and time bounded. Only stack frame names from the server tick thread are kept. */
final class LagTrace {
    private static final class Session {
        final Thread main;
        final long until, threshold;
        final Map<String,Integer> methods=new HashMap<>();
        final AtomicLong start=new AtomicLong();
        int samples,missed;
        Session(Thread main,long until,int ms) {
            this.main=main;this.until=until;threshold=ms*1000000L;
        }
        synchronized void add(String key) {
            samples++;
            if (methods.size()<256 || methods.containsKey(key)) methods.merge(key,1,Integer::sum);
            else missed++;
        }
        synchronized List<String> lines(boolean running) {
            var out=new ArrayList<String>();
            out.add("慢 tick 采样"+(running?"中":"已结束")+"  总样本 "+samples+"  超限未归类 "+missed);
            methods.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed())
                    .limit(8).forEach(e->out.add(e.getValue()+" 次  "+e.getKey()));
            if(samples==0)out.add("尚无超过阈值且被采到的主线程栈。");
            return out;
        }
    }
    private volatile Session live;
    private Session last;
    private ScheduledExecutorService pool;
    private final int threshold;
    LagTrace(int threshold){this.threshold=threshold;}
    static String key(StackTraceElement[] frames) {
        String nativeFrame=null;
        for(var e:frames) {
            String n=e.getClassName();
            if(n.startsWith("java.") || n.startsWith("jdk.") || n.startsWith("sun.")) continue;
            String f=n+"."+e.getMethodName();
            if(nativeFrame==null)nativeFrame=f;
            if(n.startsWith("org.bukkit.") || n.startsWith("net.minecraft.") || n.startsWith("io.papermc.") ||
                    n.startsWith("com.mojang.") || n.startsWith("ca.spottedleaf.") || n.startsWith("com.destroystokyo.")) continue;
            return f+(f.equals(nativeFrame)?"":"  → "+nativeFrame);
        }
        return nativeFrame!=null?nativeFrame:frames.length==0?"未知":frames[0].toString();
    }
    synchronized boolean start(int seconds) {
        if(live!=null || seconds<10 || seconds>300)return false;
        Session s=new Session(Thread.currentThread(),System.nanoTime()+seconds*1000000000L,threshold);
        last=live=s;
        pool=Executors.newSingleThreadScheduledExecutor(r->{
            Thread t=new Thread(r,"PulseGuard-slow-ticks");
            t.setDaemon(true);return t;
        });
        pool.scheduleWithFixedDelay(()->sample(s),25,25,TimeUnit.MILLISECONDS);
        return true;
    }
    private void sample(Session s) {
        if(live!=s)return;
        long begin=s.start.get(),now=System.nanoTime();
        if(now-s.until>=0 || !s.main.isAlive()) {finish(s);return;}
        if(begin==0 || now-begin<s.threshold)return;
        try {
            StackTraceElement[] frames=s.main.getStackTrace();
            if(live==s && begin==s.start.get())s.add(key(frames));
        } catch (SecurityException ex) {finish(s);}
    }
    void begin(){Session s=live;if(s!=null)s.start.set(System.nanoTime());}
    void end(){Session s=live;if(s!=null)s.start.set(0);}
    private synchronized void finish(Session s) {
        if(live!=s)return;
        live=null;
        if(pool!=null){pool.shutdownNow();pool=null;}
    }
    void stop(){finish(live);}
    boolean running(){return live!=null;}
    List<String> lines(){return last==null?List.of("未采样。用 /pulse trace start 60 捕获超过 "+threshold+" ms 的主线程栈。"):last.lines(running());}
}
