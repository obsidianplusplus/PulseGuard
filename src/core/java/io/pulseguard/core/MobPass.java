package io.pulseguard.core;

import java.io.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;

import static org.objectweb.asm.Opcodes.*;

/** Reviewed mob, pathfinding, voxel and inventory methods. Never links against game classes. */
final class MobPass {
    private static final String MC="net/minecraft/", W=MC+"world/", PF=W+"level/pathfinder/",
            AI=W+"entity/ai/", PH=W+"phys/", SH=PH+"shapes/", DIRECTION=MC+"core/Direction",
            SENSE=AI+"sensing/Sensing", NEAREST=AI+"sensing/NearestLivingEntitySensor",
            ATTR=AI+"attributes/AttributeInstance", FIND=PF+"PathFinder", HEAP=PF+"BinaryHeap",
            WALK=PF+"WalkNodeEvaluator", TYPE=PF+"PathType", VEC=PH+"Vec3", BOX=PH+"AABB",
            GRID=SH+"DiscreteVoxelShape", PACKED=SH+"BitSetDiscreteVoxelShape",
            HOP=W+"level/block/entity/HopperBlockEntity", DROP=W+"entity/item/ItemEntity",
            STACK=W+"item/ItemStack", FAST="it/unimi/dsi/fastutil/", PREFIX="pulseguard$mob$";
    private static final Set<String> TARGETS=Set.of(SENSE,NEAREST,ATTR,FIND,HEAP,WALK,VEC,GRID,PACKED,HOP,DROP);
    private static final String MODEL="io/pulseguard/core/MobCode";
    private static final Map<String,String> TYPES=Map.ofEntries(
            Map.entry("Vector",VEC),Map.entry("Box",BOX),Map.entry("Hopper",HOP),
            Map.entry("Grid",GRID),Map.entry("Packed",PACKED),Map.entry("Axis",DIRECTION+"$Axis"),
            Map.entry("Direction",DIRECTION),Map.entry("Container",W+"Container"),
            Map.entry("Sided",W+"WorldlyContainer"),Map.entry("Stack",STACK));
    static boolean scope(String n){return TARGETS.contains(n);}

    static void rewrite(ClassNode c,List<String> sites)throws AnalyzerException{
        if(!scope(c.name)||c.methods.stream().anyMatch(m->m.name.startsWith(PREFIX)))return;
        for(MethodNode m:List.copyOf(c.methods)){
            if(!m.tryCatchBlocks.isEmpty())continue;
            String site=null;
            var ops=ops(m);
            if(c.name.equals(SENSE)&&m.name.equals("<init>")&&smallSight(m,ops))site="M01.sightCapacity";
            if(c.name.equals(NEAREST)&&m.name.equals("doTick")&&sortKeys(c,m,ops))site="M02.stableRanking";
            if(c.name.equals(ATTR)&&m.name.equals("calculateValue")&&baseOnly(c,m,ops))site="M03.unmodified";
            if(c.name.equals(FIND)&&m.name.equals("findPath")&&ordering(c,m,ops))site="M04.pathOrdering";
            if(c.name.equals(HEAP)&&m.name.equals("clear")&&release(c,m,ops))site="M05.releaseHeap";
            if(c.name.equals(WALK)&&m.name.equals("checkNeighbourBlocks")&&hazard(c,m,ops))site="M06.hazardTable";
            if(c.name.equals(WALK)&&m.name.equals("hasCollisions")&&callback(c,m,ops))site="M07.collisionFunction";
            if(c.name.equals(PACKED)&&m.name.equals("withFilledBounds")&&ranges(c,m,ops))site="M08.voxelRanges";
            if(c.name.equals(GRID)&&(m.name.equals("firstFull")||m.name.equals("lastFull"))&&column(c,m))
                site="M09.columnBits";
            if(c.name.equals(VEC)&&m.name.equals("projectedOn")&&project(c,m,ops))site="M10.scalarProjection";
            if(c.name.equals(HOP)&&m.name.equals("isFullContainer")&&slots(m,ops))site="M11.linearSlots";
            if(c.name.equals(HOP)&&m.name.equals("entityInside")&&intake(c,m,ops))site="M12.intakeOverlap";
            if(c.name.equals(DROP)&&m.name.equals("areMergable")&&merge(m,ops))site="M13.itemPrefilter";
            if(site!=null){
                verify(c,m);
                sites.add("mob "+m.name+" "+site);
            }
        }
    }

