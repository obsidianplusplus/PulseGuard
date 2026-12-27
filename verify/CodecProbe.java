import io.netty.buffer.*;
import java.io.*;
import java.nio.*;
import java.util.*;
import net.minecraft.network.*;
import net.minecraft.util.*;
import net.minecraft.world.level.chunk.*;

/** No Paper main. Serialize responses to compare identical input in two isolated JVMs. */
public final class CodecProbe {
    static int cases;
    static void write(DataOutputStream data,ByteBuf b,long x,boolean wide)throws IOException{
        b.clear();
        int len=0;
        try {
            if(wide) {len=VarLong.getByteSize(x);if(VarLong.write(b,x)!=b)throw new AssertionError();}
            else {len=VarInt.getByteSize((int)x);if(VarInt.write(b,(int)x)!=b)throw new AssertionError();}
            if(b.writerIndex()!=len)throw new AssertionError();
            data.writeBoolean(true);
        }catch(IndexOutOfBoundsException e){
            if(b.capacity()>=len)throw e;
            data.writeBoolean(false);
        }
        data.writeByte(len);data.writeByte(b.writerIndex());cases++;
        for(int i=0;i<b.writerIndex();i++)data.writeByte(b.getByte(i));
    }
    public static void main(String[] args)throws Exception{
        Random r=new Random(128047);
        try(var out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])))){
            for(var b:List.of(Unpooled.buffer(32),Unpooled.directBuffer(32),Unpooled.buffer(32).order(ByteOrder.LITTLE_ENDIAN))){
                for(int i=0;i<100000;i++){
                    long value=i<192?(1L<<(i/3))+(i%3)-1:r.nextLong();
                    write(out,b,value,false);write(out,b,value,true);
                }
                b.release();
            }
            for(int i=0;i<=10;i++){
                ByteBuf b=Unpooled.buffer(i,i);
                write(out,b,-1L,false);write(out,b,-1L,true);
                b.release();
            }
            var fb=new FriendlyByteBuf(Unpooled.buffer(128));
            for(int i=0;i<513;i++){
                BitSet set=new BitSet();
                if(i>0&&i%3!=0)set.set(i-1);
                if(i>6)set.set(5);
                fb.clear();fb.writeFixedBitSet(set,i);
                out.writeInt(fb.writerIndex());
                for(int j=0;j<fb.writerIndex();j++)out.writeByte(fb.getByte(j));
            }
            fb.release();
            System.out.println("integer encodings="+cases+" fixed bitsets=513");
            int unpacked=0;
            for(int bits=1;bits<=32;bits++)for(int n:new int[]{1,5,63,64,65,127,256,4095,4096,2049}){
                int[] in=new int[n],got=new int[n+2];
                for(int i=0;i<n;i++)in[i]=r.nextInt()&(-1>>>(32-bits));
                var packed=new SimpleBitStorage(bits,n,in);
                Arrays.fill(got,-1);packed.unpack(got);
                for(int i=0;i<n;i++){
                    if(got[i]!=in[i])throw new AssertionError("Wrong unpack "+bits+"/"+n+"/"+i);
                    out.writeInt(got[i]);
                }
                if(got[n]!=-1||got[n+1]!=-1)throw new AssertionError();
                unpacked++;
            }
            System.out.println("packed arrays="+unpacked);
            var f=PalettedContainer.class.getDeclaredMethod("reencodeContents",BitStorage.class,Palette.class,Palette.class);
            f.setAccessible(true);
            for(int width=4;width<=11;width++){
                Object[] objects=new Object[1<<width];
                for(int i=0;i<objects.length;i++)objects[i]=new Object();
                var a=new HashMapPalette<>(width,Arrays.asList(objects));
                var z=new HashMapPalette<Object>(width);
                int[] ids=new int[4096];
                for(int i=0;i<ids.length;i++)ids[i]=r.nextInt(objects.length);
                int[] res=(int[])f.invoke(null,new SimpleBitStorage(width,4096,ids),a,z);
                for(int i=0;i<ids.length;i++){
                    if(z.valueFor(res[i])!=objects[ids[i]])throw new AssertionError();
                    out.writeInt(res[i]);
                }
            }
            System.out.println("Palette translations=8 x 4096, identities preserved");
            System.out.println("packet="+Integer.getInteger("pulseguard.core.packet",0)+" chunk="+Integer.getInteger("pulseguard.core.chunk",0));
        }
    }
}
