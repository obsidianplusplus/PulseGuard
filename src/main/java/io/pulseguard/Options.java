package io.pulseguard;

import java.util.*;
import org.bukkit.configuration.ConfigurationSection;

/** General v2 options. The v1 file stays untouched. */
record Options(boolean chunkAssist, int maxLoaded, int loads, int generated, int memoryCeiling,
               Map<String,Integer> budgets, boolean clients, int idleSeconds, int idleView,
               int ping, int latencyView, int clientBatch, int spikeMs, int traceMs,
               int pregenPlayers, boolean notices) {
    static Options read(ConfigurationSection c) {
        Map<String,Integer> worlds=new LinkedHashMap<>();
        String key="chunks.world-limits";
        if(c.contains(key)) {
            ConfigurationSection wc=c.getConfigurationSection(key);
            if(wc==null) throw new IllegalArgumentException(key+" 必须是世界名到区块数的映射");
            for (String name:wc.getKeys(false))
                worlds.put(name,number(wc,name,0,0,5000000));
        }
        return new Options(flag(c,"chunks.adaptive",true),
                number(c,"chunks.loaded-limit",0,0,5000000),
                number(c,"chunks.loads-per-window",1800,0,1000000),
                number(c,"chunks.new-per-window",240,0,1000000),
                number(c,"chunks.heap-percent",88,50,100),Map.copyOf(worlds),
                flag(c,"network.enabled",true),number(c,"network.idle-seconds",240,30,86400),
                number(c,"network.idle-send",4,2,32),number(c,"network.high-ping-ms",220,50,5000),
                number(c,"network.high-ping-send",7,2,32),number(c,"network.batch",12,1,128),
                number(c,"diagnostics.spike-ms",120,50,10000),
                number(c,"diagnostics.trace-after-ms",75,50,2000),
                number(c,"chunks.pregen-max-players",0,0,100000),
                flag(c,"diagnostics.log-alerts",true));
    }
    static int number(ConfigurationSection c,String path,int fallback,int min,int max) {
        if (!c.contains(path)) return fallback;
        int v=c.getInt(path);
        if (!c.isInt(path) || v<min || v>max) throw new IllegalArgumentException(path+" 需要 "+min+" 到 "+max+" 的整数");
        return v;
    }
    static boolean flag(ConfigurationSection c,String path,boolean fallback) {
        if(!c.contains(path))return fallback;
        if(!c.isBoolean(path)) throw new IllegalArgumentException(path+" 需要 true 或 false");
        return c.getBoolean(path);
    }
}
