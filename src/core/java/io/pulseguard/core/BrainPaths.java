package io.pulseguard.core;

import java.io.*;
import java.util.*;
import java.util.function.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.objectweb.asm.Opcodes.*;

/** Three independent passes. Only the reviewed input and output digests are admitted by Startup. */
final class BrainPaths {
    static final String ENT="net/minecraft/world/entity/", PF="net/minecraft/world/level/pathfinder/",
        BRAIN=ENT+"ai/Brain", FINDER=PF+"PathFinder", SENSOR=ENT+"ai/sensing/NearestItemSensor",
        MOB=ENT+"Mob", ITEM=ENT+"item/ItemEntity", LEVEL="net/minecraft/server/level/ServerLevel";
    static boolean scope(String n){return FINDER.equals(n)||BRAIN.equals(n)||SENSOR.equals(n);}
    private static boolean call(AbstractInsnNode i,int op,String owner,String name,String desc){
        return i instanceof MethodInsnNode c && c.getOpcode()==op && c.owner.equals(owner)
            && c.name.equals(name) && c.desc.equals(desc);
    }
    private static boolean var(AbstractInsnNode i,int op,int slot){
        return i instanceof VarInsnNode v && v.getOpcode()==op && v.var==slot;
    }
    private static AbstractInsnNode[] ops(MethodNode m){
        return Arrays.stream(m.instructions.toArray()).filter(i->i.getOpcode()>=0).toArray(AbstractInsnNode[]::new);
    }
    static void rewrite(ClassNode c,List<String> sites)throws AnalyzerException{
        if(!scope(c.name)||c.methods.stream().anyMatch(m->m.name.startsWith("pulseguard$rank")))return;
        for(MethodNode m:List.copyOf(c.methods)){
            if(!m.tryCatchBlocks.isEmpty())continue;
            String site=null;
            if(c.name.equals(FINDER)&&m.name.equals("reconstructPath")
                    &&m.desc.equals("(L"+PF+"Node;Lnet/minecraft/core/BlockPos;Z)L"+PF+"Path;")&&path(m))
                site="path "+m.name+" appendThenReverse";
            if(c.name.equals(BRAIN)&&m.name.equals("activityRequirementsAreMet")
                    &&m.desc.equals("(L"+ENT+"schedule/Activity;)Z")&&activity(m))
                site="ai "+m.name+" oneLookup";
            if(c.name.equals(SENSOR)&&m.name.equals("doTick")
                    &&m.desc.equals("(L"+LEVEL+";L"+MOB+";)V")&&sensor(c,m))
                site="ai "+m.name+" stableNearestItem";
            if(site!=null){
                new Analyzer<>(new BasicVerifier()).analyze(c.name,m);
                sites.add(site);
            }
        }
    }

