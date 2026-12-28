package io.pulseguard.core;

import java.util.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import static org.objectweb.asm.Opcodes.*;

/** Pure classfile edits shared by the offline verifier and startup component. No application classes loaded. */
final class Edits {
    static final String PATH="net/minecraft/world/entity/ai/navigation/PathNavigation";
    static final String SPAWN="net/minecraft/world/level/NaturalSpawner";
    static final String EVENT="com/destroystokyo/paper/event/entity/";
    static final Set<String> TYPES=Set.of(
        "net/minecraft/core/Direction","net/minecraft/core/Direction$Axis",
        "net/minecraft/world/entity/EquipmentSlot","net/minecraft/world/entity/MobCategory",
        "net/minecraft/world/InteractionHand","net/minecraft/world/Difficulty",
        "net/minecraft/world/level/block/state/properties/RedstoneSide",
        "net/minecraft/world/level/block/Rotation","net/minecraft/world/level/block/Mirror");
    static final Handle BOOT=new Handle(H_INVOKESTATIC,"java/lang/invoke/ConstantBootstraps","invoke",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/Class;Ljava/lang/invoke/MethodHandle;[Ljava/lang/Object;)Ljava/lang/Object;",false);
    record Product(byte[] bytes,int loops,int guards,List<String> sites) {
        int count(String kind){return (int)sites.stream().filter(s->s.startsWith(kind+" ")).count();}
    }
    static boolean scope(String name){
        if(name==null)return false;
        if(name.endsWith(".class"))name=name.substring(0,name.length()-6);
        return (MobPass.scope(name)||NetworkPass.scope(name)||WorldPass.scope(name)||FoundationPass.scope(name)||PacketStoragePass.scope(name)||BrainPaths.scope(name)||CollisionPass.scope(name)||HopperWire.scope(name)||
                HotPaths.HASHES.contains(name)||name.equals("net/minecraft/server/players/SleepStatus")||
                name.equals("net/minecraft/world/item/enchantment/Enchantment")||name.startsWith("net/minecraft/world/level/")||
                name.startsWith("net/minecraft/world/entity/")||name.startsWith("net/minecraft/server/level/"));
    }
    static String sha(byte[] b){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    static Product patch(String name,byte[] bytes) throws AnalyzerException {
        if(!scope(name))return null;
        var input=new ClassReader(bytes);
        if(!name.equals(input.getClassName()))return null;
        var node=new ClassNode();
        input.accept(node,ClassReader.EXPAND_FRAMES);
        if(node.version<V21||node.version>V25)return null;
        var sites=new ArrayList<String>();
        int loops=0,guards=0;
        for(MethodNode method:node.methods){
            if(method.name.startsWith("<")||method.instructions.size()==0)continue;
            int entry=sites.size();
            if(HotPaths.scalar(name,method))sites.add("scalar "+method.name+" java/util/Objects.hash");
            for(AbstractInsnNode i:method.instructions.toArray()){
                if(i instanceof MethodInsnNode call && isolatedLoop(method,call)){
                    Handle supplier=new Handle(H_INVOKESTATIC,call.owner,"values",call.desc,false);
                    // One JVM-resolved array per class / enum. No new fields, methods or live dependencies.
                    ConstantDynamic value=new ConstantDynamic("pulseguard$values",call.desc.substring(2),BOOT,supplier);
                    method.instructions.set(call,new LdcInsnNode(value));
                    loops++;sites.add("enum "+method.name+" "+call.owner);
                } else if(i instanceof FieldInsnNode field && HotPaths.plane(method,field)){
                    sites.add("plane "+method.name+" "+HotPaths.PLANE+".HORIZONTAL");
                } else if(i instanceof TypeInsnNode alloc && alloc.getOpcode()==NEW && guard(name,method,alloc)){
                    guards++;sites.add("event "+method.name+" "+alloc.desc);
                }
            }
            if(entry!=sites.size())new Analyzer<>(new BasicVerifier()).analyze(name,method);
        }
        Streams.rewrite(node,sites);
        PacketStoragePass.rewrite(node,sites);
        BrainPaths.rewrite(node,sites);
        CollisionPass.rewrite(node,sites);
        HopperWire.rewrite(node,sites);
        FoundationPass.rewrite(node,sites);
        MobPass.rewrite(node,sites);
        WorldPass.rewrite(node,sites);
        NetworkPass.rewrite(node,sites);
        if(sites.isEmpty())return null;
        ClassWriter writer=new ClassWriter(input,0);
        node.accept(writer);
        return new Product(writer.toByteArray(),loops,guards,List.copyOf(sites));
    }
    // Only an exact javac array-for shape. Reject escaping arrays, reused locals and extra readers.
    static boolean isolatedLoop(MethodNode method,MethodInsnNode call){
        if(call.getOpcode()!=INVOKESTATIC||call.itf||!call.name.equals("values")||!TYPES.contains(call.owner)||
            !call.desc.equals("()[L"+call.owner+";"))return false;
        AbstractInsnNode[] a=new AbstractInsnNode[12];
        AbstractInsnNode p=call;
        for(int i=0;i<a.length;i++){
            p=next(p);
            if(p==null)return false;
            a[i]=p;
        }
        if(!(a[0] instanceof VarInsnNode array)||array.getOpcode()!=ASTORE||
           !variable(a[1],ALOAD,array.var)||a[2].getOpcode()!=ARRAYLENGTH||
           !(a[3] instanceof VarInsnNode size)||size.getOpcode()!=ISTORE||
           a[4].getOpcode()!=ICONST_0||!(a[5] instanceof VarInsnNode pos)||pos.getOpcode()!=ISTORE||
           !variable(a[6],ILOAD,pos.var)||!variable(a[7],ILOAD,size.var)||a[8].getOpcode()!=IF_ICMPGE||
           !variable(a[9],ALOAD,array.var)||!variable(a[10],ILOAD,pos.var)||a[11].getOpcode()!=AALOAD)return false;
        for(AbstractInsnNode i:method.instructions){
            if(i instanceof VarInsnNode v&&v.var==array.var&&i!=a[0]&&i!=a[1]&&i!=a[9])return false;
            if(i instanceof IincInsnNode v&&v.var==array.var)return false;
        }
        return true;
    }
    static boolean variable(AbstractInsnNode node,int op,int index){
        return node instanceof VarInsnNode v && v.getOpcode()==op&&v.var==index;
    }
    static AbstractInsnNode next(AbstractInsnNode i){
        do{i=i.getNext();}while(i!=null&&i.getOpcode()<0);
        return i;
    }
    // Jump only to the existing success frame. In particular, the world-border branch stays upstream.
    private static boolean guard(String name,MethodNode m,TypeInsnNode alloc){
        boolean path=name.equals(PATH)&&m.name.equals("createPath")&&alloc.desc.equals(EVENT+"EntityPathfindEvent");
        boolean mob=name.equals(SPAWN)&&(m.name.equals("isValidSpawnPostitionForType")||m.name.equals("isValidSpawnPositionForType"))
                &&alloc.desc.equals(EVENT+"PreCreatureSpawnEvent");
        if(!path&&!mob&&!HotPaths.simple(name,m,alloc))return false;
        AbstractInsnNode cursor=alloc;
        int stored=-1;
        JumpInsnNode success=null;
        int count=0;
        for(;count<26;count++){
            cursor=next(cursor);
            if(cursor==null)return false;
            if(cursor instanceof VarInsnNode v && v.getOpcode()==ASTORE){
                if(!mob||stored!=-1)return false;
                stored=v.var;
            }
            if(cursor instanceof MethodInsnNode call&&call.owner.equals(alloc.desc)&&call.name.equals("callEvent")&&call.desc.equals("()Z")){
                if(!(next(cursor) instanceof JumpInsnNode jump)||jump.getOpcode()!=IFNE)return false;
                success=jump;break;
            }
        }
        if(success==null || (mob&&stored<0))return false;
        if(mob){
            for(AbstractInsnNode i=success.label;i!=null;i=i.getNext())if(variable(i,ALOAD,stored))return false;
            for(AbstractInsnNode i=m.instructions.getFirst();i!=alloc;i=i.getNext())if(i.getOpcode()>=0&&i instanceof VarInsnNode v&&v.var==stored)return false;
        }
        var code=new InsnList();
        // The javac success frame for spawn includes the now-dead local of the event type.
        if(mob){code.add(new InsnNode(ACONST_NULL));code.add(new VarInsnNode(ASTORE,stored));}
        code.add(new MethodInsnNode(INVOKESTATIC,alloc.desc,"getHandlerList","()Lorg/bukkit/event/HandlerList;",false));
        code.add(new MethodInsnNode(INVOKEVIRTUAL,"org/bukkit/event/HandlerList","getRegisteredListeners","()[Lorg/bukkit/plugin/RegisteredListener;",false));
        code.add(new InsnNode(ARRAYLENGTH));
        code.add(new JumpInsnNode(IFEQ,success.label));
        // NEW is referenced by the uninitialized values in the nullable-target stack maps.
        // Keep the original control-flow labels on the guard, retarget just those NEW references.
        var atNew=new LabelNode();
        code.add(atNew);
        for(AbstractInsnNode anchor=alloc.getPrevious();anchor!=null&&anchor.getOpcode()<0;anchor=anchor.getPrevious()){
            if(anchor instanceof LabelNode old){
                for(AbstractInsnNode item:m.instructions)if(item instanceof FrameNode frame){
                    if(frame.local!=null)Collections.replaceAll(frame.local,old,atNew);
                    if(frame.stack!=null)Collections.replaceAll(frame.stack,old,atNew);
                }
            }
        }
        m.instructions.insertBefore(alloc,code);
        return true;
    }
}
