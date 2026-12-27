package io.pulseguard.core;

import java.util.List;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import static org.objectweb.asm.Opcodes.*;

/** Lower only three direct, sequential List.stream().anyMatch(...) calls. */
final class Streams {
    private static final String LIST="java/util/List", PRED="java/util/function/Predicate",
            STREAM="java/util/stream/Stream", ITER="java/util/Iterator";
    private static final String HELPER="pulseguard$anyMatch", TEST="(L"+PRED+";)Z",
            DESC="(L"+LIST+";L"+PRED+";)Z";
    static final String SLEEP="net/minecraft/server/players/SleepStatus",
            GOLEM="net/minecraft/world/entity/ai/sensing/GolemSensor",
            ENCHANT="net/minecraft/world/item/enchantment/Enchantment";
    private static final String ENTITY="net/minecraft/world/entity/", SLOT="L"+ENTITY+"EquipmentSlot;",
            PLAYER=ENTITY+"player/Player";

    private static boolean direct(AbstractInsnNode i,String owner,String name,String desc){
        return i instanceof MethodInsnNode c && c.getOpcode()==INVOKEINTERFACE && c.itf
                && c.owner.equals(owner) && c.name.equals(name) && c.desc.equals(desc);
    }

    private static boolean predicate(String owner,InvokeDynamicInsnNode d){
        if(!d.name.equals("test") || !d.desc.equals("("+(owner.equals(ENCHANT)?SLOT:"")+")L"+PRED+";")
                ||d.bsm.getTag()!=H_INVOKESTATIC || !d.bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory")
                ||!d.bsm.getName().equals("metafactory") ||d.bsmArgs.length!=3
                ||!Type.getMethodType("(Ljava/lang/Object;)Z").equals(d.bsmArgs[0])
                ||!(d.bsmArgs[1] instanceof Handle h) ||h.isInterface())return false;
        if(owner.equals(SLEEP))return h.getTag()==H_INVOKEVIRTUAL && h.getOwner().equals(PLAYER)
                &&h.getName().equals("isSleepingLongEnough") &&h.getDesc().equals("()Z")
                &&Type.getMethodType("(Lnet/minecraft/server/level/ServerPlayer;)Z").equals(d.bsmArgs[2]);
        String element="L"+ENTITY+(owner.equals(ENCHANT)?"EquipmentSlotGroup":"LivingEntity")+";";
        return h.getTag()==H_INVOKESTATIC &&h.getOwner().equals(owner)
                &&(owner.equals(ENCHANT)?h.getName().equals("lambda$matchingSlot$0")
                ||h.getName().equals("lambda$matchingSlot$1"):h.getName().equals("lambda$checkForNearbyGolem$0"))
                &&h.getDesc().equals("("+(owner.equals(ENCHANT)?SLOT:"")+element+")Z")
                &&Type.getMethodType("("+element+")Z").equals(d.bsmArgs[2]);
    }

    static void rewrite(ClassNode node,List<String> sites) throws AnalyzerException {
        String key=switch(node.name){
            case SLEEP -> "areEnoughDeepSleeping(ILjava/util/List;)Z";
            case GOLEM -> "checkForNearbyGolem(L"+ENTITY+"LivingEntity;)V";
            case ENCHANT -> "matchingSlot("+SLOT+")Z";
            default -> null;
        };
        if(key==null || (node.access&ACC_INTERFACE)!=0)return;
        MethodNode method=null;
        for(var m:node.methods){
            if(m.name.equals(HELPER))return;
            if((m.name+m.desc).equals(key))method=m;
        }
        if(method==null || ((method.access&ACC_STATIC)!=0)!=node.name.equals(GOLEM))return;
        AbstractInsnNode start=null,end=null;
        for(var i:method.instructions){
            if(!direct(i,LIST,"stream","()L"+STREAM+";"))continue;
            // Adjacency also excludes incoming jumps, try boundaries and stack map frames.
            var next=i.getNext();
            if(node.name.equals(ENCHANT)){
                if(!Edits.variable(next,ALOAD,1))continue;
                next=next.getNext();
            }
            if(!(next instanceof InvokeDynamicInsnNode d) ||!predicate(node.name,d)
                    ||!direct(d.getNext(),STREAM,"anyMatch",TEST))continue;
            if(start!=null)return;
            start=i;
            end=d.getNext();
        }
        if(start==null)return;
        // Preserve the receiver null check before linking the lambda. Keep the original
        // invokedynamic, its captured argument and the original result consumer untouched.
        var code=method.instructions;
        code.insertBefore(start,new InsnNode(DUP));
        code.insertBefore(start,new MethodInsnNode(INVOKEVIRTUAL,"java/lang/Object","getClass","()Ljava/lang/Class;",false));
        code.set(start,new InsnNode(POP));
        code.set(end,new MethodInsnNode(INVOKESTATIC,node.name,HELPER,DESC,false));
        var helper=makeLoop();
        new Analyzer<>(new BasicVerifier()).analyze(node.name,method);
        new Analyzer<>(new BasicVerifier()).analyze(node.name,helper);
        node.methods.add(helper);
        sites.add("stream "+method.name+" "+STREAM+".anyMatch");
    }