    // Node order is recovered once before the Path constructor sees the private ArrayList.
    static boolean path(MethodNode m){
        var a=ops(m);
        int p=0;
        if(a.length==28 && a[0] instanceof TypeInsnNode t && t.getOpcode()==NEW && t.desc.equals("java/util/ArrayList")
                && a[1].getOpcode()==DUP && call(a[2],INVOKESPECIAL,"java/util/ArrayList","<init>","()V"))p=3;
        else if(a.length==26 && call(a[0],INVOKESTATIC,"com/google/common/collect/Lists","newArrayList","()Ljava/util/ArrayList;"))p=1;
        else return false;
        if(!var(a[p],ASTORE,4)||!var(a[p+1],ALOAD,1)||!var(a[p+2],ASTORE,5))return false;
        for(int pos:new int[]{p+3,p+13}){
            if(!var(a[pos],ALOAD,4)||a[pos+1].getOpcode()!=ICONST_0||
                !(var(a[pos+2],ALOAD,5)||(pos==p+3&&var(a[pos+2],ALOAD,1)))
                ||!call(a[pos+3],INVOKEINTERFACE,"java/util/List","add","(ILjava/lang/Object;)V"))return false;
        }
        for(int pos:new int[]{p+7,p+10}){
            if(!var(a[pos],ALOAD,5)||!(a[pos+1] instanceof FieldInsnNode f)||f.getOpcode()!=GETFIELD||
                    !f.name.equals("cameFrom")||!f.owner.equals(PF+"Node")||!f.desc.equals("L"+PF+"Node;"))return false;
        }
        if(!(a[p+9] instanceof JumpInsnNode end)||end.getOpcode()!=IFNULL||Edits.next(end.label)!=a[p+18]
            ||!var(a[p+12],ASTORE,5)||!(a[p+17] instanceof JumpInsnNode back)||back.getOpcode()!=GOTO
            ||Edits.next(back.label)!=a[p+7]||!(a[p+18] instanceof TypeInsnNode make)
            ||make.getOpcode()!=NEW||!make.desc.equals(PF+"Path")||a[p+19].getOpcode()!=DUP
            ||!var(a[p+20],ALOAD,4)||!var(a[p+21],ALOAD,2)||!var(a[p+22],ILOAD,3)
            ||!call(a[p+23],INVOKESPECIAL,PF+"Path","<init>","(Ljava/util/List;Lnet/minecraft/core/BlockPos;Z)V")
            ||a[p+24].getOpcode()!=ARETURN)return false;
        for(int pos:new int[]{p+3,p+13}){
            m.instructions.remove(a[pos+1]);
            var add=(MethodInsnNode)a[pos+3];
            add.desc="(Ljava/lang/Object;)Z";
            m.instructions.insert(add,new InsnNode(POP));
        }
        m.instructions.insertBefore(make,new VarInsnNode(ALOAD,4));
        m.instructions.insertBefore(make,new MethodInsnNode(INVOKESTATIC,"java/util/Collections","reverse","(Ljava/util/List;)V",false));
        return true;
    }

    // HashMap.getOrDefault does one lookup and distinguishes an absent key from a present null.
    static boolean activity(MethodNode m){
        var a=ops(m);
        if(a.length<14||!var(a[0],ALOAD,0)||!var(a[2],ALOAD,1)
                ||!call(a[3],INVOKEINTERFACE,"java/util/Map","containsKey","(Ljava/lang/Object;)Z")
                ||!(a[4] instanceof JumpInsnNode j)||j.getOpcode()!=IFNE||Edits.next(j.label)!=a[7]
                ||a[5].getOpcode()!=ICONST_0||a[6].getOpcode()!=IRETURN||!var(a[7],ALOAD,0)||!var(a[9],ALOAD,1)
                ||!call(a[10],INVOKEINTERFACE,"java/util/Map","get","(Ljava/lang/Object;)Ljava/lang/Object;")
                ||!(a[11] instanceof TypeInsnNode t)||t.getOpcode()!=CHECKCAST||!t.desc.equals("java/util/Set")
                ||!call(a[12],INVOKEINTERFACE,"java/util/Set","iterator","()Ljava/util/Iterator;"))return false;
        for(int i:new int[]{1,8})if(!(a[i] instanceof FieldInsnNode f)||f.getOpcode()!=GETFIELD
                ||!f.name.equals("activityRequirements")||!f.owner.equals(BRAIN)||!f.desc.equals("Ljava/util/Map;"))return false;
        FrameNode frame=null;
        for(var n=j.label.getNext();n!=a[7];n=n.getNext())if(n instanceof FrameNode f)frame=f;
        if(frame==null||frame.type!=F_NEW||!frame.stack.isEmpty())return false;
        var list=m.instructions;
        list.insertBefore(a[3],new LdcInsnNode(Type.getObjectType(BRAIN)));
        list.set(a[3],new MethodInsnNode(INVOKEINTERFACE,"java/util/Map","getOrDefault",
                "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",true));
        list.insertBefore(j,new InsnNode(DUP));
        list.insertBefore(j,new LdcInsnNode(Type.getObjectType(BRAIN)));
        j.setOpcode(IF_ACMPNE);
        list.insert(j,new InsnNode(POP));
        for(int i=7;i<=10;i++)list.remove(a[i]);
        frame.stack.add("java/lang/Object");
        m.maxStack=Math.max(3,m.maxStack);
        return true;
    }