    private static AbstractInsnNode[] ops(MethodNode m){
        return Arrays.stream(m.instructions.toArray()).filter(i->i.getOpcode()>=0).toArray(AbstractInsnNode[]::new);
    }
    private static boolean calls(AbstractInsnNode i,String owner,String method){
        return i instanceof MethodInsnNode a&&a.owner.equals(owner)&&a.name.equals(method);
    }
    private static boolean field(AbstractInsnNode i,int op,String owner,String name,String desc){
        return i instanceof FieldInsnNode f&&f.getOpcode()==op&&f.owner.equals(owner)&&f.name.equals(name)&&f.desc.equals(desc);
    }
    private static void verify(ClassNode c,MethodNode m)throws AnalyzerException{
        new Analyzer<>(new BasicVerifier()).analyze(c.name,m);
    }
    private static void add(ClassNode c,MethodNode m)throws AnalyzerException{
        verify(c,m);c.methods.add(m);
    }
    private static FrameNode frame(Object... locals){return new FrameNode(F_NEW,locals.length,locals,0,new Object[0]);}

    // Translate compiled helper instructions (including stack-map frames) before insertion.
    private static String map(String desc){
        if(!desc.contains(MODEL))return desc;
        for(var e:TYPES.entrySet())desc=desc.replace(MODEL+"$"+e.getKey(),e.getValue());
        if(desc.contains(MODEL))throw new IllegalStateException("Unmapped helper type");
        return desc;
    }
    private static void remapFrame(List<Object> entries){
        if(entries!=null)entries.replaceAll(o->o instanceof String s?map(s):o);
    }
    private static MethodNode code(String name){
        var model=new ClassNode();
        try(var in=MobPass.class.getResourceAsStream("MobCode.class")){
            if(in==null)throw new IllegalStateException("Missing mob helpers");
            new ClassReader(in).accept(model,ClassReader.EXPAND_FRAMES|ClassReader.SKIP_DEBUG);
        }catch(IOException e){throw new UncheckedIOException(e);}
        var m=model.methods.stream().filter(a->a.name.equals(name)).findFirst().orElseThrow();
        m.access=ACC_PRIVATE|ACC_STATIC|ACC_SYNTHETIC;
        m.name=PREFIX+name;m.desc=map(m.desc);m.signature=null;
        for(var i:m.instructions){
            if(i instanceof MethodInsnNode v){v.owner=map(v.owner);v.desc=map(v.desc);}
            else if(i instanceof FrameNode f){remapFrame(f.local);remapFrame(f.stack);}
            else if(i instanceof TypeInsnNode t)t.desc=map(t.desc);
            else if(i instanceof FieldInsnNode f){f.owner=map(f.owner);f.desc=map(f.desc);}
            else if(i instanceof LdcInsnNode v && v.cst instanceof Type type)v.cst=Type.getType(map(type.getDescriptor()));
            else if(i instanceof InvokeDynamicInsnNode)throw new IllegalStateException("Unexpected dynamic linkage");
        }
        return m;
    }
    private static MethodInsnNode helper(ClassNode c,String name)throws AnalyzerException{
        String key=PREFIX+name;
        var m=c.methods.stream().filter(a->a.name.equals(key)).findFirst().orElse(null);
        if(m==null){m=code(name);add(c,m);}
        return new MethodInsnNode(INVOKESTATIC,c.name,key,m.desc,false);
    }

