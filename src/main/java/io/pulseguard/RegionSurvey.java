package io.pulseguard;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.Pattern;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Offline metadata survey. No decompression, chunk loads, recursion, writes or external-file reads. */
final class RegionSurvey {
    static final int SECTOR=4096, MAX_FILES=64, MAX_ENTRIES=4096;
    static final long MAX_BYTES=512L*1024*1024;
    static final Pattern NAME=Pattern.compile("r\\.-?[0-9]{1,10}\\.-?[0-9]{1,10}\\.mca");
    private RegionSurvey(){}

    static final class Result {
        int entries, candidates, files, skipped, unsafe, unreadable, malformed, records, external;
        boolean capped;
        long bytes,freeSectors,payload;
        final int[] codecs=new int[6];
        String describe(){
            String hint=files==0?"未取得有效样本，不作调优建议。":
                codecs[2]>0?"存在 Deflate 记录。仅在压缩 CPU 成为瓶颈且有磁盘余量时，对照试验 lz4。":
                "先实测存档延迟及 CPU。不能根据样本直接判断压缩收益。";
            return "只读区域样本 · 目录项 "+entries+" · 已统计 "+files+" · 跳过 "+skipped+
                " · 非普通或链接 "+unsafe+" · 读取异常 "+unreadable+" · 格式异常 "+malformed+
                (capped?" · 已达采样上限":"")+
                "\n有效区域文件字节 "+bytes+" · 未引用扇区 "+freeSectors+" × 4096 · 记录 "+records+
                " · 内部负载字节 "+payload+" · 外部引用 "+external+
                "\n内部记录 GZip "+codecs[1]+" / Deflate "+codecs[2]+" / 原始 "+codecs[3]+
                " / LZ4 "+codecs[4]+" / 自定义或未知 "+codecs[5]+
                "\n"+hint+" 未引用扇区可能被后续写入复用，不等同于可回收空间。";
        }
    }
    static Result scan(Path root,String argument)throws IOException{
        Path base=root.toRealPath(),dir=base;
        Path rel;
        try {rel=Path.of(argument);} catch(InvalidPathException ex){throw new IOException("无效目录名",ex);}
        if(rel.getRoot()!=null||rel.isAbsolute()||rel.getNameCount()>12||
           !Set.of("region","entities","poi").contains(rel.getFileName().toString()))
            throw new IOException("仅接受根目录内的相对 region、entities 或 poi 目录，最多 12 层");
        for(Path part:rel){
            String name=part.toString();
            if(name.equals(".")||name.equals("..")||name.isBlank()||name.contains(":")||name.contains("\\"))
                throw new IOException("不接受路径跳转");
            dir=dir.resolve(part);
            if(Files.isSymbolicLink(dir)||!Files.isDirectory(dir,NOFOLLOW_LINKS)||!dir.equals(dir.toRealPath()))
                throw new IOException("目录必须存在且不得是链接");
        }
        Result result=new Result();
        ReadPlan plan=new ReadPlan();
        try(DirectoryStream<Path> listing=Files.newDirectoryStream(dir)){
            for(Path p:listing){
                if(result.entries>=MAX_ENTRIES||result.candidates>=MAX_FILES){result.capped=true;break;}
                result.entries++;
                if(!NAME.matcher(p.getFileName().toString()).matches())continue;
                result.candidates++;
                try {
                    var info=Files.readAttributes(p,BasicFileAttributes.class,NOFOLLOW_LINKS);
                    if(!info.isRegularFile()||info.isSymbolicLink()||!p.equals(p.toRealPath())){
                        result.unsafe++;result.skipped++;continue;
                    }
                    if(info.size()>MAX_BYTES){result.skipped++;continue;}
                    if(!read(p,info,result,plan)){result.malformed++;result.skipped++;}
                }catch(IOException ex){result.unreadable++;result.skipped++;}
            }
        }
        return result;
    }
    /** One scan-local schedule, reused across files. Never retain a path, channel or chunk body. */
    static final class ReadPlan {
        final int[] locations=new int[SECTOR/Integer.BYTES];
        final ByteBuffer table=ByteBuffer.allocate(SECTOR),header=ByteBuffer.allocate(5);
        final int[] codecs=new int[6];
        int count,freeSectors;

        boolean prepare(int sectors){
            count=0;
            freeSectors=sectors-2;
            Arrays.fill(codecs,0);
            boolean inOrder=true;
            int previous=0;
            for(int i=0;i<locations.length;i++){
                int value=table.getInt();
                if(value==0)continue;
                int start=value>>>8,span=value&255;
                if(start<2||span==0||start+span>sectors)return false;
                if(start<previous)inOrder=false;
                previous=start;
                locations[count++]=value;
            }
            // The 512 MiB limit bounds valid sector offsets to 17 bits. Sorting the packed
            // positive ints therefore orders them by sector first, then by allocation length.
            if(!inOrder)Arrays.sort(locations,0,count);
            int end=2;
            for(int i=0;i<count;i++){
                int value=locations[i],start=value>>>8,span=value&255;
                if(start<end)return false;
                end=start+span;
                freeSectors-=span;
            }
            return true;
        }
    }
    private static boolean read(Path file,BasicFileAttributes info,Result result,ReadPlan plan)throws IOException{
        long size=info.size();
        if(size<SECTOR*2||size%SECTOR!=0)return false;
        int sectors=(int)(size/SECTOR),external=0;
        long payload=0;
        int[] codecs=plan.codecs;
        try(var channel=FileChannel.open(file,StandardOpenOption.READ,NOFOLLOW_LINKS)){
            var header=plan.header;
            if(channel.size()!=size||!readAll(channel,plan.table,0)||!plan.prepare(sectors))return false;
            for(int i=0;i<plan.count;i++){
                int value=plan.locations[i];
                int start=value>>>8,span=value&255;
                if(!readAll(channel,header,(long)start*SECTOR))return false;
                int len=header.getInt(),id=header.get()&255;
                if(len<1||len>span*SECTOR-4)return false;
                if((id&128)!=0){
                    if(len!=1)return false;
                    external++;
                }else{
                    if(len==1)return false;
                    codecs[id>=1&&id<=4?id:5]++;
                    payload+=len-1;
                }
            }
            var after=Files.readAttributes(file,BasicFileAttributes.class,NOFOLLOW_LINKS);
            if(channel.size()!=size||!after.isRegularFile()||after.size()!=size||
                !info.lastModifiedTime().equals(after.lastModifiedTime())||!Objects.equals(info.fileKey(),after.fileKey()))
                return false;
        }
        result.files++;result.bytes+=size;result.freeSectors+=plan.freeSectors;
        result.records+=plan.count;result.payload+=payload;result.external+=external;
        for(int i=1;i<codecs.length;i++)result.codecs[i]+=codecs[i];
        return true;
    }
    private static boolean readAll(FileChannel channel,ByteBuffer b,long offset)throws IOException{
        b.clear();
        while(b.hasRemaining())if(channel.read(b,offset+b.position())<=0)return false;
        b.flip();return true;
    }
}
