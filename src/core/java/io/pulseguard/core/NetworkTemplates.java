package io.pulseguard.core;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.function.Consumer;

/** Compiled templates. All lightweight types below are replaced by actual server classes before insertion. */
final class NetworkTemplates {
    interface View {}
    record Pos(int x,int z){}
    abstract static class Positioned implements View {
        abstract int minX();
        abstract int minZ();
        abstract int viewDistance();
        abstract boolean squareIntersects(Positioned other);
        abstract boolean contains(int x,int z);
    }

    // N01. For a normal view the accepted z coordinates in each column form one closed interval.
    static boolean difference(View oldView,View newView,Consumer<Pos> add,Consumer<Pos> remove) {
        if(!(oldView instanceof Positioned a) || !(newView instanceof Positioned b))return false;
        if(a==b)return true;
        int da=a.viewDistance(),db=b.viewDistance();
        if(da<=0||db<=0||da>128||db>128)return false;
        int ax=a.minX()+da+1,az=a.minZ()+da+1,bx=b.minX()+db+1,bz=b.minZ()+db+1;
        if(ax< -2000000||ax>2000000||az< -2000000||az>2000000||
           bx< -2000000||bx>2000000||bz< -2000000||bz>2000000||!a.squareIntersects(b))return false;
        if(ax==bx&&az==bz&&da==db)return true;
        int last=Math.max(ax+da,bx+db)+1;
        for(int x=Math.min(ax-da,bx-db)-1;x<=last;x++){
            int dx=Math.max(Math.abs(x-ax)-2,0),ex=Math.max(Math.abs(x-bx)-2,0);
            int ar=da*da-1-dx*dx,br=db*db-1-ex*ex;
            int al=ar<0?-1:2+(int)Math.sqrt(ar),bl=br<0?-1:2+(int)Math.sqrt(br);
            if(al<0){
                for(int z=bz-bl;z<=bz+bl;z++)add.accept(new Pos(x,z));
            }else if(bl<0){
                for(int z=az-al;z<=az+al;z++)remove.accept(new Pos(x,z));
            }else{
                int a1=az-al,a2=az+al,b1=bz-bl,b2=bz+bl;
                if(a1<b1){
                    for(int z=a1;z<=Math.min(a2,b1-1);z++)remove.accept(new Pos(x,z));
                }else{
                    for(int z=b1;z<=Math.min(b2,a1-1);z++)add.accept(new Pos(x,z));
                }
                if(a2>b2){
                    for(int z=Math.max(a1,b2+1);z<=a2;z++)remove.accept(new Pos(x,z));
                }else{
                    for(int z=Math.max(b1,a2+1);z<=b2;z++)add.accept(new Pos(x,z));
                }
            }
        }
        return true;
    }

    // N02. A rectangle intersects the footprint iff its point nearest the view center does.
    static int around(View self,int x,int z,int west,int east,int north,int south){
        if(!(self instanceof Positioned p)||west<0||east<0||north<0||south<0||
           west>1024||east>1024||north>1024||south>1024||x< -2000000||x>2000000||z< -2000000||z>2000000)return -1;
        int d=p.viewDistance();
        if(d<=0||d>128)return -1;
        int cx=p.minX()+d+1,cz=p.minZ()+d+1;
        if(cx< -2000000||cx>2000000||cz< -2000000||cz>2000000)return -1;
        return p.contains(Math.max(x-west,Math.min(x+east,cx)),Math.max(z-north,Math.min(z+south,cz)))?1:0;
    }

    abstract static class Buf {
        abstract int writableBytes();
        abstract boolean isReadOnly();
        abstract Buf writeBytes(byte[] bytes);
    }
    abstract static class Friendly extends Buf {}
    abstract static class Registry extends Friendly {}
    static class Net {
        static int writeAscii(Buf buf,CharSequence sequence){throw new AssertionError();}
        static int utf8MaxBytes(int n){return n*3;}
    }
    static class Var {static Buf write(Buf buf,int n){throw new AssertionError();}}

    // N03. The original routine handles mutable text, non-ASCII, invalid bounds and small buffers.
    static boolean ascii(Buf out,CharSequence input,int limit){
        if(!(input instanceof String s)||s.length()>limit||limit<0||limit>1048576||
           s.length()>4096||out==null||out.writableBytes()<s.length()+5||out.isReadOnly())return false;
        for(int i=0;i<s.length();i++)if(s.charAt(i)>127)return false;
        int length=s.length();
        if(length>Net.utf8MaxBytes(limit))return false;
        Var.write(out,length);
        Net.writeAscii(out,s);
        return true;
    }

    // N04. Pack the EnumSet straight into the protocol mask, bypassing a temporary BitSet.
    static boolean enums(Friendly out,EnumSet<?> values,Class<?> type){
        if(out.getClass()!=Friendly.class&&out.getClass()!=Registry.class)return false;
        if(type==null||!type.isEnum()||values==null)return false;
        Object[] constants=type.getEnumConstants();
        byte[] mask=new byte[(constants.length+7)>>>3];
        for(int i=0;i<constants.length;i++){
            if(values.contains(constants[i]))mask[i>>>3]|=(byte)(1<<(i&7));
        }
        ((Buf)out).writeBytes(mask);
        return true;
    }