    private static boolean smallSight(MethodNode m,AbstractInsnNode[] a){
        String set=FAST+"ints/IntOpenHashSet";
        if(a.length!=16 || !field(a[6],PUTFIELD,SENSE,"seen","L"+FAST+"ints/IntSet;") ||
                !field(a[11],PUTFIELD,SENSE,"unseen","L"+FAST+"ints/IntSet;"))return false;
        for(int i:new int[]{5,10})if(!calls(a[i],set,"<init>")||!((MethodInsnNode)a[i]).desc.equals("()V"))return false;
        for(int i:new int[]{5,10}){
            m.instructions.insertBefore(a[i],new InsnNode(ICONST_2));
            ((MethodInsnNode)a[i]).desc="(I)V";
        }
        m.maxStack++;return true;
    }
    private static boolean sortKeys(ClassNode c,MethodNode m,AbstractInsnNode[] a)throws AnalyzerException{
        for(int i=1;i<a.length;i++)if(calls(a[i-1],"java/util/Comparator","comparingDouble")&&calls(a[i],"java/util/List","sort")
                &&a[i-1].getNext()==a[i]){
            m.instructions.remove(a[i-1]);m.instructions.set(a[i],helper(c,"rank"));return true;
        }
        return false;
    }

    // Clone just the original sanitation tail. The original call order for base value and holder stays intact.
    private static boolean baseOnly(ClassNode c,MethodNode m,AbstractInsnNode[] a){
        if(!m.desc.equals("()D")||a.length<40||!calls(a[1],ATTR,"getBaseValue")||
                !(a[2] instanceof VarInsnNode v&&v.getOpcode()==DSTORE&&v.var==1)||
                c.fields.stream().noneMatch(f->f.name.equals("modifiersByOperation")&&f.desc.equals("Ljava/util/Map;")))return false;
        int k=a.length-7;
        if(!field(a[k+1],GETFIELD,ATTR,"attribute","L"+MC+"core/Holder;")||!calls(a[k+5],AI+"attributes/Attribute","sanitizeValue")
                ||a[k+4].getOpcode()!=DLOAD||a[k+6].getOpcode()!=DRETURN)return false;
        var b=new InsnList();LabelNode original=new LabelNode();
        b.add(new VarInsnNode(ALOAD,0));b.add(new FieldInsnNode(GETFIELD,ATTR,"modifiersByOperation","Ljava/util/Map;"));
        b.add(new MethodInsnNode(INVOKEINTERFACE,"java/util/Map","isEmpty","()Z",true));
        b.add(new JumpInsnNode(IFEQ,original));
        for(int i=k;i<a.length;i++)b.add(i==k+4?new VarInsnNode(DLOAD,1):a[i].clone(Map.of()));
        b.add(original);b.add(frame(ATTR,DOUBLE));
        m.instructions.insert(a[2],b);return true;
    }

    // No bound receiver on either ranking pipeline. Resolve each lazily at its first execution.
    private static boolean ordering(ClassNode c,MethodNode m,AbstractInsnNode[] a)throws AnalyzerException{
        int simple=-1,combined=-1;
        for(int i=1;i<a.length;i++){
            if(calls(a[i],"java/util/Comparator","comparingInt"))simple=i-1;
            if(calls(a[i],"java/util/Comparator","thenComparingInt"))combined=i-3;
        }
        if(simple<0||combined<0||!calls(a[combined+1],"java/util/Comparator","comparingDouble"))return false;
        for(int p:new int[]{simple,combined,combined+2})
            if(!(a[p] instanceof InvokeDynamicInsnNode d&&d.desc.startsWith("()Ljava/util/function/")))return false;
        for(int p:new int[]{simple,combined}){
            int count=p==simple?2:4;
            String key=PREFIX+(p==simple?"byLength":"byDistance");
            String result="Ljava/util/Comparator;";
            var create=new MethodNode(ACC_STATIC|ACC_PRIVATE|ACC_SYNTHETIC,key,"()"+result,null,null);
            for(int j=0;j<count;j++)create.instructions.add(a[p+j].clone(Map.of()));
            create.instructions.add(new InsnNode(ARETURN));create.maxStack=2;
            add(c,create);
            var handle=new Handle(H_INVOKESTATIC,c.name,key,create.desc,false);
            m.instructions.set(a[p],new LdcInsnNode(new ConstantDynamic(key,result,Edits.BOOT,handle)));
            for(int j=1;j<count;j++)m.instructions.remove(a[p+j]);
        }
        return true;
    }

