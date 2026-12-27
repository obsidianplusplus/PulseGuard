package io.pulseguard;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** One validated configuration. Existing v1-v3 files stay untouched. */
record ConfigFile(YamlConfiguration values,Path target,boolean migrated) {
    private static YamlConfiguration load(Path p) throws IOException,InvalidConfigurationException {
        if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))throw new IOException("配置文件不是普通文件 "+p.getFileName());
        var y=new YamlConfiguration(); y.load(p.toFile());return y;
    }
    private static void copy(YamlConfiguration source,YamlConfiguration destination){
        for(String k:source.getKeys(true))if(!source.isConfigurationSection(k)&&!k.equals("profile"))
            destination.set(k,source.get(k));
    }
    static ConfigFile read(JavaPlugin plugin) throws IOException,InvalidConfigurationException {
        var dir=plugin.getDataFolder().toPath();
        var current=dir.resolve("settings.yml");
        if(Files.exists(current,LinkOption.NOFOLLOW_LINKS)){
            var values=load(current);
            check(values);
            return new ConfigFile(values,null,false);
        }
        var original=dir.resolve("config.yml");var more=dir.resolve("advanced.yml");
        var out=new YamlConfiguration();
        try(InputStream in=plugin.getResource("settings.yml")){
            if(in==null)throw new IOException("settings.yml 缺失");
            out.loadFromString(new String(in.readAllBytes(),StandardCharsets.UTF_8));
        }
        boolean v1=Files.exists(original,LinkOption.NOFOLLOW_LINKS),v2=Files.exists(more,LinkOption.NOFOLLOW_LINKS);
        if(v1||v2){
            if(!v1)throw new IOException("旧配置缺少 config.yml");
            var base=load(original);
            Settings.parse(base);
            var extra=v2?load(more):new YamlConfiguration();
            var profile=LegacyProfile.parse(extra.getString("profile","custom"));
            profile.overlay(base,extra);
            base.set("telemetry.events",profile!=LegacyProfile.VANILLA);
            copy(base,out);copy(extra,out);
        }
        check(out);
        return new ConfigFile(out,current,v1||v2);
    }
    static void check(YamlConfiguration y){
        if(y.contains("profile"))throw new IllegalArgumentException("settings.yml 不再使用 profile，请设置单项开关");
        for(String key:List.of("network.enabled","chunks.adaptive","farm.enabled","drops.enabled","telemetry.events"))
            if(!y.isBoolean(key))throw new IllegalArgumentException(key+" 需要 true 或 false");
        for(var signal:MachineGuard.Signal.values()){
            String k="machines."+signal.key+".action";
            if(!y.isString(k))throw new IllegalArgumentException(k+" 缺失或不是文本，关闭时请写 'off'");
        }
    }
    void commit(JavaPlugin plugin) throws IOException {
        if(target==null)return;
        Files.createDirectories(target.getParent());
        var tmp=Files.createTempFile(target.getParent(),"pg-config-",".tmp");
        try{
            if(migrated)Files.writeString(tmp,values.saveToString());
            else try(InputStream in=plugin.getResource("settings.yml")){
                if(in==null)throw new IOException("settings.yml 缺失");
                Files.copy(in,tmp,StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(tmp,target);
        } finally {Files.deleteIfExists(tmp);}
        if(migrated)plugin.getLogger().info("原配置已合并到 settings.yml。旧文件未改动，今后只读取 settings.yml。");
    }
}