    private static MethodNode makeLoop(){
        var m=new MethodNode(ACC_PRIVATE|ACC_STATIC|ACC_SYNTHETIC,HELPER,DESC,null,null);
        Label fast=new Label(),loop=new Label(),end=new Label();
        m.visitCode();
        // These JDK collections and the stock Guava / fastutil implementations have ordered
        // iterators. Keep the original stream dispatch for unknown or plugin-defined Lists.
        m.visitVarInsn(ALOAD,0);
        m.visitMethodInsn(INVOKEVIRTUAL,"java/lang/Object","getClass","()Ljava/lang/Class;",false);
        m.visitLdcInsn(Type.getType(java.util.ArrayList.class));
        m.visitJumpInsn(IF_ACMPEQ,fast);
        m.visitVarInsn(ALOAD,0);
        m.visitMethodInsn(INVOKEVIRTUAL,"java/lang/Object","getClass","()Ljava/lang/Class;",false);
        m.visitMethodInsn(INVOKEVIRTUAL,"java/lang/Class","getName","()Ljava/lang/String;",false);
        m.visitVarInsn(ASTORE,2);
        for(String name:List.of("java.util.ImmutableCollections$List12","java.util.ImmutableCollections$ListN",
                "java.util.Arrays$ArrayList","com.google.common.collect.RegularImmutableList",
                "com.google.common.collect.SingletonImmutableList","it.unimi.dsi.fastutil.objects.ObjectArrayList")){
            m.visitVarInsn(ALOAD,2);
            m.visitLdcInsn(name);
            m.visitMethodInsn(INVOKEVIRTUAL,"java/lang/String","equals","(Ljava/lang/Object;)Z",false);
            m.visitJumpInsn(IFNE,fast);
        }
        m.visitVarInsn(ALOAD,0);
        m.visitMethodInsn(INVOKEINTERFACE,LIST,"stream","()L"+STREAM+";",true);
        m.visitVarInsn(ALOAD,1);
        m.visitMethodInsn(INVOKEINTERFACE,STREAM,"anyMatch",TEST,true);
        m.visitInsn(IRETURN);
        m.visitLabel(fast);
        m.visitFrame(F_NEW,2,new Object[]{LIST,PRED},0,null);
        m.visitVarInsn(ALOAD,0);
        m.visitMethodInsn(INVOKEINTERFACE,LIST,"iterator","()L"+ITER+";",true);
        m.visitVarInsn(ASTORE,2);
        m.visitLabel(loop);
        m.visitFrame(F_NEW,3,new Object[]{LIST,PRED,ITER},0,null);
        m.visitVarInsn(ALOAD,2);
        m.visitMethodInsn(INVOKEINTERFACE,ITER,"hasNext","()Z",true);
        m.visitJumpInsn(IFEQ,end);
        m.visitVarInsn(ALOAD,1);
        m.visitVarInsn(ALOAD,2);
        m.visitMethodInsn(INVOKEINTERFACE,ITER,"next","()Ljava/lang/Object;",true);
        m.visitMethodInsn(INVOKEINTERFACE,PRED,"test","(Ljava/lang/Object;)Z",true);
        m.visitJumpInsn(IFEQ,loop);
        m.visitInsn(ICONST_1);
        m.visitInsn(IRETURN);
        m.visitLabel(end);
        m.visitFrame(F_NEW,3,new Object[]{LIST,PRED,ITER},0,null);
        m.visitInsn(ICONST_0);
        m.visitInsn(IRETURN);
        m.visitMaxs(2,3);
        m.visitEnd();
        return m;
    }
}