    private static boolean release(ClassNode c,MethodNode m,AbstractInsnNode[] a)throws AnalyzerException{
        if(a.length!=4 || !field(a[2],PUTFIELD,HEAP,"size","I")||
                c.fields.stream().noneMatch(f->f.name.equals("heap")&&f.desc.equals("[L"+PF+"Node;")))return false;
        var b=new InsnList();
        b.add(new VarInsnNode(ALOAD,0));b.add(new FieldInsnNode(GETFIELD,HEAP,"heap","[L"+PF+"Node;"));
        b.add(new VarInsnNode(ALOAD,0));b.add(new FieldInsnNode(GETFIELD,HEAP,"size","I"));
        b.add(helper(c,"release"));m.instructions.insert(b);return true;
    }

    // Preserve the 24 original neighborhood reads, in the original order. Only replace the
    // immutable classification chain. Older versions use different field names for fire.
    private static boolean hazard(ClassNode c,MethodNode m,AbstractInsnNode[] a)throws AnalyzerException{
        if(a.length!=62||!calls(a[29],PF+"PathfindingContext","getPathTypeFromState")
                ||!(a[30] instanceof VarInsnNode v&&v.getOpcode()==ASTORE&&v.var==8)
                ||!(a[18] instanceof JumpInsnNode skip&&skip.getOpcode()==IFEQ)
                ||!(a[51] instanceof JumpInsnNode end&&end.label==skip.label)
                ||a[53].getOpcode()!=ARETURN||a[54].getOpcode()!=IINC)return false;
        String array="[L"+TYPE+";";
        for(int n:new int[]{32,34,37,40,42,45,47,50,52})
            if(!(a[n] instanceof FieldInsnNode f&&field(f,GETSTATIC,TYPE,f.name,"L"+TYPE+";")))return false;
        var build=new MethodNode(ACC_STATIC|ACC_PRIVATE|ACC_SYNTHETIC,PREFIX+"hazards","()"+array,null,null);
        var t=build.instructions;
        t.add(new MethodInsnNode(INVOKESTATIC,TYPE,"values","()"+array,false));
        t.add(new InsnNode(ARRAYLENGTH));t.add(new TypeInsnNode(ANEWARRAY,TYPE));
        for(int[] pair:new int[][]{{32,34},{37,42},{40,42},{45,47},{50,52}}){
            t.add(new InsnNode(DUP));t.add(a[pair[0]].clone(Map.of()));
            t.add(new MethodInsnNode(INVOKEVIRTUAL,TYPE,"ordinal","()I",false));
            t.add(a[pair[1]].clone(Map.of()));t.add(new InsnNode(AASTORE));
        }
        t.add(new InsnNode(ARETURN));build.maxStack=4;add(c,build);
        var b=new InsnList();
        b.add(new VarInsnNode(ALOAD,8));b.add(new JumpInsnNode(IFNULL,skip.label));
        b.add(new LdcInsnNode(new ConstantDynamic(build.name,array,Edits.BOOT,
                new Handle(H_INVOKESTATIC,c.name,build.name,build.desc,false))));
        b.add(new VarInsnNode(ALOAD,8));b.add(new MethodInsnNode(INVOKEVIRTUAL,TYPE,"ordinal","()I",false));
        b.add(new InsnNode(AALOAD));b.add(new VarInsnNode(ASTORE,8));
        b.add(new VarInsnNode(ALOAD,8));b.add(new JumpInsnNode(IFNULL,skip.label));
        b.add(new VarInsnNode(ALOAD,8));b.add(new InsnNode(ARETURN));
        m.instructions.insertBefore(a[31],b);m.localVariables=null;
        for(AbstractInsnNode p=a[31],next;p!=null;p=next){
            next=p.getNext();m.instructions.remove(p);
            if(p==a[53])break;
        }
        return true;
    }

