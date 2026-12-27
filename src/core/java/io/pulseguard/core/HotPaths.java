package io.pulseguard.core;

import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;
import static io.pulseguard.core.Edits.*;

final class HotPaths {
    static final String DIR="net/minecraft/core/Direction", PLANE=DIR+"$Plane";
    static final Set<String> HASHES=Set.of("net/minecraft/network/chat/Style","net/minecraft/network/chat/TextColor",
            "net/minecraft/world/phys/Vec2","net/minecraft/world/level/levelgen/structure/BoundingBox",
            "net/minecraft/server/level/TicketType","net/minecraft/world/level/chunk/status/ChunkStep");
    private static final ConstantDynamic HORIZONTAL=new ConstantDynamic("HORIZONTAL","L"+PLANE+";",
            new Handle(H_INVOKESTATIC,"java/lang/invoke/ConstantBootstraps","enumConstant",
                    "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Enum;",false));
    private static final ConstantDynamic FACES=new ConstantDynamic("pulseguard$horizontal","[Ljava/lang/Object;",BOOT,
            new Handle(H_INVOKESTATIC,"com/google/common/collect/Iterables","toArray",
                    "(Ljava/lang/Iterable;Ljava/lang/Class;)[Ljava/lang/Object;",false),HORIZONTAL,Type.getObjectType(DIR));

    private static boolean call(AbstractInsnNode i,int opcode,String owner,String name,String desc){
        return i instanceof MethodInsnNode c && c.getOpcode()==opcode && c.owner.equals(owner)
                && c.name.equals(name) && c.desc.equals(desc);
    }
    // Preserve the order supplied by the current server, including break and continue semantics.
    static boolean plane(MethodNode m,FieldInsnNode start){
        if(start.getOpcode()!=GETSTATIC||!PLANE.equals(start.owner)||!"HORIZONTAL".equals(start.name)
                ||!start.desc.equals("L"+PLANE+";"))return false;
        var a=new AbstractInsnNode[8];
        for(int k=0;k<a.length;k++)if((a[k]=next(k==0?start:a[k-1]))==null)return false;
        if(!call(a[0],INVOKEVIRTUAL,PLANE,"iterator","()Ljava/util/Iterator;")
                ||!(a[1] instanceof VarInsnNode store)||store.getOpcode()!=ASTORE
                ||!variable(a[2],ALOAD,store.var)
                ||!call(a[3],INVOKEINTERFACE,"java/util/Iterator","hasNext","()Z")
                ||!(a[4] instanceof JumpInsnNode jump)||jump.getOpcode()!=IFEQ
                ||!variable(a[5],ALOAD,store.var)
                ||!call(a[6],INVOKEINTERFACE,"java/util/Iterator","next","()Ljava/lang/Object;")
                ||!(a[7] instanceof TypeInsnNode cast)||cast.getOpcode()!=CHECKCAST||!cast.desc.equals(DIR))return false;
        int slot=store.var;
        boolean live=false,ended=false;
        Map<FrameNode,Integer> frames=new IdentityHashMap<>();
        for(var i:m.instructions){
            if(i==store)live=true;
            if(i==jump.label){if(!live)return false;live=false;ended=true;}
            if(i instanceof VarInsnNode v&&v.var==slot&&i!=store&&i!=a[2]&&i!=a[5])return false;
            if(i instanceof IincInsnNode v&&v.var==slot)return false;
            if(i instanceof FrameNode f&&f.local!=null){
                for(int j=0,pos=0;j<f.local.size()&&pos<=slot;j++){
                    Object t=f.local.get(j);
                    if(pos==slot&&"java/util/Iterator".equals(t)){
                        if(!live&&!ended)return false;
                        frames.put(f,j);
                    }
                    pos+=(LONG.equals(t)||DOUBLE.equals(t))?2:1;
                }
            }
        }
        if(!ended||frames.isEmpty())return false;
        frames.forEach((f,j)->f.local.set(j,INTEGER));
        var code=m.instructions;
        code.set(start,new InsnNode(ICONST_0));
        code.remove(a[0]);
        store.setOpcode(ISTORE);
        code.set(a[2],new VarInsnNode(ILOAD,slot));
        code.insertBefore(a[3],new LdcInsnNode(FACES));
        code.set(a[3],new InsnNode(ARRAYLENGTH));
        jump.setOpcode(IF_ICMPGE);
        code.set(a[5],new LdcInsnNode(FACES));
        code.insertBefore(a[6],new VarInsnNode(ILOAD,slot));
        code.insertBefore(a[6],new InsnNode(AALOAD));
        code.set(a[6],new IincInsnNode(slot,1));
        m.maxStack+=2;
        return true;
    }