    // No server references are kept. Copy only self-contained JDK-only methods into this sensor.
    static final class Ranked {
        static Object pulseguard$rank(List<Object> items,ToDoubleFunction<Object> distance,Predicate<Object> visible){
            if(items.getClass()!=ArrayList.class){
                items.sort(Comparator.comparingDouble(distance));
                for(Object o:items)if(visible.test(o))return o;
                return null;
            }
            int n=items.size();
            if(n==0)return null;
            if(n==1){
                Object only=items.get(0);
                return visible.test(only)?only:null;
            }
            if(n<12){
                items.sort(Comparator.comparingDouble(distance));
                for(int i=0;i<n;i++){
                    Object o=items.get(i);
                    if(visible.test(o))return o;
                }
                return null;
            }
            double[] d=new double[n];
            int[] heap=new int[n];
            for(int i=0;i<n;i++){
                d[i]=distance.applyAsDouble(items.get(i));
                heap[i]=i;
            }
            for(int i=(n>>>1)-1;i>=0;i--)pulseguard$rankSift(heap,d,n,i);
            while(n>0){
                Object o=items.get(heap[0]);
                if(visible.test(o))return o;
                heap[0]=heap[--n];
                if(n!=0)pulseguard$rankSift(heap,d,n,0);
            }
            return null;
        }
        private static void pulseguard$rankSift(int[] h,double[] d,int n,int pos){
            int v=h[pos];
            while(pos<(n>>>1)){
                int child=pos*2+1;
                if(child+1<n){
                    int left=h[child],right=h[child+1],cmp=Double.compare(d[right],d[left]);
                    if(cmp<0||cmp==0&&right<left)child++;
                }
                int chosen=h[child],cmp=Double.compare(d[v],d[chosen]);
                if(cmp<0||cmp==0&&v<chosen)break;
                h[pos]=chosen;
                pos=child;
            }
            h[pos]=v;
        }
    }