    // Fastutil computes on a miss using the actual lookup key. Capture the evaluator
    // once and take the AABB from that parameter, rather than capturing each candidate.
    private static boolean callback(ClassNode c,MethodNode m,AbstractInsnNode[] a)throws AnalyzerException{
        String function="L"+FAST+"objects/Object2BooleanFunction;";
        if(a.length!=8||!calls(a[6],FAST+"objects/Object2BooleanMap","computeIfAbsent")
                ||!(a[5] instanceof InvokeDynamicInsnNode d&&d.desc.equals("(L"+WALK+";L"+BOX+";)"+function))
                ||d.bsmArgs.length!=3||!(d.bsmArgs[1] instanceof Handle old&&old.getOwner().equals(WALK)
                        &&old.getDesc().equals("(L"+BOX+";Ljava/lang/Object;)Z")))return false;
        var init=c.methods.stream().filter(it->it.name.equals("<init>")&&it.desc.equals("()V")).findFirst().orElse(null);
        var original=c.methods.stream().filter(it->it.name.equals(old.getName())&&it.desc.equals(old.getDesc())).findFirst().orElse(null);
        if(init==null||original==null||Arrays.stream(ops(original)).anyMatch(i->i instanceof VarInsnNode v&&v.var==2))return false;
        var ctor=ops(init);
        if(ctor[ctor.length-1].getOpcode()!=RETURN||Arrays.stream(ctor).filter(i->i.getOpcode()==RETURN).count()!=1)return false;
        var bridge=new MethodNode(ACC_PRIVATE|ACC_SYNTHETIC,PREFIX+"collide","(Ljava/lang/Object;)Z",null,null);
        bridge.instructions.add(new VarInsnNode(ALOAD,0));bridge.instructions.add(new VarInsnNode(ALOAD,1));
        bridge.instructions.add(new TypeInsnNode(CHECKCAST,BOX));bridge.instructions.add(new VarInsnNode(ALOAD,1));
        bridge.instructions.add(new MethodInsnNode(INVOKEVIRTUAL,WALK,old.getName(),old.getDesc(),false));
        bridge.instructions.add(new InsnNode(IRETURN));bridge.maxStack=3;bridge.maxLocals=2;add(c,bridge);
        String key=PREFIX+"collision";
        c.fields.add(new FieldNode(ACC_PRIVATE|ACC_FINAL|ACC_SYNTHETIC,key,function,null,null));
        var args=d.bsmArgs.clone();
        args[1]=new Handle(H_INVOKEVIRTUAL,WALK,bridge.name,bridge.desc,false);
        var b=new InsnList();b.add(new VarInsnNode(ALOAD,0));b.add(new VarInsnNode(ALOAD,0));
        b.add(new InvokeDynamicInsnNode(d.name,"(L"+WALK+";)"+function,d.bsm,args));
        b.add(new FieldInsnNode(PUTFIELD,WALK,key,function));init.maxStack=Math.max(2,init.maxStack);
        init.instructions.insertBefore(ctor[ctor.length-1],b);verify(c,init);
        m.instructions.remove(a[4]);m.instructions.set(a[5],new FieldInsnNode(GETFIELD,WALK,key,function));return true;
    }

    private static boolean ranges(ClassNode c,MethodNode m,AbstractInsnNode[] a)throws AnalyzerException{
        if(a.length!=54||!m.desc.equals("(IIIIIIIII)L"+PACKED+";")
                ||!field(a[24],PUTFIELD,PACKED,"zMax","I")||!calls(a[45],PACKED,"fillUpdateBounds"))return false;
        var b=new InsnList();var fallback=new LabelNode();
        b.add(new VarInsnNode(ALOAD,9));b.add(new FieldInsnNode(GETFIELD,PACKED,"storage","Ljava/util/BitSet;"));
        for(int i=0;i<9;i++)b.add(new VarInsnNode(ILOAD,i));
        b.add(helper(c,"fill"));b.add(new JumpInsnNode(IFEQ,fallback));
        b.add(new VarInsnNode(ALOAD,9));b.add(new InsnNode(ARETURN));
        b.add(fallback);b.add(frame(INTEGER,INTEGER,INTEGER,INTEGER,INTEGER,INTEGER,INTEGER,INTEGER,INTEGER,PACKED));
        m.instructions.insert(a[24],b);m.maxStack=Math.max(10,m.maxStack);return true;
    }

