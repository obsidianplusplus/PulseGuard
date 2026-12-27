package io.pulseguard.core;

import java.nio.ByteOrder;
import java.util.Arrays;

/**
 * Source for isolated bytecode templates. The transformer substitutes the
 * runtime types, never referring to the agent from an instrumented server class.
 */
final class StorageCodec {
    abstract static class Buf {
        abstract ByteOrder order();
        abstract int writableBytes();
        abstract Buf writeByte(int value);
        abstract Buf writeShort(int value);
        abstract Buf writeMedium(int value);
        abstract Buf writeInt(int value);
    }

    // Paper already has one- and two-byte forms. Only specialize its slow continuation.
    static Buf writeIntTail(Buf out,int v){
        if((v>>>14)!=0 && out.writableBytes()>=5 && out.order()==ByteOrder.BIG_ENDIAN){
            int a=(v&127)|128, b=((v>>>7)&127)|128, c=(v>>>14)&127;
            if((v>>>21)==0)out.writeMedium((a<<16)|(b<<8)|c);
            else{
                int d=(v>>>21)&127;
                int prefix=(a<<24)|(b<<16)|((c|128)<<8);
                if((v>>>28)==0)out.writeInt(prefix|d);
                else{
                    out.writeInt(prefix|d|128);
                    out.writeByte(v>>>28);
                }
            }
            return out;
        }
        while((v&-128)!=0){out.writeByte((v&127)|128);v>>>=7;}
        out.writeByte(v);
        return out;
    }
    static Buf writeLong(Buf out,long v){
        if((v&-128L)==0){out.writeByte((int)v);return out;}
        // Do not change partial writes at a buffer boundary or on a swapped view.
        if(out.writableBytes()>=10 && out.order()==ByteOrder.BIG_ENDIAN){
            while((v>>>28)!=0){
                int lane=(int)v;
                out.writeInt(((lane&127)<<24)|(((lane>>>7)&127)<<16)
                        |(((lane>>>14)&127)<<8)|((lane>>>21)&127)|0x80808080);
                v>>>=28;
            }
            int rest=(int)v;
            if(rest<128)out.writeByte(rest);
            else if(rest<16384)out.writeShort(((rest&127)<<8)|(rest>>>7)|0x8000);
            else if(rest<2097152)out.writeMedium(((rest&127)<<16)|(((rest>>>7)&127)<<8)|(rest>>>14)|0x808000);
            else out.writeInt(((rest&127)<<24)|(((rest>>>7)&127)<<16)
                        |(((rest>>>14)&127)<<8)|(rest>>>21)|0x80808000);
            return out;
        }
        while((v&-128L)!=0){out.writeByte(((int)v&127)|128);v>>>=7;}
        out.writeByte((int)v);
        return out;
    }
    static int longSize(long v){return (70-Long.numberOfLeadingZeros(v|1L))/7;}

    static byte[] pad(byte[] bytes,int width){
        return bytes.length==width?bytes:Arrays.copyOf(bytes,width);
    }