    private static final String RANK_DESC="(Ljava/util/List;Ljava/util/function/ToDoubleFunction;Ljava/util/function/Predicate;)Ljava/lang/Object;";
    static boolean sensor(ClassNode c,MethodNode m)throws AnalyzerException{
        var a=ops(m);
        int p=0;
        while(p<a.length&&!(a[p] instanceof MethodInsnNode f&&f.name.equals("comparingDouble")))p++;
        if(p<8||p+22>=a.length||m.visibleLocalVariableAnnotations!=null||m.invisibleLocalVariableAnnotations!=null
                ||!(a[p-1] instanceof InvokeDynamicInsnNode dy)||dy.bsmArgs.length!=3
                ||!dy.bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory")||!dy.bsm.getName().equals("metafactory")
                ||!dy.name.equals("applyAsDouble")||!dy.desc.equals("(L"+MOB+";)Ljava/util/function/ToDoubleFunction;")
                ||!(dy.bsmArgs[1] instanceof Handle h)||!h.getName().equals("distanceToSqr")
                ||!h.getDesc().equals("(L"+ENT+"Entity;)D")||!var(a[p-6],ALOAD,4)||!var(a[p-5],ALOAD,2)
                ||!var(a[p-7],ASTORE,4)||!call(a[p-8],INVOKEVIRTUAL,LEVEL,"getEntitiesOfClass",
                    "(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;")
                ||!call(a[p],INVOKESTATIC,"java/util/Comparator","comparingDouble","(Ljava/util/function/ToDoubleFunction;)Ljava/util/Comparator;")
                ||!call(a[p+1],INVOKEINTERFACE,"java/util/List","sort","(Ljava/util/Comparator;)V")
                ||a[p+2].getOpcode()!=ACONST_NULL||!var(a[p+3],ASTORE,5)||!var(a[p+4],ALOAD,4)
                ||!call(a[p+5],INVOKEINTERFACE,"java/util/List","iterator","()Ljava/util/Iterator;")||!var(a[p+6],ASTORE,6)
                ||!var(a[p+7],ALOAD,6)||!call(a[p+8],INVOKEINTERFACE,"java/util/Iterator","hasNext","()Z")
                ||!(a[p+9] instanceof JumpInsnNode done)||done.getOpcode()!=IFEQ||Edits.next(done.label)!=a[p+22]
                ||!var(a[p+10],ALOAD,6)||!call(a[p+11],INVOKEINTERFACE,"java/util/Iterator","next","()Ljava/lang/Object;")
                ||!(a[p+12] instanceof TypeInsnNode cast)||cast.getOpcode()!=CHECKCAST||!cast.desc.equals(ITEM)
                ||!var(a[p+13],ASTORE,7)||!var(a[p+14],ALOAD,2)||!var(a[p+15],ALOAD,7)
                ||!call(a[p+16],INVOKEVIRTUAL,MOB,"hasLineOfSight","(L"+ENT+"Entity;)Z")
                ||!(a[p+17] instanceof JumpInsnNode fail)||fail.getOpcode()!=IFEQ||Edits.next(fail.label)!=a[p+21]
                ||!var(a[p+18],ALOAD,7)||!var(a[p+19],ASTORE,5)||!(a[p+20] instanceof JumpInsnNode success)
                ||success.getOpcode()!=GOTO||success.label!=done.label||!(a[p+21] instanceof JumpInsnNode again)
                ||again.getOpcode()!=GOTO||Edits.next(again.label)!=a[p+7]||!var(a[p+22],ALOAD,3))return false;
        ClassNode tpl=new ClassNode();
        try(var s=BrainPaths.class.getResourceAsStream("BrainPaths$Ranked.class")){
            if(s==null)return false;
            new ClassReader(s).accept(tpl,ClassReader.EXPAND_FRAMES|ClassReader.SKIP_DEBUG);
        }catch(IOException issue){throw new UncheckedIOException(issue);}
        int count=0;
        for(var helper:tpl.methods)if(helper.name.startsWith("pulseguard$rank")){
            helper.access=ACC_PRIVATE|ACC_STATIC|ACC_SYNTHETIC;
            helper.signature=null;
            for(var op:helper.instructions)if(op instanceof MethodInsnNode ref&&ref.owner.equals(tpl.name))ref.owner=c.name;
            new Analyzer<>(new BasicVerifier()).analyze(c.name,helper);
            c.methods.add(helper);count++;
        }
        if(count!=2)throw new IllegalStateException("missing rank helper");
        var b=new InsnList();
        b.add(new VarInsnNode(ALOAD,2));
        b.add(new InvokeDynamicInsnNode("test","(L"+MOB+";)Ljava/util/function/Predicate;",dy.bsm,
            Type.getMethodType("(Ljava/lang/Object;)Z"),
            new Handle(H_INVOKEVIRTUAL,MOB,"hasLineOfSight","(L"+ENT+"Entity;)Z",false),
            Type.getMethodType("(L"+ITEM+";)Z")));
        b.add(new MethodInsnNode(INVOKESTATIC,c.name,"pulseguard$rank",RANK_DESC,false));
        b.add(new TypeInsnNode(CHECKCAST,ITEM));b.add(new VarInsnNode(ASTORE,5));
        m.instructions.insertBefore(a[p],b);
        for(AbstractInsnNode op=a[p],next;op!=done.label;op=next){next=op.getNext();m.instructions.remove(op);}
        if(m.localVariables!=null)m.localVariables.clear();
        m.maxStack=Math.max(m.maxStack,3);
        return true;
    }
}
