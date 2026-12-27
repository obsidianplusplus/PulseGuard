package io.pulseguard;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import java.util.*;

record Settings(Mode mode, Set<String> excluded, double recover, double busy, double critical,
                int rise, int fall, boolean view, boolean simulation, int minView, int minSim,
                int mild, int severe, boolean pacing, int slow, int slower, int capacity,
                boolean redstone, boolean drops, boolean hopper, int pathGap,
                Map<Hotspots.Kind,Integer> limits, Set<String> mobs) {
    enum Mode { ADAPTIVE, OBSERVE }

    static Settings parse(YamlConfiguration c) {
        Mode mode = switch (c.getString("mode", "").toLowerCase(Locale.ROOT)) {
            case "adaptive" -> Mode.ADAPTIVE;
            case "observe" -> Mode.OBSERVE;
            default -> throw new IllegalArgumentException("mode 只能是 adaptive 或 observe");
        };
        double low = decimal(c, "load.recover-ms");
        double mid = decimal(c, "load.busy-ms");
        double high = decimal(c, "load.critical-ms");
        if (!(low < mid && mid < high))
            throw new IllegalArgumentException("必须满足 recover-ms < busy-ms < critical-ms");
        int mild = number(c,"distance.busy-reduction",0,30);
        int severe = number(c,"distance.critical-reduction",mild,30);
        int slow = number(c,"monster-pacing.busy-factor",1,20);
        int slower = number(c,"monster-pacing.critical-factor",slow,20);
        Set<String> mobs = strings(c, "limits.mob-types");
        for (String mob : mobs) {
            try { EntityType.valueOf(mob); }
            catch (IllegalArgumentException ex) { throw new IllegalArgumentException("未知生物 " + mob); }
        }
        return new Settings(mode, strings(c, "excluded-worlds"), low, mid, high,
            number(c,"load.enter-checks",1,60),number(c,"load.exit-checks",1,120),
            flag(c,"distance.view"),flag(c,"distance.simulation"),
            number(c,"distance.min-view",2,32),number(c,"distance.min-simulation",2,32),
            mild,severe,flag(c,"monster-pacing.enabled"),slow,slower,
            number(c,"telemetry.max-chunks",128,65536),flag(c,"telemetry.redstone"),
            flag(c,"telemetry.drops"),flag(c,"telemetry.hopper"),number(c,"limits.idle-path-gap",0,100),
            Map.of(Hotspots.Kind.NATURAL,limit(c,"natural"), Hotspots.Kind.SPAWNER,limit(c,"spawner"),
                Hotspots.Kind.TNT,limit(c,"redstone-tnt"), Hotspots.Kind.PISTON,limit(c,"piston"),
                Hotspots.Kind.FIREWORK,limit(c,"dispenser-firework")), mobs);
    }
    private static int limit(YamlConfiguration c, String key) { return number(c,"limits."+key,0,10000000); }
    private static Set<String> strings(YamlConfiguration c, String key) {
        if (!c.isList(key) || c.getList(key).stream().anyMatch(v -> !(v instanceof String s) || s.isBlank()))
            throw new IllegalArgumentException(key + " 必须是字符串列表");
        return Set.copyOf(c.getStringList(key));
    }
    private static boolean flag(YamlConfiguration c, String key) {
        if (!c.isBoolean(key)) throw new IllegalArgumentException(key + " 必须为布尔值");
        return c.getBoolean(key);
    }
    private static double decimal(YamlConfiguration c, String key) {
        double n = c.getDouble(key,Double.NaN);
        if (!(n > 0 && n <= 1000)) throw new IllegalArgumentException(key + " 超出范围 (0,1000]");
        return n;
    }
    private static int number(YamlConfiguration c, String key, int min, int max) {
        int v = c.getInt(key);
        if (!c.isInt(key) || v < min || v > max)
            throw new IllegalArgumentException(key+" 必须为 "+min+" 到 "+max+" 的整数");
        return v;
    }
}
