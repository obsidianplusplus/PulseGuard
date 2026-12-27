package io.pulseguard.core;

import java.io.*;
import java.nio.ByteOrder;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import static org.objectweb.asm.Opcodes.*;
import static org.junit.jupiter.api.Assertions.*;

class StorageCodecTest {
    static final class Output extends StorageCodec.Buf {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ByteOrder order = ByteOrder.BIG_ENDIAN;
        int remaining = 64, calls;
        ByteOrder order(){return order;}
        int writableBytes(){return remaining;}
        Output put(int value,int n){
            if(remaining<n)throw new IndexOutOfBoundsException();
            remaining-=n;
            calls++;
            for(int i=0;i<n;i++){
                int shift=8*(order==ByteOrder.BIG_ENDIAN?n-1-i:i);
                bytes.write(value>>>shift);
            }
            return this;
        }
        Output writeByte(int v){return put(v,1);}
        Output writeShort(int v){return put(v,2);}
        Output writeMedium(int v){return put(v,3);}
        Output writeInt(int v){return put(v,4);}
    }

    static byte[] reference(long value){
        var out=new ByteArrayOutputStream();
        do {
            int v=(int)value&127;
            value>>>=7;
            out.write(value==0?v:v|128);
        }while(value!=0);
        return out.toByteArray();
    }

    @Test void wireOrderAndLengthAcrossEveryBoundary(){
        Random random=new Random(64372);
        for(int n=0;n<8192;n++){
            long v=n<192?(1L<<(n/3))+n%3-1:random.nextLong();
            for(ByteOrder order:List.of(ByteOrder.LITTLE_ENDIAN,ByteOrder.BIG_ENDIAN)){
                var output=new Output();output.order=order;
                assertSame(output,StorageCodec.writeLong(output,v));
                assertArrayEquals(reference(v),output.bytes.toByteArray());
                assertEquals(output.bytes.size(),StorageCodec.longSize(v));
                var ints=new Output();ints.order=order;
                assertSame(ints,StorageCodec.writeIntTail(ints,(int)v));
                assertArrayEquals(reference(Integer.toUnsignedLong((int)v)),ints.bytes.toByteArray());
            }
        }
    }

    @Test void fewerWriteCallsWithHeadroomAndOriginalPartialWritesAtTheBoundary(){
        var whole=new Output();
        StorageCodec.writeLong(whole,-1);
        assertEquals(3,whole.calls);
        var ints=new Output();
        StorageCodec.writeIntTail(ints,-1);
        assertEquals(2,ints.calls);
        for(int n=0;n<10;n++){
            var part=new Output();part.remaining=n;
            assertThrows(IndexOutOfBoundsException.class,()->StorageCodec.writeLong(part,-1));
            assertArrayEquals(Arrays.copyOf(reference(-1),n),part.bytes.toByteArray());
            assertEquals(n,part.calls);
            if(n<5){
                var cut=new Output();cut.remaining=n;
                assertThrows(IndexOutOfBoundsException.class,()->StorageCodec.writeIntTail(cut,-1));
                assertArrayEquals(Arrays.copyOf(reference(0xffffffffL),n),cut.bytes.toByteArray());
            }
        }
    }

    @Test void onlyReuseExactWidths(){
        byte[] src={1,2,3};
        assertSame(src,StorageCodec.pad(src,3));
        assertArrayEquals(new byte[]{1,2,3,0,0},StorageCodec.pad(src,5));
        assertArrayEquals(new byte[]{1,2},StorageCodec.pad(src,2));
    }

    @Test void allLaneWidthsAndPartialWordsRespectTheOutputSlice(){
        Random random=new Random(33068);
        for(int width=1;width<=32;width++){
            int lanes=64/width;
            for(int size:new int[]{0,1,lanes-1,lanes,lanes+1,63,64,4096}){
                int[] dst=new int[size+2];
                Arrays.fill(dst,42);
                long[] words=random.longs((size+lanes-1)/lanes).toArray();
                StorageCodec.unpack(dst,words,size,width);
                for(int i=0;i<size;i++){
                    assertEquals((int)((words[i/lanes]>>>(i%lanes*width))&((1L<<width)-1)),dst[i]);
                }
                assertEquals(42,dst[size]);
                assertEquals(42,dst[size+1]);
            }
        }
    }

    record Bits(int[] entries) implements StorageCodec.Bits {
        public int getSize(){return entries.length;}
        public void unpack(int[] dest){System.arraycopy(entries,0,dest,0,entries.length);}
    }
    @Test void alternatingPaletteOnlyResolvesEachIdOnceOnKnownClasses(){
        Object a=new Object(),b=new Object();
        var target=new StorageCodec.HashPalette(new Object[]{b,a});
        var source=new StorageCodec.HashPalette(new Object[]{a,b});
        int[] entries=new int[4096];
        for(int i=0;i<entries.length;i++)entries[i]=i&1;
        int[] result=StorageCodec.remap(new Bits(entries),source,target);
        for(int i=0;i<entries.length;i++)assertEquals(1-(i&1),result[i]);
        assertEquals(2,source.reads);
        assertEquals(2,target.writes);
        var opaque=new StorageCodec.HashPalette(new Object[]{a,b}){};
        assertArrayEquals(result,StorageCodec.remap(new Bits(entries),opaque,target));
        assertEquals(4096,opaque.reads);
        assertEquals(4098,target.writes);
    }

    @Test void noTruncationAboveByteRangeAndNoCrossCallReuse(){
        Object[] objects=new Object[257];Arrays.setAll(objects,n->new Object());
        int[] ids=new int[4096];Arrays.setAll(ids,n->(n&1)*256);
        var source=new StorageCodec.HashPalette(objects);
        var dest=new StorageCodec.Global(objects.clone());
        assertArrayEquals(ids,StorageCodec.remap(new Bits(ids),source,dest));
        assertEquals(2049,source.reads);
        Collections.swap(Arrays.asList(dest.values),0,256);
        int[] swapped=StorageCodec.remap(new Bits(ids),source,dest);
        for(int i=0;i<ids.length;i++)assertEquals(256-ids[i],swapped[i]);
        assertEquals(4098,source.reads);
    }

    @Test void excludedGroupRetainsWholeOriginalClassAndUnknownGroupIsRejected()throws Exception{
        var writer=new ClassWriter(0);
        String name="net/minecraft/network/VarLong";
        writer.visit(V21,ACC_PUBLIC,name,null,"java/lang/Object",null);
        var method=writer.visitMethod(ACC_PUBLIC|ACC_STATIC,"getByteSize","(J)I",null,null);
        method.visitCode();method.visitInsn(ICONST_1);method.visitInsn(IRETURN);
        method.visitMaxs(1,2);method.visitEnd();writer.visitEnd();
        byte[] raw=writer.toByteArray();
        var patch=Edits.patch(name,raw);
        assertEquals(1,patch.count("packet"));
        byte[] row=(name+" "+Edits.sha(raw)+" "+Edits.sha(patch.bytes())).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertThrows(IOException.class,()->new Startup(new ByteArrayInputStream(row),"notagroup"));
        var filtered=new Startup(new ByteArrayInputStream(row)," ai, PACKET,packet ");
        var allowed=new Startup(new ByteArrayInputStream(row),"ai");
        var loader=getClass().getClassLoader();
        assertNull(filtered.transform(loader,name,null,null,raw));
        assertArrayEquals(patch.bytes(),allowed.transform(loader,name,null,null,raw));
    }
}