    private static boolean column(ClassNode c,MethodNode m)throws AnalyzerException{
        if(!m.desc.equals("(L"+DIRECTION+"$Axis;II)I")||(m.access&(ACC_STATIC|ACC_ABSTRACT))!=0)return false;
        var b=new InsnList();var fallback=new LabelNode();
        b.add(new VarInsnNode(ALOAD,0));b.add(new VarInsnNode(ALOAD,1));
        b.add(new VarInsnNode(ILOAD,2));b.add(new VarInsnNode(ILOAD,3));
        b.add(new InsnNode(m.name.equals("lastFull")?ICONST_1:ICONST_0));
        b.add(helper(c,"column"));b.add(new InsnNode(DUP));b.add(new JumpInsnNode(IFLT,fallback));
        b.add(new InsnNode(IRETURN));b.add(fallback);
        b.add(new FrameNode(F_NEW,4,new Object[]{GRID,DIRECTION+"$Axis",INTEGER,INTEGER},1,new Object[]{INTEGER}));
        b.add(new InsnNode(POP));m.instructions.insert(b);m.maxStack=Math.max(m.maxStack,5);return true;
    }

    private static boolean project(ClassNode c,MethodNode m,AbstractInsnNode[] a)throws AnalyzerException{
        if(a.length!=18||!calls(a[1],VEC,"lengthSqr")||!calls(a[11],VEC,"scale")||!calls(a[16],VEC,"scale")||
                !m.desc.equals("(L"+VEC+";)L"+VEC+";"))return false;
        var b=new InsnList();
        b.add(new VarInsnNode(ALOAD,0));b.add(new VarInsnNode(ALOAD,1));
        b.add(helper(c,"project"));b.add(new InsnNode(ARETURN));
        m.instructions=b;m.localVariables=null;m.maxStack=2;m.maxLocals=2;return true;
    }

    private static boolean slots(MethodNode m,AbstractInsnNode[] a){
        if(a.length!=33||!calls(a[2],HOP,"getSlots")||!calls(a[20],W+"Container","getItem")
                ||!calls(a[23],STACK,"getCount")||!calls(a[25],STACK,"getMaxStackSize"))return false;
        var b=code("full");
        if(!b.desc.equals(m.desc)||(m.access&ACC_STATIC)==0)return false;
        m.instructions=b.instructions;m.localVariables=null;m.maxStack=b.maxStack;m.maxLocals=b.maxLocals;return true;
    }

    private static boolean intake(ClassNode c,MethodNode m,AbstractInsnNode[] a)throws AnalyzerException{
        for(int i=0;i<a.length-3;i++){
            if(calls(a[i],BOX,"move")&&((MethodInsnNode)a[i]).desc.equals("(DDD)L"+BOX+";")
                    &&a[i+1].getOpcode()==ALOAD&&calls(a[i+2],HOP,"getSuckAabb")&&calls(a[i+3],BOX,"intersects")
                    &&a[i].getNext()==a[i+1]&&a[i+1].getNext()==a[i+2]&&a[i+2].getNext()==a[i+3]){
                m.instructions.remove(a[i]);m.instructions.remove(a[i+2]);
                m.instructions.set(a[i+3],helper(c,"intake"));m.maxStack=Math.max(8,m.maxStack);return true;
            }
        }
        return false;
    }

    private static boolean merge(MethodNode m,AbstractInsnNode[] a){
        if(a.length!=16||!calls(a[6],STACK,"getMaxStackSize")||!calls(a[10],STACK,"isSameItemSameComponents")||
                !(a[7] instanceof JumpInsnNode stop&&stop.getOpcode()==IF_ICMPGT)
                ||!m.desc.equals("(L"+STACK+";L"+STACK+";)Z"))return false;
        var b=new InsnList();b.add(new VarInsnNode(ALOAD,0));b.add(new VarInsnNode(ALOAD,1));
        b.add(new MethodInsnNode(INVOKESTATIC,STACK,"isSameItem",m.desc,false));
        b.add(new JumpInsnNode(IFEQ,stop.label));m.instructions.insert(b);return true;
    }
}