    private static int number(AbstractInsnNode i){
        if(i instanceof IntInsnNode n&&n.getOpcode()==BIPUSH)return n.operand;
        return i!=null&&i.getOpcode()>=ICONST_0&&i.getOpcode()<=ICONST_5?i.getOpcode()-ICONST_0:-1;
    }
    private static final Map<String,String> BOX=Map.of("I","java/lang/Integer","J","java/lang/Long","F","java/lang/Float");
    // Only accept an entire straight-line javac Objects.hash(field, ...) body.
    static boolean scalar(String owner,MethodNode m){
        if(!m.name.equals("hashCode")||!m.desc.equals("()I")||!HASHES.contains(owner)
                ||(m.access&ACC_STATIC)!=0||!m.tryCatchBlocks.isEmpty()
                ||m.visibleLocalVariableAnnotations!=null||m.invisibleLocalVariableAnnotations!=null)return false;
        var a=new ArrayList<AbstractInsnNode>();
        for(var i:m.instructions)if(i.getOpcode()>=0)a.add(i);
        if(a.size()<14)return false;
        int count=number(a.get(0));
        if(count<2||count>12||a.size()<4+5*count||
                !(a.get(1) instanceof TypeInsnNode t)||t.getOpcode()!=ANEWARRAY||!"java/lang/Object".equals(t.desc))return false;
        var read=new InsnList();
        var fold=new InsnList();
        int p=2,slot=1;
        fold.add(new InsnNode(ICONST_1));
        for(int k=0;k<count;k++){
            if(p+5>a.size()||a.get(p++).getOpcode()!=DUP||number(a.get(p++))!=k||!variable(a.get(p++),ALOAD,0)
                    ||!(a.get(p++) instanceof FieldInsnNode field)||field.getOpcode()!=GETFIELD||!field.owner.equals(owner))return false;
            Type type=Type.getType(field.desc);
            String box=BOX.get(field.desc);
            if(box!=null){
                if(!call(a.get(p++),INVOKESTATIC,box,"valueOf","("+field.desc+")L"+box+";"))return false;
            }else if(type.getSort()!=Type.OBJECT&&type.getSort()!=Type.ARRAY)return false;
            if(p>=a.size()||a.get(p++).getOpcode()!=AASTORE)return false;
            // Read every argument before the first user-defined hashCode, as Java evaluates the varargs.
            read.add(new VarInsnNode(ALOAD,0));
            read.add(field.clone(null));
            read.add(new VarInsnNode(type.getOpcode(ISTORE),slot));
            fold.add(new IntInsnNode(BIPUSH,31));
            fold.add(new InsnNode(IMUL));
            fold.add(new VarInsnNode(type.getOpcode(ILOAD),slot));
            fold.add(new MethodInsnNode(INVOKESTATIC,box==null?"java/util/Objects":box,"hashCode",
                    box==null?"(Ljava/lang/Object;)I":"("+field.desc+")I",false));
            fold.add(new InsnNode(IADD));
            slot+=type.getSize();
        }
        if(p+2!=a.size()||!call(a.get(p),INVOKESTATIC,"java/util/Objects","hash","([Ljava/lang/Object;)I")
                ||a.get(p+1).getOpcode()!=IRETURN)return false;
        read.add(fold);
        read.add(new InsnNode(IRETURN));
        m.instructions=read;
        m.maxStack=4;m.maxLocals=slot;
        if(m.localVariables!=null)m.localVariables.clear();
        return true;
    }

    static boolean simple(String name,MethodNode m,TypeInsnNode alloc){
        boolean match=switch(alloc.desc){
            case "io/papermc/paper/event/entity/EntityInsideBlockEvent" ->
                    name.startsWith("net/minecraft/world/level/block/") && m.name.equals("entityInside");
            case EVENT+"ExperienceOrbMergeEvent" -> name.endsWith("/ExperienceOrb") && m.name.equals("merge");
            case "org/bukkit/event/entity/SheepRegrowWoolEvent" -> name.endsWith("/Sheep") && m.name.equals("ate");
            case "io/papermc/paper/event/entity/EntityToggleSitEvent" ->
                    Set.of("sit","setSitting","standUpInstantly","setInSittingPose").contains(m.name);
            default -> false;
        };
        if(!match)return false;
        for(var i=alloc.getPrevious();i!=null;i=i.getPrevious())if(i.getOpcode()>=0)return false;
        boolean init=false;
        for(var i=next(alloc);i!=null;i=next(i)){
            if(init){
                if(!call(i,INVOKEVIRTUAL,alloc.desc,"callEvent","()Z")||!(next(i) instanceof JumpInsnNode j)
                        ||j.getOpcode()!=IFNE)return false;
                var ret=next(j);
                return ret!=null&&ret.getOpcode()==RETURN&&next(ret)!=null&&next(ret)==next(j.label);
            }
            switch(i.getOpcode()){
                case DUP,ALOAD,ILOAD,CHECKCAST,ICONST_0,ICONST_1 -> {}
                case INVOKEVIRTUAL -> {
                    var c=(MethodInsnNode)i;
                    if(!c.name.equals("getBukkitEntity")||!c.desc.startsWith("()Lorg/bukkit/craftbukkit/entity/"))return false;
                }
                case INVOKESTATIC -> {
                    var c=(MethodInsnNode)i;
                    if(!c.owner.equals("org/bukkit/craftbukkit/block/CraftBlock")||!c.name.equals("at"))return false;
                }
                case INVOKESPECIAL -> {
                    var c=(MethodInsnNode)i;
                    if(!c.owner.equals(alloc.desc)||!c.name.equals("<init>"))return false;
                    init=true;
                }
                default -> {return false;}
            }
        }
        return false;
    }
}
