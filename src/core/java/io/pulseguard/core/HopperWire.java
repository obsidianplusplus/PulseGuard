package io.pulseguard.core;

import java.util.*;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import static org.objectweb.asm.Opcodes.*;

/** Local data-flow improvements. No inventory or world state survives a method call. */
final class HopperWire {
    static final String WORLD="net/minecraft/world/", LEVEL=WORLD+"level/", BLOCK=LEVEL+"block/",
            BE=BLOCK+"entity/", HOPPER=BE+"HopperBlockEntity", STACK=WORLD+"item/ItemStack",
            CONTAINER=WORLD+"Container", EVALUATOR=LEVEL+"redstone/RedstoneWireEvaluator",
            STATE=BLOCK+"state/BlockState", POS="net/minecraft/core/BlockPos",
            RANDOM=BE+"RandomizableContainerBlockEntity", PROBE="pulseguard$receiverEmpty",
            PROBE_DESC="(L"+CONTAINER+";)Z";
    private static final Set<String> WIRES=Set.of(BLOCK+"RedStoneWireBlock",BLOCK+"RedstoneWireBlock");
    static boolean scope(String n){return HOPPER.equals(n)||EVALUATOR.equals(n)||WIRES.contains(n);}
    private static List<AbstractInsnNode> operations(MethodNode m){
        List<AbstractInsnNode> result=new ArrayList<>();
        for(var i:m.instructions)if(i.getOpcode()>=0)result.add(i);
        return result;
    }
    private static boolean var(AbstractInsnNode i,int code,int v){
        return i instanceof VarInsnNode x&&x.getOpcode()==code&&x.var==v;
    }
    private static boolean call(AbstractInsnNode i,int code,String owner,String name,String descriptor){
        return i instanceof MethodInsnNode x&&x.getOpcode()==code&&owner.equals(x.owner)
                &&name.equals(x.name)&&descriptor.equals(x.desc);
    }
    private static void verify(String owner,MethodNode m) throws AnalyzerException{
        new Analyzer<>(new BasicVerifier()).analyze(owner,m);
    }
    static void rewrite(ClassNode node,List<String> sites)throws AnalyzerException{
        String n=node.name;
        if(!scope(n))return;
        for(var m:node.methods)if(m.name.equals(PROBE))return;
        boolean addHelper=false;
        for(var m:node.methods){
            if(!m.tryCatchBlocks.isEmpty())continue;
            String kind=null;
            if(n.equals(HOPPER)){
                if(m.name.equals("getFullState")&&m.desc.equals("(L"+HOPPER+";)I")&&mixed(m))
                    kind="mixedSlots";
                if(m.name.equals("tryMoveInItem")&&m.desc.equals("(L"+CONTAINER+";L"+CONTAINER+
                        ";L"+STACK+";ILnet/minecraft/core/Direction;)L"+STACK+";")&&receiver(m)){
                    kind="receiverScan";addHelper=true;
                }
            }else if(n.equals(EVALUATOR)&&m.name.equals("getIncomingWireSignal")
                    &&m.desc.equals("(L"+LEVEL+"Level;L"+POS+";)I")&&conductor(m))kind="conductorDecision";
            else if(WIRES.contains(n)&&m.name.equals("getConnectionState")
                    &&m.desc.equals("(L"+LEVEL+"BlockGetter;L"+STATE+";L"+POS+";)L"+STATE+";")
                    &&connections(n,m))kind="isolatedDot";
            if(kind!=null){
                verify(n,m);
                sites.add((n.equals(HOPPER)?"hopper ":"wire ")+m.name+" "+kind);
            }
        }
        if(addHelper){
            MethodNode helper=probe();
            verify(n,helper);
            node.methods.add(helper);
        }
    }
    // Paper tracks empty in slot 2, full in 3. Once both are false, jump directly
    // to the existing !full -> HAS_ITEMS return. Loot unpacking precedes the loop.
    static boolean mixed(MethodNode m){
        var a=operations(m);
        if((m.access&ACC_STATIC)==0||a.size()<34||!var(a.get(7),ISTORE,2)
                ||!var(a.get(9),ISTORE,3)||a.get(6).getOpcode()!=ICONST_1||a.get(8).getOpcode()!=ICONST_1)return false;
        for(int i=0;i+10<a.size();i++){
            if(!call(a.get(i),INVOKEVIRTUAL,STACK,"isEmpty","()Z")
                    ||!(a.get(i+1) instanceof JumpInsnNode check)||check.getOpcode()!=IFEQ
                    ||a.get(i+2).getOpcode()!=ICONST_0||!var(a.get(i+3),ISTORE,3)
                    ||a.get(i+4).getOpcode()!=GOTO||Edits.next(check.label)!=a.get(i+5)
                    ||!var(a.get(i+5),ILOAD,3)||a.get(i+6).getOpcode()!=IFNE
                    ||a.get(i+7).getOpcode()!=ICONST_1||a.get(i+8).getOpcode()!=IRETURN
                    ||a.get(i+9).getOpcode()!=ICONST_0||!var(a.get(i+10),ISTORE,2))continue;
            var extra=new InsnList();
            extra.add(new VarInsnNode(ILOAD,2));
            extra.add(new JumpInsnNode(IFEQ,check.label));
            m.instructions.insert(a.get(i+3),extra);
            return true;
        }
        return false;
    }
    // wasEmpty is only consumed when the receiving inventory is a hopper.
    // Never elide arbitrary Container calls or a potential loot-table unpack.
    static boolean receiver(MethodNode m){
        if((m.access&ACC_STATIC)==0)return false;
        var a=operations(m);int at=-1,use=-1;
        for(int i=0;i<a.size();i++){
            if(call(a.get(i),INVOKEINTERFACE,CONTAINER,"isEmpty","()Z")){
                if(at!=-1)return false;
                at=i;
            }
            if(a.get(i) instanceof VarInsnNode v&&v.var==7&&v.getOpcode()==ILOAD){
                if(use!=-1)return false;
                use=i;
            }
        }
        if(at<1||at+1>=a.size()||!var(a.get(at-1),ALOAD,1)||!var(a.get(at+1),ISTORE,7)
                ||use<=at+1||use+4>=a.size()||!(a.get(use+1) instanceof JumpInsnNode b)
                ||b.getOpcode()!=IFEQ||!var(a.get(use+2),ALOAD,1)
                ||!(a.get(use+3) instanceof TypeInsnNode t)||t.getOpcode()!=INSTANCEOF||!t.desc.equals(HOPPER)
                ||!(a.get(use+4) instanceof JumpInsnNode h)||h.getOpcode()!=IFEQ||b.label!=h.label)return false;
        for(int i=at+2;i<use;i++)if(a.get(i) instanceof VarInsnNode x&&(x.var==7||
                x.var==1&&x.getOpcode()!=ALOAD))return false;
        m.instructions.set(a.get(at),new MethodInsnNode(INVOKESTATIC,HOPPER,PROBE,PROBE_DESC,false));
        return true;
    }
    static MethodNode probe(){
        var m=new MethodNode(ACC_PRIVATE|ACC_STATIC|ACC_SYNTHETIC,PROBE,PROBE_DESC,null,null);
        var c=m.instructions;
        var stock=new LabelNode();var fallback=new LabelNode();
        c.add(new VarInsnNode(ALOAD,0));
        c.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/Object","getClass","()Ljava/lang/Class;",false));
        c.add(new VarInsnNode(ASTORE,1));
        for(String name:List.of("Chest","Barrel","TrappedChest","ShulkerBox","Dispenser","Dropper")){
            c.add(new VarInsnNode(ALOAD,1));
            c.add(new LdcInsnNode(Type.getObjectType(BE+name+"BlockEntity")));
            c.add(new JumpInsnNode(IF_ACMPEQ,stock));
        }
        c.add(new JumpInsnNode(GOTO,fallback));
        c.add(stock);
        c.add(new FrameNode(F_NEW,2,new Object[]{CONTAINER,"java/lang/Class"},0,null));
        c.add(new VarInsnNode(ALOAD,0));
        c.add(new TypeInsnNode(CHECKCAST,RANDOM));
        c.add(new MethodInsnNode(INVOKEVIRTUAL,RANDOM,"getLootTable","()Lnet/minecraft/resources/ResourceKey;",false));
        c.add(new JumpInsnNode(IFNONNULL,fallback));
        c.add(new InsnNode(ICONST_0));c.add(new InsnNode(IRETURN));
        c.add(fallback);
        c.add(new FrameNode(F_NEW,2,new Object[]{CONTAINER,"java/lang/Class"},0,null));
        c.add(new VarInsnNode(ALOAD,0));
        c.add(new MethodInsnNode(INVOKEINTERFACE,CONTAINER,"isEmpty","()Z",true));
        c.add(new InsnNode(IRETURN));
        m.maxStack=2;m.maxLocals=2;
        return m;
    }

