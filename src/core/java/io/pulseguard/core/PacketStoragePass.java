package io.pulseguard.core;

import java.io.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.objectweb.asm.Opcodes.*;

/** Lower methods compiled from ordinary Java into the matching host, with no template linkage. */
final class PacketStoragePass {
    static final String INT="net/minecraft/network/VarInt",LONGVAR="net/minecraft/network/VarLong",
            FRIEND="net/minecraft/network/FriendlyByteBuf",BUF="io/netty/buffer/ByteBuf",
            STORAGE="net/minecraft/util/SimpleBitStorage",CHUNK="net/minecraft/world/level/chunk/",
            PALETTE=CHUNK+"PalettedContainer";
    private static final String TEMPLATE="io/pulseguard/core/StorageCodec";
    private static final Map<String,String> TYPES=Map.of("Buf",BUF,"Bits","net/minecraft/util/BitStorage",
            "Resize",CHUNK+"PaletteResize","Palette",CHUNK+"Palette","Linear",CHUNK+"LinearPalette",
            "Global",CHUNK+"GlobalPalette","HashPalette",CHUNK+"HashMapPalette");
    private static final Set<String> HOSTS=Set.of(INT,LONGVAR,FRIEND,STORAGE,PALETTE);
    static boolean scope(String n){return HOSTS.contains(n);}
    private static String mapped(String s){
        if(!s.contains(TEMPLATE))return s;
        for(var e:TYPES.entrySet())s=s.replace(TEMPLATE+"$"+e.getKey(),e.getValue());
        if(s.contains(TEMPLATE))throw new IllegalStateException("Template reference");
        return s;
    }
    private static void frame(List<Object> f){
        if(f!=null)f.replaceAll(o->o instanceof String s?mapped(s):o);
    }
    private static MethodNode template(String name){
        var c=new ClassNode();
        try(var in=PacketStoragePass.class.getResourceAsStream("StorageCodec.class")){
            if(in==null)throw new IllegalStateException("Missing templates");
            new ClassReader(in).accept(c,ClassReader.EXPAND_FRAMES|ClassReader.SKIP_DEBUG);
        }catch(IOException e){throw new UncheckedIOException(e);}
        var m=c.methods.stream().filter(it->name.equals(it.name)).findFirst().orElseThrow();
        m.access=ACC_PRIVATE|ACC_STATIC|ACC_SYNTHETIC;
        m.name="pulseguard$"+name;
        m.desc=mapped(m.desc);
        for(var i:m.instructions){
            if(i instanceof MethodInsnNode v){v.owner=mapped(v.owner);v.desc=mapped(v.desc);}
            else if(i instanceof FrameNode f){frame(f.local);frame(f.stack);}
            else if(i instanceof TypeInsnNode v)v.desc=mapped(v.desc);
            else if(i instanceof LdcInsnNode v && v.cst instanceof Type type)
                v.cst=Type.getType(mapped(type.getDescriptor()));
            else if(i instanceof FieldInsnNode v){v.owner=mapped(v.owner);v.desc=mapped(v.desc);}
            else if(i instanceof InvokeDynamicInsnNode)throw new IllegalStateException("Unexpected call site");
        }
        return m;
    }
    private static boolean calls(MethodNode m,String owner,String name){
        for(var i:m.instructions)if(i instanceof MethodInsnNode v && v.owner.equals(owner)&&v.name.equals(name))return true;
        return false;
    }
    private static void replace(MethodNode m,String source){
        var t=template(source);
        if(!t.desc.equals(m.desc)||(m.access&ACC_STATIC)==0)throw new IllegalStateException(m.name);
        m.instructions=t.instructions;m.maxStack=t.maxStack;m.maxLocals=t.maxLocals;
        m.localVariables=null;m.tryCatchBlocks.clear();
    }
    private static void add(ClassNode n,MethodNode m)throws AnalyzerException{
        new Analyzer<>(new BasicVerifier()).analyze(n.name,m);
        n.methods.add(m);
    }
    static void rewrite(ClassNode n,List<String> sites)throws AnalyzerException{
        if(!scope(n.name))return;
        for(var m:n.methods)if(m.name.startsWith("pulseguard$"))return;
        for(var m:List.copyOf(n.methods)){
            int before=sites.size();
            if(n.name.equals(INT)&&(m.name.equals("writeOld")||m.name.equals("writeSlow"))
                    &&m.desc.equals("(L"+BUF+";I)L"+BUF+";")&&calls(m,BUF,"writeByte")){
                replace(m,"writeIntTail");
                sites.add("packet "+m.name+" VarInt.batch");
            }else if(n.name.equals(LONGVAR)&&m.name.equals("write")&&m.desc.equals("(L"+BUF+";J)L"+BUF+";")
                    &&calls(m,BUF,"writeByte")){
                replace(m,"writeLong");
                sites.add("packet write VarLong.batch");
            }else if(n.name.equals(LONGVAR)&&m.name.equals("getByteSize")&&m.desc.equals("(J)I")){
                replace(m,"longSize");
                sites.add("packet getByteSize VarLong.leadingZeros");
            }else if(n.name.equals(FRIEND)&&m.name.equals("writeFixedBitSet")&&calls(m,"java/util/BitSet","toByteArray")){
                for(var i:m.instructions)if(i instanceof MethodInsnNode call&&call.getOpcode()==INVOKESTATIC
                        &&call.owner.equals("java/util/Arrays")&&call.name.equals("copyOf")&&call.desc.equals("([BI)[B")){
                    MethodNode helper=template("pad");add(n,helper);
                    call.owner=n.name;call.name=helper.name;
                    sites.add("packet "+m.name+" BitSet.exactWidth");break;
                }
            }else if(n.name.equals(PALETTE)&&m.name.equals("reencodeContents")
                    &&calls(m,CHUNK+"Palette","idFor")&&calls(m,CHUNK+"Palette","valueFor")
                    &&calls(m,CHUNK+"PaletteResize","noResizeExpected")){
                replace(m,"remap");
                sites.add("chunk "+m.name+" Palette.translation");
            }else if(n.name.equals(STORAGE)&&m.name.equals("unpack")&&m.desc.equals("([I)V")&&(m.access&ACC_STATIC)==0){
                var helper=template("unpack");
                add(n,helper);
                var b=new InsnList();
                b.add(new VarInsnNode(ALOAD,1));
                for(String key:List.of("data","size","bits")){
                    String desc=key.equals("data")?"[J":"I";
                    if(n.fields.stream().noneMatch(f->key.equals(f.name)&&desc.equals(f.desc)&&(f.access&ACC_FINAL)!=0))
                        throw new IllegalStateException("Storage layout");
                    b.add(new VarInsnNode(ALOAD,0));b.add(new FieldInsnNode(GETFIELD,n.name,key,desc));
                }
                b.add(new MethodInsnNode(INVOKESTATIC,n.name,helper.name,helper.desc,false));
                b.add(new InsnNode(RETURN));
                m.instructions=b;m.maxLocals=2;m.maxStack=4;m.localVariables=null;m.tryCatchBlocks.clear();
                sites.add("chunk unpack Packed.constantShifts");
            }
            if(sites.size()!=before)new Analyzer<>(new BasicVerifier()).analyze(n.name,m);
        }
    }
}
