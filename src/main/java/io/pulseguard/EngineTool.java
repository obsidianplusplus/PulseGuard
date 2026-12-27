package io.pulseguard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFileAttributeView;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Offline entry point. No Bukkit linkage, no command execution, no server start. */
public final class EngineTool {
    private EngineTool(){}
    static final String GLOBAL="config/paper-global.yml",DEFAULTS="config/paper-world-defaults.yml";
    enum Option {
        LZ4("server.properties","","region-file-compression","deflate","lz4",
                "降低新写入区块的压缩 CPU 开销，磁盘占用可能增加，请先核对地图工具。"),
        EXPLOSIONS(DEFAULTS,"environment","optimize-explosions","false","true",
                "启用 Paper 爆炸查询缓存，连锁爆炸与方块瞬时变化场景需实测。"),
        CACHE(GLOBAL,"misc","region-file-cache-size","256","512",
                "增大区域文件缓存，可能增加文件句柄和常驻内存，仅适合频繁跨区域访问。"),
        SEND(GLOBAL,"chunk-loading-advanced","auto-config-send-distance","false","true",
                "启用 Paper 客户端视距协商，避免给小视距客户端发送多余区块。"),
        TRANSPORT("server.properties","","use-native-transport","false","true",
                "让支持的平台采用原生网络传输。已开启或平台不支持时无额外收益。"),
        THRESHOLD("server.properties","","network-compression-threshold","256","512",
                "跳过 256–511 字节包的压缩，可能增加网络流量。仅当 CPU 受限且带宽充足时试用。"),
        COMPRESSION(GLOBAL,"misc","compression-level","default","1",
                "优先降低网络压缩开销。带宽可能增加，不改变区块存档格式。"),
        PALETTE(GLOBAL,"misc","use-map-color-cache","false","true",
                "启用地图 RGB 调色缓存，初次构建有成本，查表数组约 16 MiB。"),
        USERCACHE(GLOBAL,"players","save-user-cache-on-stop-only","false","true",
                "减少名称与 UUID 缓存写盘。异常退出可能丢失新缓存记录，不改变玩家存档或白名单。");
        final String file,parent,key,before,after,note;
        Option(String file,String parent,String key,String before,String after,String note){
            this.file=file;this.parent=parent;this.key=key;this.before=before;this.after=after;this.note=note;
        }
        String id(){return name().toLowerCase(Locale.ROOT);}
    }
    record Target(String file,String parent) {}
    record Field(String value,int start,int end){
        String with(String source,String newValue){return source.substring(0,start)+newValue+source.substring(end);}
    }
    private static void check(boolean condition,String error) throws IOException {
        if(!condition)throw new IOException(error);
    }
    static Field locate(String text,Option op) throws IOException {
        return locate(text,op,op.parent);
    }
    private static Field locate(String text,Option op,String parent) throws IOException {
        boolean props=parent.isEmpty();
        Pattern target=Pattern.compile(props?"^ *"+op.key+" *= *([a-z0-9-]+) *$":
                "^  "+op.key+": +([a-z0-9-]+)(?: +#.*| *)$");
        boolean group=props;
        int sections=0;
        Field out=null;
        Matcher lines=Pattern.compile("(?m)^[^\\r\\n]+").matcher(text);
        while(lines.find()){
            String line=lines.group(),plain=line.stripLeading();
            if(plain.isBlank() || plain.startsWith("#") || (props&&plain.startsWith("!")))continue;
            if(props){
                check(!line.endsWith("\\") && !line.substring(0,Math.max(0,line.indexOf('='))).contains("\\"),
                        "不处理续行或转义键名");
            } else {
                check(line.indexOf('\t')<0&&!plain.startsWith("<<:")&&!plain.startsWith("---")
                        &&!plain.startsWith("..."),"仅接受 Paper 标准单文档缩进格式");
                if(!line.startsWith(" ")){
                    group=line.matches(Pattern.quote(parent)+": *(?:#.*)?");
                    if(group)sections++;
                    if(plain.contains(parent)&&!group&&plain.startsWith(parent+":"))throw new IOException("配置节不是标准格式");
                    if(plain.startsWith("\""+parent+"\"") || plain.startsWith("'"+parent+"'"))throw new IOException("不支持带引号的配置节");
                }
            }
            if(!group)continue;
            if(!plain.startsWith(op.key)&&!plain.startsWith("'"+op.key+"'")&&!plain.startsWith("\""+op.key+"\""))continue;
            Matcher match=target.matcher(line);
            check(match.matches() && out==null,"目标键重复或不是标准标量");
            out=new Field(match.group(1),lines.start()+match.start(1),lines.start()+match.end(1));
        }
        check((props||sections==1)&&out!=null,"未找到唯一的现有配置项");
        return out;
    }
    private static String read(Path file,int limit) throws IOException {
        check(Files.isRegularFile(file,NOFOLLOW_LINKS)&&Files.size(file)<=limit,"文件不存在、非普通文件或过大");
        return Files.readString(file,StandardCharsets.UTF_8);
    }
    static Path file(Path root,Option op) throws IOException {
        return file(root,target(root,op).file);
    }
    private static Path file(Path root,String location) throws IOException {
        Path p=root.resolve(location);
        check(p.getParent().equals(root)||Files.isDirectory(p.getParent(),NOFOLLOW_LINKS),"拒绝链接目录");
        return p;
    }
    // Bukkit/Spigot settings moved to paper-global in Paper 26.4. A modern key
    // wins even when an obsolete copy remains. Reject ambiguous modern input.
    static Target target(Path root,Option op) throws IOException {
        if(op==Option.PALETTE||op==Option.USERCACHE){
            String global=read(file(root,GLOBAL),2_097_152);
            if(!global.contains(op.key)){
                // The newer schema has a players section. Never fall back to
                // stale legacy files if its expected field has gone missing.
                check(!Pattern.compile("(?m)^players *:").matcher(global).find(),"新版全局配置缺少目标键，请检查版本");
                return new Target(op==Option.PALETTE?"bukkit.yml":"spigot.yml","settings");
            }
        }
        return new Target(op.file,op.parent);
    }
    static String inspect(Path root,Option op) throws IOException {
        Target target=target(root,op);
        String s=read(file(root,target.file),2_097_152);
        String value=locate(s,op,target.parent).value;
        return op.id()+"  "+target.file+"  "+(target.parent.isEmpty()?"":target.parent+".")+op.key+"  "+
                (value.equals(op.before)?op.before+" → "+op.after:value.equals(op.after)?"已符合":"已有自定义值，跳过")+"    "+op.note;
    }
    private static String sha(String text){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    static void change(Path root,Option op,boolean undo) throws IOException {
        Target target=target(root,op);
        Path p=file(root,target.file);
        String original=read(p,2_097_152);
        Field field=locate(original,op,target.parent);
        String current=undo?op.after:op.before,updated=undo?op.before:op.after;
        check(current.equals(field.value),"当前字段不是预期值，拒绝覆盖");
        String replacement=field.with(original,updated);
        check(locate(replacement,op,target.parent).value.equals(updated),"替换校验失败");
        Path record=root.resolve(".pulseguard-"+op.id()+".undo");
        // Store only the allowed setting and a digest, never copy credentials into a backup.
        String tag="PulseGuard3 "+op.id()+" "+op.before+" "+op.after+" ";
        if(op==Option.PALETTE||op==Option.USERCACHE)tag+=target.file+" "+target.parent+" ";
        if(undo) {
            String saved=read(record,200);
            check(saved.startsWith(tag)&&saved.substring(tag.length()).matches("[0-9a-f]{64}"),"回退记录无效");
            // The server can rewrite a properties timestamp, so guard the field independently.
        } else check(!Files.exists(record,NOFOLLOW_LINKS),"已存在回退记录，拒绝覆盖");
        Path tmp=Files.createTempFile(p.getParent(),".pulseguard-", ".tmp");
        boolean recorded=false,moved=false;
        try {
            var attrs=Files.getFileAttributeView(p,PosixFileAttributeView.class,NOFOLLOW_LINKS);
            if(attrs!=null){
                var source=attrs.readAttributes();
                var dest=Files.readAttributes(tmp,java.nio.file.attribute.PosixFileAttributes.class,NOFOLLOW_LINKS);
                check(source.owner().equals(dest.owner())&&source.group().equals(dest.group()),"请以原文件所属用户及组运行");
                Files.setPosixFilePermissions(tmp,source.permissions());
            }
            Files.writeString(tmp,replacement,StandardOpenOption.TRUNCATE_EXISTING);
            check(read(tmp,2_097_152).equals(replacement),"临时文件校验失败");
            if(!undo){
                Files.writeString(record,tag+sha(original),StandardOpenOption.CREATE_NEW);
                recorded=true;
            }
            check(target.equals(target(root,op))&&read(p,2_097_152).equals(original),"操作期间文件已有修改，终止");
            Files.move(tmp,p,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            moved=true;
            if(undo)Files.delete(record);
        } finally {
            Files.deleteIfExists(tmp);
            if(!moved&&recorded)Files.deleteIfExists(record);
        }
    }
    static void run(Path root,String... args) throws IOException {
        if(args.length==1&&args[0].equals("plan")){
            System.out.println("只读预览。逐项选择，先停服备份。世界单独配置可能覆盖默认配置。");
            for(Option op:Option.values())try{System.out.println(inspect(root,op));}
            catch(IOException ex){System.out.println(op.id()+"  跳过  "+ex.getMessage());}
            return;
        }
        if(args.length==3&&args[0].equals("regions")&&args[2].equals("--offline")){
            System.out.println(RegionSurvey.scan(root,args[1]).describe());
            return;
        }
        if(args.length!=3||!args[2].equals("--offline")||(!args[0].equals("apply")&&!args[0].equals("undo")))
            throw new IOException("用法 plan 或 regions <区域相对目录> --offline 或 apply / undo <lz4 / explosions / cache / send / transport / threshold / compression / palette / usercache> --offline，请确认已停服");
        Option op=Arrays.stream(Option.values()).filter(o->o.id().equals(args[1])).findFirst()
                .orElseThrow(()->new IOException("无效选项"));
        String location=target(root,op).file;
        change(root,op,args[0].equals("undo"));
        System.out.println("已更新 "+location+" 中的 "+op.key+"。下次启动时读取，其他配置保持原样。");
    }
    public static void main(String[] args) throws IOException {
        run(Path.of("").toRealPath(),args);
    }
}