    // First conductor test already partitions the two branches. The repeated
    // test after a blocked upper route never permits a lower lookup on conductors.
    static boolean conductor(MethodNode m){
        var a=operations(m);
        var calls=new ArrayList<Integer>();
        for(int i=0;i<a.size();i++)if(call(a.get(i),INVOKEVIRTUAL,STATE,"isRedstoneConductor",
                "(L"+LEVEL+"BlockGetter;L"+POS+";)Z"))calls.add(i);
        if(calls.size()!=3)return false;
        int x=calls.get(0),y=calls.get(1),z=calls.get(2);
        if(x<6||y<x+6||z<y+6||z+3>=a.size()
                ||!var(a.get(x-6),ALOAD,2)||!call(a.get(x-5),INVOKEVIRTUAL,POS,"above","()L"+POS+";")
                ||!var(a.get(x-4),ASTORE,8)||!var(a.get(x-3),ALOAD,7)||!var(a.get(x-2),ALOAD,1)
                ||!var(a.get(x-1),ALOAD,6)||!(a.get(x+1) instanceof JumpInsnNode non)
                ||non.getOpcode()!=IFEQ||!var(a.get(x+2),ALOAD,1)||!var(a.get(x+3),ALOAD,8)
                ||!var(a.get(y-1),ALOAD,8)||!(a.get(y+1) instanceof JumpInsnNode blocked)
                ||blocked.getOpcode()!=IFNE||non.label!=blocked.label||Edits.next(non.label)!=a.get(z-3)
                ||!var(a.get(z-3),ALOAD,7)||!var(a.get(z-2),ALOAD,1)||!var(a.get(z-1),ALOAD,6)
                ||!(a.get(z+1) instanceof JumpInsnNode skip)||skip.getOpcode()!=IFNE
                ||!var(a.get(z+2),ALOAD,6)||!call(a.get(z+3),INVOKEVIRTUAL,POS,"below","()L"+POS+";"))return false;
        var c=m.instructions;
        var above=new InsnList();
        for(int i=x-6;i<=x-4;i++)above.add(a.get(i).clone(null));
        c.insert(non,above);
        c.set(a.get(x-6),new InsnNode(ACONST_NULL));
        c.remove(a.get(x-5));
        blocked.label=skip.label;
        for(int i=z-3;i<=z+1;i++)c.remove(a.get(i));
        return true;
    }
    // Delay testing the original shape until the computed shape has no sides.
    // The four side reads are already needed to derive both axis masks.
    static boolean connections(String owner,MethodNode m){
        var a=operations(m);
        if(a.size()<67||!var(a.get(0),ALOAD,2)||!call(a.get(1),INVOKESTATIC,owner,"isDot","(L"+STATE+";)Z")
                ||!var(a.get(2),ISTORE,4)||!var(a.get(16),ASTORE,2)||!var(a.get(17),ILOAD,4)
                ||!(a.get(18) instanceof JumpInsnNode n)||n.getOpcode()!=IFEQ||!var(a.get(19),ALOAD,2)
                ||!call(a.get(20),INVOKESTATIC,owner,"isDot","(L"+STATE+";)Z")
                ||!(a.get(21) instanceof JumpInsnNode dot)||dot.getOpcode()!=IFEQ||dot.label!=n.label
                ||!var(a.get(22),ALOAD,2)||a.get(23).getOpcode()!=ARETURN||Edits.next(n.label)!=a.get(24))return false;
        for(int k=0;k<4;k++){
            int base=24+k*6;
            if(!var(a.get(base),ALOAD,2)||!(a.get(base+1) instanceof FieldInsnNode f)
                    ||!f.name.equals(List.of("NORTH","SOUTH","EAST","WEST").get(k))
                    ||!call(a.get(base+4),INVOKEVIRTUAL,BLOCK+"state/properties/RedstoneSide","isConnected","()Z")
                    ||!var(a.get(base+5),ISTORE,5+k))return false;
        }
        for(int b:new int[]{48,56}){
            int k=b==48?5:7;
            if(!var(a.get(b),ILOAD,k)||a.get(b+1).getOpcode()!=IFNE||!var(a.get(b+2),ILOAD,k+1)
                    ||a.get(b+3).getOpcode()!=IFNE||a.get(b+4).getOpcode()!=ICONST_1
                    ||a.get(b+5).getOpcode()!=GOTO||a.get(b+6).getOpcode()!=ICONST_0
                    ||!var(a.get(b+7),ISTORE,k==5?9:10))return false;
        }
        for(int i=24;i<a.size();i++)if(a.get(i) instanceof VarInsnNode v&&v.var==4)return false;
        for(var i:m.instructions)if(i instanceof FrameNode f&&f.local.size()>4&&!INTEGER.equals(f.local.get(4)))return false;
        var c=m.instructions;
        c.remove(a.get(1));c.set(a.get(2),new VarInsnNode(ASTORE,4));
        for(int i=17;i<=23;i++)c.remove(a.get(i));
        if(m.localVariables!=null)m.localVariables.removeIf(v->v.index==4);
        for(var i:c)if(i instanceof FrameNode f&&f.local.size()>4)f.local.set(4,STATE);
        var test=new InsnList();var join=new LabelNode();
        test.add(new VarInsnNode(ILOAD,9));test.add(new JumpInsnNode(IFEQ,join));
        test.add(new VarInsnNode(ILOAD,10));test.add(new JumpInsnNode(IFEQ,join));
        test.add(new VarInsnNode(ALOAD,4));test.add(a.get(20).clone(null));
        test.add(new JumpInsnNode(IFEQ,join));
        test.add(new VarInsnNode(ALOAD,2));test.add(new InsnNode(ARETURN));
        test.add(join);
        test.add(new FrameNode(F_NEW,11,new Object[]{owner,LEVEL+"BlockGetter",STATE,POS,STATE,INTEGER,
                INTEGER,INTEGER,INTEGER,INTEGER,INTEGER},0,null));
        c.insert(a.get(63),test);
        return true;
    }
}