    // Constant shifts for full words. The partial word retains the same element bounds.
    static void unpack(int[] dst,long[] data,int size,int bits){
        int offset=0,word=0;
        switch(bits){
            case 4 -> {
                for(;offset<=size-16;offset+=16){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&15;
                    dst[offset+1]=(int)(packed>>>4)&15;
                    dst[offset+2]=(int)(packed>>>8)&15;
                    dst[offset+3]=(int)(packed>>>12)&15;
                    dst[offset+4]=(int)(packed>>>16)&15;
                    dst[offset+5]=(int)(packed>>>20)&15;
                    dst[offset+6]=(int)(packed>>>24)&15;
                    dst[offset+7]=(int)(packed>>>28)&15;
                    dst[offset+8]=(int)(packed>>>32)&15;
                    dst[offset+9]=(int)(packed>>>36)&15;
                    dst[offset+10]=(int)(packed>>>40)&15;
                    dst[offset+11]=(int)(packed>>>44)&15;
                    dst[offset+12]=(int)(packed>>>48)&15;
                    dst[offset+13]=(int)(packed>>>52)&15;
                    dst[offset+14]=(int)(packed>>>56)&15;
                    dst[offset+15]=(int)(packed>>>60)&15;
                }
            }
            case 5 -> {
                for(;offset<=size-12;offset+=12){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&31;
                    dst[offset+1]=(int)(packed>>>5)&31;
                    dst[offset+2]=(int)(packed>>>10)&31;
                    dst[offset+3]=(int)(packed>>>15)&31;
                    dst[offset+4]=(int)(packed>>>20)&31;
                    dst[offset+5]=(int)(packed>>>25)&31;
                    dst[offset+6]=(int)(packed>>>30)&31;
                    dst[offset+7]=(int)(packed>>>35)&31;
                    dst[offset+8]=(int)(packed>>>40)&31;
                    dst[offset+9]=(int)(packed>>>45)&31;
                    dst[offset+10]=(int)(packed>>>50)&31;
                    dst[offset+11]=(int)(packed>>>55)&31;
                }
            }
            case 6 -> {
                for(;offset<=size-10;offset+=10){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&63;
                    dst[offset+1]=(int)(packed>>>6)&63;
                    dst[offset+2]=(int)(packed>>>12)&63;
                    dst[offset+3]=(int)(packed>>>18)&63;
                    dst[offset+4]=(int)(packed>>>24)&63;
                    dst[offset+5]=(int)(packed>>>30)&63;
                    dst[offset+6]=(int)(packed>>>36)&63;
                    dst[offset+7]=(int)(packed>>>42)&63;
                    dst[offset+8]=(int)(packed>>>48)&63;
                    dst[offset+9]=(int)(packed>>>54)&63;
                }
            }
            case 7 -> {
                for(;offset<=size-9;offset+=9){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&127;
                    dst[offset+1]=(int)(packed>>>7)&127;
                    dst[offset+2]=(int)(packed>>>14)&127;
                    dst[offset+3]=(int)(packed>>>21)&127;
                    dst[offset+4]=(int)(packed>>>28)&127;
                    dst[offset+5]=(int)(packed>>>35)&127;
                    dst[offset+6]=(int)(packed>>>42)&127;
                    dst[offset+7]=(int)(packed>>>49)&127;
                    dst[offset+8]=(int)(packed>>>56)&127;
                }
            }
            case 8 -> {
                for(;offset<=size-8;offset+=8){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&255;
                    dst[offset+1]=(int)(packed>>>8)&255;
                    dst[offset+2]=(int)(packed>>>16)&255;
                    dst[offset+3]=(int)(packed>>>24)&255;
                    dst[offset+4]=(int)(packed>>>32)&255;
                    dst[offset+5]=(int)(packed>>>40)&255;
                    dst[offset+6]=(int)(packed>>>48)&255;
                    dst[offset+7]=(int)(packed>>>56)&255;
                }
            }
            case 9 -> {
                for(;offset<=size-7;offset+=7){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&511;
                    dst[offset+1]=(int)(packed>>>9)&511;
                    dst[offset+2]=(int)(packed>>>18)&511;
                    dst[offset+3]=(int)(packed>>>27)&511;
                    dst[offset+4]=(int)(packed>>>36)&511;
                    dst[offset+5]=(int)(packed>>>45)&511;
                    dst[offset+6]=(int)(packed>>>54)&511;
                }
            }
            case 10 -> {
                for(;offset<=size-6;offset+=6){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&1023;
                    dst[offset+1]=(int)(packed>>>10)&1023;
                    dst[offset+2]=(int)(packed>>>20)&1023;
                    dst[offset+3]=(int)(packed>>>30)&1023;
                    dst[offset+4]=(int)(packed>>>40)&1023;
                    dst[offset+5]=(int)(packed>>>50)&1023;
                }
            }
            case 11 -> {
                for(;offset<=size-5;offset+=5){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&2047;
                    dst[offset+1]=(int)(packed>>>11)&2047;
                    dst[offset+2]=(int)(packed>>>22)&2047;
                    dst[offset+3]=(int)(packed>>>33)&2047;
                    dst[offset+4]=(int)(packed>>>44)&2047;
                }
            }
            case 12 -> {
                for(;offset<=size-5;offset+=5){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&4095;
                    dst[offset+1]=(int)(packed>>>12)&4095;
                    dst[offset+2]=(int)(packed>>>24)&4095;
                    dst[offset+3]=(int)(packed>>>36)&4095;
                    dst[offset+4]=(int)(packed>>>48)&4095;
                }
            }
            case 15 -> {
                for(;offset<=size-4;offset+=4){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&32767;
                    dst[offset+1]=(int)(packed>>>15)&32767;
                    dst[offset+2]=(int)(packed>>>30)&32767;
                    dst[offset+3]=(int)(packed>>>45)&32767;
                }
            }
            case 13 -> {
                for(;offset<=size-4;offset+=4){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&8191;
                    dst[offset+1]=(int)(packed>>>13)&8191;
                    dst[offset+2]=(int)(packed>>>26)&8191;
                    dst[offset+3]=(int)(packed>>>39)&8191;
                }
            }
            case 14 -> {
                for(;offset<=size-4;offset+=4){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&16383;
                    dst[offset+1]=(int)(packed>>>14)&16383;
                    dst[offset+2]=(int)(packed>>>28)&16383;
                    dst[offset+3]=(int)(packed>>>42)&16383;
                }
            }
            case 16 -> {
                for(;offset<=size-4;offset+=4){
                    long packed=data[word++];
                    dst[offset+0]=(int)(packed>>>0)&65535;
                    dst[offset+1]=(int)(packed>>>16)&65535;
                    dst[offset+2]=(int)(packed>>>32)&65535;
                    dst[offset+3]=(int)(packed>>>48)&65535;
                }
            }
        }
        int lanes=64/bits;
        long mask=(1L<<bits)-1;
        for(;offset<=size-lanes;offset+=lanes){
            long packed=data[word++];
            for(int j=0;j<lanes;j++){
                dst[offset+j]=(int)(packed&mask);
                packed>>>=bits;
            }
        }
        if(offset<size){
            long packed=data[word];
            while(offset<size){
                dst[offset++]=(int)(packed&mask);
                packed>>>=bits;
            }
        }
    }

