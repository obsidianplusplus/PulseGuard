import io.netty.buffer.*;
import net.minecraft.network.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.world.level.ChunkPos;
import java.util.*;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.io.*;

/** Run once with vanilla Paper classes and once with the same classes plus Core, compare binary outputs. */
public final class NetworkProbe {
    enum E{A,B,C,D,E,F,G,H,I,J,K,L,M,N,O,P,Q}
    static void raw(DataOutputStream output,ByteBuf data)throws IOException{
        output.writeInt(data.writerIndex());
        for(int j=0;j<data.writerIndex();j++)output.writeByte(data.getByte(j));
    }
    public static void main(String[] args){
        try{
            net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
            run(args);
            System.exit(0);
        }catch(Throwable t){t.printStackTrace(report);System.exit(1);}
    }
    static final PrintStream report=System.out;
    @SuppressWarnings("removal")
    static void run(String[] args)throws Exception{
        var visiting=new StringTagVisitor();
        visiting.visitString(new StringTag("prior"));
        String before=visiting.build();
        try{visiting.visitString(new StringTag(null));throw new AssertionError();}
        catch(NullPointerException expected){}
        if(!before.equals(visiting.build()))throw new AssertionError("Partial SNBT output");
        report.println("Malformed value leaves destination unchanged PASS");
        Random random=new Random(3438256);
        try(var out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])))){
            Method around=null;
            try{
                around=ChunkTrackingView.class.getMethod("containsChunkAround",int.class,int.class,int.class,int.class,int.class,int.class);
            }catch(NoSuchMethodException unsupported){}
            for(int i=0;i<2048;i++){
                int x=random.nextInt(300)-150,z=random.nextInt(300)-150,d=1+random.nextInt(24);
                var a=ChunkTrackingView.of(new ChunkPos(x,z),d);
                var b=ChunkTrackingView.of(new ChunkPos(x+random.nextInt(37)-18,z+random.nextInt(37)-18),1+random.nextInt(24));
                List<String> commands=new ArrayList<>();
                ChunkTrackingView.difference(a,b,p->commands.add("+"+p),p->commands.add("-"+p));
                out.writeInt(commands.size());
                for(String s:commands)out.writeUTF(s);
                if(around!=null)for(int j=0;j<32;j++){
                    out.writeBoolean((boolean)around.invoke(a,x+random.nextInt(64)-32,z+random.nextInt(64)-32,
                        random.nextInt(12),random.nextInt(12),random.nextInt(12),random.nextInt(12)));
                }
            }
            report.println("view differences=2048 rectangles="+(around==null?0:65536));
            for(var b:List.of(Unpooled.buffer(8192),Unpooled.directBuffer(8192),new FriendlyByteBuf(Unpooled.buffer(8192)))){
                String[] words={"","abc","\0","a/b:c","中文","π","abc\ud800","øäü","@"," ".repeat(127),"a".repeat(128),"a".repeat(4096),"a".repeat(4097)};
                for(String s:words){
                    for(int max:new int[]{0,1,127,128,65535}){
                        b.clear();
                        try{Utf8String.write(b,s,max);out.writeBoolean(true);}
                        catch(io.netty.handler.codec.EncoderException expected){out.writeBoolean(false);}
                        raw(out,b);
                    }
                }
                b.release();
            }
            var buf=new FriendlyByteBuf(Unpooled.buffer(64));
            for(int i=0;i<131072;i++){
                var mask=EnumSet.noneOf(E.class);
                for(E e:E.values())if((i&(1<<e.ordinal()))!=0)mask.add(e);
                buf.clear();buf.writeEnumSet(mask,E.class);raw(out,buf);
            }
            buf.release();
            report.println("utf8=195 enum masks=131072");
            for(int k=0;k<512;k++){
                CompoundTag c=new CompoundTag();
                ListTag numbers=new ListTag();
                for(int i=0;i<24;i++)numbers.add(IntTag.valueOf(random.nextInt()));
                if(numbers.copy().get(0)!=numbers.get(0))throw new AssertionError();
                c.put("numbers",numbers); c.put("nested",new CompoundTag());
                if(c.getCompoundOrEmpty("nested")!=c.get("nested")||c.getListOrEmpty("numbers")!=numbers)throw new AssertionError();
                if(c.getCompoundOrEmpty("miss")==c.getCompoundOrEmpty("miss")||c.getListOrEmpty("nested")==c.getListOrEmpty("nested"))throw new AssertionError();
                var mixed=new ListTag();
                mixed.add(ByteTag.valueOf((byte)13)); mixed.add(StringTag.valueOf("sample"));
                var wrapper=new CompoundTag();wrapper.put("",IntTag.valueOf(k));mixed.add(wrapper);mixed.add(new CompoundTag());
                c.put("mixed",mixed);
                var copy=mixed.copy();
                if(copy.get(2)==wrapper)throw new AssertionError();
                for(String str:List.of("true","faLSe","a+b","_12","3a","","abc","5","\\","\"","\'","x\n","\r\t","\0","Ω")){
                    c.put(str,StringTag.valueOf(str));
                }
                for(int i=0;i<12;i++){
                    String s="K"+(char)random.nextInt(128)+(char)random.nextInt(65536)+"x";
                    c.put(s,StringTag.valueOf(s));
                }
                var visit=new StringTagVisitor();visit.visitCompound(c);out.writeUTF(visit.build());
                out.writeInt(c.sizeInBytes());c.write(out);
                var bb=new ByteArrayTag(new byte[]{4,7,11});var ii=new IntArrayTag(new int[]{3,8,12});var ll=new LongArrayTag(new long[]{13,2,6});
                bb.remove(k%3);ii.remove(k%3);ll.remove(k%3);bb.write(out);ii.write(out);ll.write(out);
                var memory=k%2==0?ByteBuffer.allocate(128):ByteBuffer.allocateDirect(128);
                for(int i=0;i<128;i++)memory.put(i,(byte)random.nextInt());
                memory.limit(k%3==0?100:128);memory.position(4);memory.mark();memory.position(9);
                NbtOps.INSTANCE.createByteList(memory).write(out);
                if(memory.position()!=9||memory.reset().position()!=4)throw new AssertionError();
                var id=Identifier.fromNamespaceAndPath("test","x/"+k);
                out.writeUTF(id.toString());out.writeUTF(id.toString());
                out.writeUTF(id.toLanguageKey("p"));out.writeUTF(id.toLanguageKey("p","q"));
            }
            report.println("compound, strings, arrays, byte buffers, keys=512");
            boolean transformed=Arrays.stream(ChunkTrackingView.class.getDeclaredMethods()).anyMatch(m->m.getName().equals("pulseguard$net$difference"));
            report.println("transformed="+transformed+" agentSites="+System.getProperty("pulseguard.core.network","0"));
        }
    }
}
