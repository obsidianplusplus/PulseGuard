package io.pulseguard;

import java.util.Locale;
import org.bukkit.configuration.file.YamlConfiguration;

/** Read-only compatibility for old documents. There is no runtime profile selector. */
enum LegacyProfile {
    VANILLA,CUSTOM,TECHNICAL,DENSE,EXPLORATION;
    static LegacyProfile parse(String raw){
        try{return LegacyProfile.valueOf(raw.toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException ex){throw new IllegalArgumentException("未知 profile，请使用 vanilla / custom / technical / dense / exploration");}
    }
    void overlay(YamlConfiguration base,YamlConfiguration extra){
        switch(this){
            case CUSTOM -> {}
            case VANILLA, TECHNICAL -> {
                if(this==VANILLA){
                    extra.set("network.enabled",false);
                    base.set("telemetry.redstone",false);
                    base.set("telemetry.drops",false);
                    base.set("telemetry.hopper",false);
                    extra.set("farm.enabled",false);
                    for(String id:new String[]{"piston","dispenser","note","bell","redstone","hopper","fluid"})
                        extra.set("machines."+id+".action","off");
                }
                for(String key:new String[]{"distance.simulation","distance.view","monster-pacing.enabled"})base.set(key,false);
                for(String key:new String[]{"natural","spawner","piston","redstone-tnt","dispenser-firework","idle-path-gap"})
                    base.set("limits."+key,0);
                for(String key:new String[]{"breeding-limit","natural-limit","spawner-limit","villager-repeat-ticks","livestock-repeat-ticks"})
                    extra.set("farm."+key,0);
                for(String key:new String[]{"piston","dispenser","note","bell"}) {
                    String path="machines."+key+".action";
                    if(!"off".equalsIgnoreCase(extra.getString(path)))extra.set(path,"observe");
                }
                extra.set("drops.enabled",false);
                extra.set("chunks.adaptive",false);
            }
            case DENSE -> {
                base.set("monster-pacing.enabled",true);
                base.set("limits.natural",96);
                base.set("limits.spawner",48);
                base.set("limits.idle-path-gap",8);
                extra.set("farm.enabled",true);
                extra.set("farm.villager-density",12);
                extra.set("farm.livestock-density",18);
                extra.set("farm.villager-repeat-ticks",8);
                extra.set("farm.livestock-repeat-ticks",10);
                extra.set("drops.enabled",true);
                extra.set("drops.activate-at","BUSY");
            }
            case EXPLORATION -> {
                extra.set("chunks.adaptive",true);
                extra.set("chunks.loads-per-window",950);
                extra.set("chunks.new-per-window",140);
                extra.set("chunks.pregen-max-players",2);
                extra.set("network.enabled",true);
                base.set("distance.view",true);
                base.set("distance.simulation",true);
            }
        }
    }
}