    interface Bits{int getSize();void unpack(int[] values);}
    interface Resize{static Resize noResizeExpected(){return null;}}
    interface Palette{Object valueFor(int id);int idFor(Object object,Resize fn);}
    static class HashPalette implements Palette{
        final Object[] values;
        int reads,writes;
        HashPalette(Object[] values){this.values=values;}
        public Object valueFor(int id){reads++;return values[id];}
        public int idFor(Object v,Resize fn){
            writes++;
            for(int j=0;j<values.length;j++)if(values[j]==v)return j;
            throw new IllegalArgumentException();
        }
    }
    static final class Linear extends HashPalette{Linear(Object[] values){super(values);}}
    static final class Global extends HashPalette{Global(Object[] values){super(values);}}

    // Same-class test is important. A third-party palette may resize or have side effects.
    static int[] remap(Bits storage,Palette source,Palette target){
        int[] values=new int[storage.getSize()];
        storage.unpack(values);
        Resize resize=Resize.noResizeExpected();
        int old=-1,mapped=-1;
        if(values.length==4096 && source!=target && source!=null && target!=null
                && (source.getClass()==HashPalette.class || source.getClass()==Linear.class)
                && (target.getClass()==HashPalette.class || target.getClass()==Global.class)){
            // Only allocate for heterogeneous sections. Sparse runs keep the last-ID algorithm.
            int changes=0;
            for(int i=1;i<64;i++)if(values[i]!=values[i-1])changes++;
            if(changes>=12){
                int[] ids=new int[256];
                for(int i=0;i<values.length;i++){
                    int id=values[i];
                    if(id!=old){
                        old=id;
                        int hit=(id&~255)==0?ids[id]:0;
                        if(hit!=0)mapped=hit-1;
                        else{
                            mapped=target.idFor(source.valueFor(id),resize);
                            if((id&~255)==0)ids[id]=mapped+1;
                        }
                    }
                    values[i]=mapped;
                }
                return values;
            }
        }
        for(int i=0;i<values.length;i++){
            int id=values[i];
            if(id!=old){
                old=id;
                mapped=target.idFor(source.valueFor(id),resize);
            }
            values[i]=mapped;
        }
        return values;
    }
}
