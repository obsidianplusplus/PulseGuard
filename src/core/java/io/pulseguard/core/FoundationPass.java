package io.pulseguard.core;

import java.io.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.objectweb.asm.Opcodes.*;

/** Exact Java templates for the pinned implementation classes. Template types never escape. */
final class FoundationPass {
    private static final String MC="net/minecraft/", C=MC+"core/", U=MC+"util/",
            MAP=MC+"world/level/saveddata/maps/MapItemSavedData$", TICKS=MC+"world/ticks/";
    private static final String MODEL="io/pulseguard/core/FoundationModels$";
    private static final Map<String,String> TYPES = Map.ofEntries(
            Map.entry("Cursor",C+"Cursor3D"),Map.entry("Section",C+"SectionPos"),
            Map.entry("MathOps",U+"Mth"),Map.entry("Colors",U+"ARGB"),
            Map.entry("Text",U+"StringUtil"),Map.entry("Inventory",C+"NonNullList"),
            Map.entry("Ring",U+"ArrayListDeque"),Map.entry("ChunkTicks",TICKS+"LevelChunkTicks"),
            Map.entry("Block",C+"BlockPos"),Map.entry("Saved",TICKS+"SavedTick"),
            Map.entry("Scheduled",TICKS+"ScheduledTick"),Map.entry("PixelPatch",MAP+"MapPatch"),
            Map.entry("MapView",MAP+"HoldingPlayer"),Map.entry("Weighted",U+"random/Weighted"),
            Map.entry("Selector",U+"random/WeightedList$Compact"),Map.entry("Types",U+"ClassInstanceMultiMap"));
    private static final Map<String,Map<String,String>> TARGETS=Map.ofEntries(
            Map.entry("Cursor",Map.of("advance","F01-carry")),
            Map.entry("Section",Map.of("blockToSection","F02-packedSection")),
            Map.entry("MathOps",Map.of("wrapDegrees","F03-degreeRange","log2","F04-bitLength",
                    "ceillog2","F04-bitLength","smallestEncompassingPowerOfTwo","F04-bitLength")),
            Map.entry("Colors",Map.of("average","F05-colorAverage")),
            Map.entry("Text",Map.of("stripColor","F06-formatMarker","lineCount","F07-lines",
                    "endsWithNewLine","F07-lines","filterText","F08-cleanRuns")),
            Map.entry("Inventory",Map.of("clear","F09-linearClear")),
            Map.entry("Ring",Map.of("copyCount","F10-ringSegments","getIndex","F10-ringSegments")),
            Map.entry("ChunkTicks",Map.of("hasScheduledTick","F11-emptyTickIndex","pack","F12-tinyTickSave")),
            Map.entry("MapView",Map.of("createPatch","F13-pixelRows")),
            Map.entry("Selector",Map.of("get","F14-prefixWeights")),
            Map.entry("Types",Map.of("add","F15-baseBucket","remove","F15-baseBucket")));
    private static final Map<String,String> INDEX=new HashMap<>();
    static {for(String key:TARGETS.keySet())INDEX.put(TYPES.get(key),key);}
    static boolean scope(String owner){return INDEX.containsKey(owner);}
    static String map(String s){
        if(!s.contains(MODEL))return s;
        for(var e:TYPES.entrySet())s=s.replace(MODEL+e.getKey(),e.getValue());
        if(s.contains(MODEL))throw new IllegalStateException(s);
        return s;
    }
    static void frame(List<Object> frame){
        if(frame!=null)frame.replaceAll(x->x instanceof String s?map(s):x);
    }
    static void verify(ClassNode host,MethodNode m)throws AnalyzerException{
        new Analyzer<>(new BasicVerifier()).analyze(host.name,m);
    }
    static void rewrite(ClassNode host,List<String> sites)throws AnalyzerException {
        String key=INDEX.get(host.name);
        if(key==null || host.methods.stream().anyMatch(m->m.name.startsWith("pulseguard$original$")))return;
        ClassNode source=new ClassNode();
        try(var input=FoundationPass.class.getResourceAsStream("/"+MODEL+key+".class")){
            if(input==null)throw new IllegalStateException(key);
            new ClassReader(input).accept(source,ClassReader.EXPAND_FRAMES|ClassReader.SKIP_DEBUG);
        }catch(IOException e){throw new UncheckedIOException(e);}
        var names=TARGETS.get(key);
        for(var m:source.methods){
            boolean init=m.name.equals("pulseguard$prefix");
            if(!init&&!names.containsKey(m.name))continue;
            m.desc=map(m.desc);
            MethodNode old=null;
            if(!init){
                for(var h:host.methods)if(h.name.equals(m.name) && h.desc.equals(m.desc)){old=h;break;}
                if(old==null || ((old.access^m.access)&ACC_STATIC)!=0)continue;
            }
            boolean fallback=false;
            for(var ins:m.instructions){
                if(ins instanceof MethodInsnNode call){
                    call.owner=map(call.owner);call.desc=map(call.desc);
                    if(call.owner.equals(host.name)){
                        if(call.name.equals("original$"+m.name) && call.desc.equals(m.desc)){
                            fallback=true;call.name="pulseguard$"+call.name;
                            if(call.getOpcode()!=INVOKESTATIC)call.setOpcode(INVOKESPECIAL);
                        }else if(host.methods.stream().noneMatch(h->h.name.equals(call.name)&&h.desc.equals(call.desc)))
                            throw new IllegalArgumentException(call.name);
                    }
                }else if(ins instanceof FieldInsnNode field){
                    field.owner=map(field.owner);field.desc=map(field.desc);
                    if(field.owner.equals(host.name)&&host.fields.stream().noneMatch(f->f.name.equals(field.name)&&f.desc.equals(field.desc)))
                        throw new IllegalArgumentException(field.name);
                }else if(ins instanceof TypeInsnNode ti)ti.desc=map(ti.desc);
                else if(ins instanceof FrameNode f){frame(f.local);frame(f.stack);}
                else if(ins instanceof LdcInsnNode c && c.cst instanceof Type t)c.cst=Type.getType(map(t.getDescriptor()));
                else if(ins instanceof InvokeDynamicInsnNode)throw new IllegalArgumentException(m.name);
            }
            if(init){
                if(host.fields.stream().anyMatch(f->f.name.equals("pulseguard$ends")))throw new IllegalStateException("duplicate");
                host.fields.add(new FieldNode(ACC_FINAL|ACC_PRIVATE|ACC_SYNTHETIC,"pulseguard$ends","[I",null,null));
                m.access=ACC_PRIVATE|ACC_SYNTHETIC;
                verify(host,m);host.methods.add(m);
                int constructors=0;
                for(var h:host.methods)if(h.name.equals("<init>")){
                    for(var ins:h.instructions.toArray())if(ins.getOpcode()==RETURN){
                        InsnList add=new InsnList();
                        add.add(new VarInsnNode(ALOAD,0));add.add(new VarInsnNode(ALOAD,0));
                        add.add(new MethodInsnNode(INVOKESPECIAL,host.name,m.name,m.desc,false));
                        add.add(new FieldInsnNode(PUTFIELD,host.name,"pulseguard$ends","[I"));
                        h.instructions.insertBefore(ins,add);h.maxStack=Math.max(h.maxStack,2);
                        constructors++;
                    }
                    verify(host,h);
                }
                if(constructors!=1)throw new IllegalStateException("selector constructor");
                continue;
            }
            if(fallback){
                MethodNode saved=new MethodNode(ACC_PRIVATE|ACC_SYNTHETIC|(old.access&ACC_STATIC),
                        "pulseguard$original$"+m.name,m.desc,null,null);
                saved.instructions=old.instructions;saved.tryCatchBlocks=old.tryCatchBlocks;
                saved.maxStack=old.maxStack;saved.maxLocals=old.maxLocals;
                verify(host,saved);host.methods.add(saved);
            }
            old.instructions=m.instructions;old.tryCatchBlocks=m.tryCatchBlocks;
            old.maxStack=m.maxStack;old.maxLocals=m.maxLocals;
            old.localVariables=null;old.visibleLocalVariableAnnotations=null;old.invisibleLocalVariableAnnotations=null;
            verify(host,old);sites.add("foundation "+old.name+" "+names.get(m.name));
        }
    }
}