    interface Tag {
        byte getId();
        void write(DataOutput out)throws IOException;
    }
    abstract static class I implements Tag {}
    abstract static class B implements Tag {}
    abstract static class L implements Tag {}
    abstract static class S implements Tag {}
    static class Compound implements Tag {
        public byte getId(){return 10;}
        public void write(DataOutput out){}
        static void writeNamedTag(String key,Tag value,DataOutput out)throws IOException{throw new AssertionError();}
    }
    static class Tags implements Tag {
        public byte getId(){return 9;}
        public void write(DataOutput out){}
        Tags(){}
        Tags(List<Tag> data){}
        static boolean isWrapper(Compound compound){throw new AssertionError();}
    }
    interface FastIterator extends Iterator<Map.Entry<String,Tag>> {}
    interface FastEntries {FastIterator fastIterator();}
    abstract static class FastMap implements Map<String,Tag> {abstract FastEntries object2ObjectEntrySet();}
    // N05. Use a reusable entry cursor only when the entry never escapes the loop.
    static Iterator<Map.Entry<String,Tag>> entries(Map<String,Tag> data){
        if(data!=null&&data.getClass()==FastMap.class)return ((FastMap)data).object2ObjectEntrySet().fastIterator();
        return data.entrySet().iterator();
    }
    static boolean directMap(Map<String,Tag> data,DataOutput out)throws IOException{
        if(data==null||data.getClass()!=FastMap.class)return false;
        var it=((FastMap)data).object2ObjectEntrySet().fastIterator();
        while(it.hasNext()){
            Map.Entry<String,Tag> entry=it.next();
            Compound.writeNamedTag(entry.getKey(),entry.getValue(),out);
        }
        out.writeByte(0);
        return true;
    }
    // N06. These final value types all implement copy() by returning themselves.
    static Tags numericCopy(List<Tag> list){
        if(list==null||list.getClass()!=ArrayList.class||list.size()<8)return null;
        Object head=list.get(0);
        if(head==null)return null;
        Class<?> type=head.getClass();
        if(type!=I.class&&type!=B.class&&type!=L.class&&type!=S.class)return null;
        for(int i=1;i<list.size();i++){
            Object q=list.get(i);
            if(q==null||q.getClass()!=type)return null;
        }
        return new Tags(new ArrayList<>(list));
    }

    // N07. A missing or mismatched value still yields a fresh mutable container.
    static Compound compound(Map<String,Tag> tags,String name){
        Object tag=tags.get(name);
        return tag instanceof Compound value?value:new Compound();
    }
    static Tags list(Map<String,Tag> tags,String name){
        Object tag=tags.get(name);
        return tag instanceof Tags value?value:new Tags();
    }

    // N08. Exact ASCII grammar of UNQUOTED_KEY_MATCH, excluding the separate boolean-name guards.
    static boolean identifierKey(String key){
        if(key.isEmpty())return false;
        for(int i=0;i<key.length();i++){
            char c=key.charAt(i);
            if((c>='a'&&c<='z')||(c>='A'&&c<='Z')||c=='.'||c=='_')continue;
            if(i==0||!(c=='+'||c=='-'||(c>='0'&&c<='9')))return false;
        }
        return true;
    }

    // N09. Append plain spans in one operation. Preserve the original escape and quote-choice logic.
    static boolean quote(String text,StringBuilder out){
        if(text==null||out==null)return false;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if(c<32||c=='\\'||c=='"'||c=='\'')return false;
        }
        out.append('"').append(text).append('"');
        return true;
    }

    // N10. Indexed full-capacity reads leave both position and mark untouched.
    static ByteBuffer source(ByteBuffer source){
        return source.limit()==source.capacity()?source:source.duplicate().clear();
    }

    // N13. Emit an anonymous compound inline, including escaping an existing wrapper.
    static void writeElement(byte type,Tag value,DataOutput out)throws IOException{
        if(type!=10||(value instanceof Compound compound&&!Tags.isWrapper(compound))){
            value.write(out);
            return;
        }
        Objects.requireNonNull(value);
        out.writeByte(value.getId());
        if(value.getId()!=0){
            out.writeUTF("");
            value.write(out);
        }
        out.writeByte(0);
    }

    // N14. Primitive slices move directly without generic ArrayUtils.remove.

    static byte[] removeBytes(byte[] data,int index){
        byte[] result=new byte[data.length-1];
        if(index!=0)System.arraycopy(data,0,result,0,index);
        if(index<result.length)System.arraycopy(data,index+1,result,index,result.length-index);
        return result;
    }

    static int[] removeInts(int[] data,int index){
        int[] result=new int[data.length-1];
        if(index!=0)System.arraycopy(data,0,result,0,index);
        if(index<result.length)System.arraycopy(data,index+1,result,index,result.length-index);
        return result;
    }

    static long[] removeLongs(long[] data,int index){
        long[] result=new long[data.length-1];
        if(index!=0)System.arraycopy(data,0,result,0,index);
        if(index<result.length)System.arraycopy(data,index+1,result,index,result.length-index);
        return result;
    }
}
