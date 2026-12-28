package io.pulseguard.core;

import java.io.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.objectweb.asm.Opcodes.*;

/** World-only replacements. Startup also checks the original and transformed class digests. */
final class WorldPass {
    private static final String ROOT="net/minecraft/world/level/", CHUNK=ROOT+"chunk/", GEN=ROOT+"levelgen/",
            STRUCT=GEN+"structure/", STATE=ROOT+"block/state/", PROP=STATE+"properties/", POS="net/minecraft/core/BlockPos",
            ZOOM=ROOT+"biome/BiomeManager", NODE=ROOT+"biome/Climate$RTree$Node", SKY=ROOT+"lighting/ChunkSkyLightSources",
            SECTION=CHUNK+"LevelChunkSection", PALETTE=CHUNK+"PalettedContainer", SPREAD=ROOT+"material/FlowingFluid$SpreadContext",
            HOLDER=STATE+"StateHolder", PIECES=STRUCT+"pieces/PiecesContainer",
            TEMPLATE=STRUCT+"templatesystem/StructureTemplate$Palette", HEIGHT=GEN+"Heightmap",
            BITS="net/minecraft/util/BitStorage", COLUMN="L"+HEIGHT+";", BLOCK_STATE="L"+STATE+"BlockState;",
            KERNEL="io/pulseguard/core/WorldKernel";
    private static final Set<String> HOSTS=Set.of(ZOOM,NODE,SKY,SECTION,PALETTE,SPREAD,HOLDER,PIECES,TEMPLATE,HEIGHT);
    static boolean scope(String name){return HOSTS.contains(name);}
    private static final Map<String,String> TYPES=Map.ofEntries(
        Map.entry("Step","net/minecraft/util/LinearCongruentialGenerator"),Map.entry("Zoom",ZOOM),Map.entry("Axis",ROOT+"biome/Climate$Parameter"),Map.entry("Sky",SKY),Map.entry("Bits",BITS),
        Map.entry("Packed","net/minecraft/util/SimpleBitStorage"),Map.entry("Counter","it/unimi/dsi/fastutil/ints/Int2IntOpenHashMap"),
        Map.entry("Spread",SPREAD),Map.entry("Property",PROP+"Property"),Map.entry("IntProp",PROP+"IntegerProperty"),
        Map.entry("EnumProp",PROP+"EnumProperty"),Map.entry("Position",POS),Map.entry("Grid","net/minecraft/core/Vec3i"),Map.entry("Piece",STRUCT+"StructurePiece"),
        Map.entry("Box",STRUCT+"BoundingBox"),Map.entry("Block",ROOT+"block/Block"),Map.entry("Blocks",ROOT+"block/Blocks"),
        Map.entry("State",STATE+"BlockState"),Map.entry("Cursor",POS+"$MutableBlockPos"),Map.entry("Kind",HEIGHT+"$Types"),
        Map.entry("Column",HEIGHT),Map.entry("Chunk",CHUNK+"ChunkAccess")
    );
    private static String map(String s){
        int start;
        while((start=s.indexOf(KERNEL))!=-1){
            int end=s.indexOf(';',start);
            if(end==-1)end=s.length();
            String helper=s.substring(start+KERNEL.length()+1,end);
            String to=Objects.requireNonNull(TYPES.get(helper),helper);
            s=s.substring(0,start)+to+s.substring(end);
        }
        return s;
    }
    private static void frame(List<Object> vars){
        if(vars!=null)vars.replaceAll(x->x instanceof String name?map(name):x);
    }
    private static MethodNode install(ClassNode host,String role)throws AnalyzerException{
        ClassNode src=new ClassNode();
        try(var input=WorldPass.class.getResourceAsStream("WorldKernel.class")){
            new ClassReader(Objects.requireNonNull(input)).accept(src,ClassReader.EXPAND_FRAMES|ClassReader.SKIP_DEBUG);
        }catch(IOException e){throw new UncheckedIOException(e);}
        MethodNode m=src.methods.stream().filter(t->t.name.equals(role)).findFirst().orElseThrow();
        m.name="pulseguard$world$"+role;m.access=ACC_PRIVATE|ACC_STATIC|ACC_SYNTHETIC;
        m.desc=map(m.desc);m.signature=null;
        for(var ins:m.instructions){
            if(ins instanceof FrameNode f){frame(f.local);frame(f.stack);}
            else if(ins instanceof MethodInsnNode c){c.owner=map(c.owner);c.desc=map(c.desc);}
            else if(ins instanceof FieldInsnNode f){f.owner=map(f.owner);f.desc=map(f.desc);}
            else if(ins instanceof TypeInsnNode t)t.desc=map(t.desc);
            else if(ins instanceof LdcInsnNode l && l.cst instanceof Type type)l.cst=Type.getType(map(type.getDescriptor()));
            else if(ins instanceof InvokeDynamicInsnNode)throw new IllegalStateException("Unknown template bootstrap");
        }
        verify(host,m);
        host.methods.add(m);
        return m;
    }
    private static void verify(ClassNode host,MethodNode m)throws AnalyzerException{
        new Analyzer<>(new BasicVerifier()).analyze(host.name,m);
    }
    private static MethodInsnNode invoke(ClassNode host,String role)throws AnalyzerException{
        var helper=install(host,role);
        return new MethodInsnNode(INVOKESTATIC,host.name,helper.name,helper.desc,false);
    }
    private static MethodInsnNode find(MethodNode m,String owner,String name){
        for(var ins:m.instructions)if(ins instanceof MethodInsnNode c && c.owner.equals(owner)&&c.name.equals(name))return c;
        return null;
    }
    private static boolean field(ClassNode host,String name,String desc){
        return host.fields.stream().anyMatch(f->f.name.equals(name)&&f.desc.equals(desc));
    }
    private static AbstractInsnNode next(AbstractInsnNode n){
        do{n=n.getNext();}while(n!=null&&n.getOpcode()<0);
        return n;
    }
    private static void reset(MethodNode m,int locals,int stack){
        m.instructions.clear();m.localVariables=null;m.tryCatchBlocks.clear();m.maxLocals=locals;m.maxStack=stack;
    }
    private static FrameNode locals(Object... locals){
        return new FrameNode(F_NEW,locals.length,locals,0,null);
    }

    static void rewrite(ClassNode host,List<String> sites)throws AnalyzerException{
        if(!scope(host.name)||host.methods.stream().anyMatch(m->m.name.startsWith("pulseguard$world$")))return;
        for(var m:List.copyOf(host.methods)){
            if(!m.tryCatchBlocks.isEmpty())continue;
            String token=apply(host,m);
            if(token!=null){
                verify(host,m);
                sites.add("world "+m.name+" "+token);
            }
        }
    }
    private static String apply(ClassNode n,MethodNode m)throws AnalyzerException{
        if(n.name.equals(ZOOM)&&m.name.equals("getBiome")){
            var call=find(m,ZOOM,"getFiddledDistance");
            if(call==null||!call.desc.equals("(JIIIDDD)D")||!field(n,"biomeZoomSeed","J")
                || !(next(call) instanceof VarInsnNode save)||save.getOpcode()!=DSTORE
                || !(next(save) instanceof VarInsnNode best)||best.getOpcode()!=DLOAD
                || !(next(best) instanceof VarInsnNode cur)||cur.getOpcode()!=DLOAD||cur.var!=save.var
                || next(cur).getOpcode()!=DCMPL||next(next(cur)).getOpcode()!=IFLE)return null;
            int winner=best.var-1,idx=best.var+2;
            if((winner!=14&&winner!=16)||n.methods.stream().noneMatch(t->t.name.equals("getFiddle")&&t.desc.equals("(J)D")))return null;
            AbstractInsnNode before=null;
            for(var i:m.instructions){
                if(i instanceof VarInsnNode v&&v.getOpcode()==ISTORE&&v.var==idx){before=i;break;}
            }
            if(before==null||!(next(before) instanceof VarInsnNode counter)||counter.getOpcode()!=ILOAD||counter.var!=idx
                ||!(next(counter) instanceof IntInsnNode limit)||limit.operand!=8
                ||!(next(limit) instanceof JumpInsnNode stop)||stop.getOpcode()!=IF_ICMPGE
                ||!(next(stop.label) instanceof VarInsnNode load)||load.getOpcode()!=ILOAD||load.var!=winner)return null;
            if(m.instructions.indexOf(stop.label)<=m.instructions.indexOf(call))return null;
            while(before.getNext()!=stop.label)m.instructions.remove(before.getNext());
            var loop=new InsnList();
            loop.add(new VarInsnNode(ALOAD,0));
            loop.add(new FieldInsnNode(GETFIELD,ZOOM,"biomeZoomSeed","J"));
            for(int i=0;i<3;i++)loop.add(new VarInsnNode(ILOAD,winner-9+i));
            for(int i=0;i<3;i++)loop.add(new VarInsnNode(DLOAD,winner-6+2*i));
            loop.add(invoke(n,"nearest"));loop.add(new VarInsnNode(ISTORE,winner));
            m.instructions.insert(before,loop);m.localVariables=null;
            return "W01.cornerPrefix";
        }else if(n.name.equals(NODE)&&m.name.equals("distance")&&m.desc.equals("([J)J")
                &&field(n,"parameterSpace","[L"+TYPES.get("Axis")+";")&&find(m,TYPES.get("Axis"),"distance")!=null){
            // Retain the newer builds' explicit input length checks and exception order.
            AbstractInsnNode start=m.instructions.getFirst();
            while(start!=null&&start.getOpcode()!=LCONST_0)start=start.getNext();
            if(start==null)return null;
            while(m.instructions.getLast()!=start)m.instructions.remove(m.instructions.getLast());
            m.instructions.remove(start);m.localVariables=null;
            m.instructions.add(new VarInsnNode(ALOAD,0));
            m.instructions.add(new FieldInsnNode(GETFIELD,NODE,"parameterSpace","[L"+TYPES.get("Axis")+";"));
            m.instructions.add(new VarInsnNode(ALOAD,1));m.instructions.add(invoke(n,"axes"));
            m.instructions.add(new InsnNode(LRETURN));
            return "W02.sevenAxes";
        }else if(n.name.equals(SKY)&&field(n,"heightmap","L"+BITS+";")&&field(n,"minY","I")){
            if(m.name.equals("fill")&&m.desc.equals("(I)V")&&find(m,BITS,"set")!=null){
                reset(m,2,2);m.instructions.add(new VarInsnNode(ALOAD,0));m.instructions.add(new VarInsnNode(ILOAD,1));
                m.instructions.add(invoke(n,"fillSky"));m.instructions.add(new InsnNode(RETURN));
                return "W03.replicatedLightFill";
            }
            if(m.name.equals("getHighestLowestSourceY")&&m.desc.equals("()I")&&find(m,SKY,"extendSourcesBelowWorld")!=null){
                reset(m,1,1);m.instructions.add(new VarInsnNode(ALOAD,0));m.instructions.add(invoke(n,"maxSky"));
                m.instructions.add(new InsnNode(IRETURN));
                return "W04.packedLightMaximum";
            }
        }else if(n.name.equals(SECTION)&&m.name.equals("setBlockState")&&m.desc.equals("(III"+BLOCK_STATE+"Z)"+BLOCK_STATE)){
            // The palette update (including locking and resize) is always completed first.
            var callback=n.methods.stream().filter(f->f.name.equals("updateBlockCallback")).findFirst().orElse(null);
            if(callback==null)return null;
            var code=Arrays.stream(callback.instructions.toArray()).filter(i->i.getOpcode()>=0).toArray(AbstractInsnNode[]::new);
            if(code.length<4||!(code[0] instanceof VarInsnNode a)||a.var!=5||!(code[1] instanceof VarInsnNode b)||b.var!=4
                ||code[2].getOpcode()!=IF_ACMPNE||code[3].getOpcode()!=RETURN)return null;
            var write=find(m,PALETTE,"getAndSetUnchecked");
            if(write==null||!(next(write) instanceof TypeInsnNode type)||!type.desc.equals(STATE+"BlockState")
                ||!(next(type) instanceof VarInsnNode save)||save.getOpcode()!=ASTORE||save.var!=6)return null;
            var begin=next(save);
            if(!(begin instanceof VarInsnNode read)||read.getOpcode()!=ALOAD||read.var!=6)return null;
            var ins=new InsnList();var regular=new LabelNode();
            ins.add(new VarInsnNode(ALOAD,6));ins.add(new JumpInsnNode(IFNULL,regular));
            ins.add(new VarInsnNode(ALOAD,4));ins.add(new VarInsnNode(ALOAD,6));ins.add(new JumpInsnNode(IF_ACMPNE,regular));
            ins.add(new VarInsnNode(ALOAD,6));ins.add(new InsnNode(ARETURN));
            ins.add(regular);ins.add(locals(SECTION,INTEGER,INTEGER,INTEGER,STATE+"BlockState",INTEGER,STATE+"BlockState"));
            m.instructions.insertBefore(begin,ins);
            return "W05.identicalSectionWrite";
        }else if(n.name.equals(PALETTE)&&m.name.equals("count")&&m.desc.equals("(L"+PALETTE+"$CountConsumer;)V")){
            var read=find(m,BITS,"getAll");
            if(read==null||!(read.getPrevious() instanceof InvokeDynamicInsnNode dyn)
                    ||!dyn.desc.equals("(L"+TYPES.get("Counter")+";)Ljava/util/function/IntConsumer;")
                    ||!(dyn.getPrevious() instanceof VarInsnNode counter)||counter.getOpcode()!=ALOAD)return null;
            m.instructions.insertBefore(read,new VarInsnNode(ALOAD,counter.var));
            m.instructions.set(read,invoke(n,"histogram"));m.maxStack++;
            return "W06.paletteHistogram";
        }else if(n.name.equals(SPREAD)&&m.name.equals("isHole")&&m.desc.equals("(L"+POS+";)Z")){
            var key=find(m,SPREAD,"getCacheKey");
            if(key==null || !(key.getPrevious() instanceof VarInsnNode pos)||pos.var!=1
                    ||!(pos.getPrevious() instanceof VarInsnNode self)||self.var!=0
                    || n.methods.stream().noneMatch(h->h.name.equals("lambda$isHole$0")&&h.desc.equals("(L"+POS+";S)Z")))return null;
            n.fields.add(new FieldNode(ACC_PRIVATE|ACC_SYNTHETIC,"pulseguard$holeBits","J",null,null));
            MethodNode far=new MethodNode(ACC_PRIVATE|ACC_SYNTHETIC,"pulseguard$farHole","(L"+POS+";S)Z",null,null);
            far.instructions=m.instructions;far.maxLocals=3;far.maxStack=m.maxStack;
            far.instructions.remove(self);far.instructions.remove(pos);far.instructions.set(key,new VarInsnNode(ILOAD,2));
            verify(n,far);n.methods.add(far);
            m.instructions=new InsnList();reset(m,2,2);
            m.instructions.add(new VarInsnNode(ALOAD,0));m.instructions.add(new VarInsnNode(ALOAD,1));
            m.instructions.add(invoke(n,"hole"));m.instructions.add(new InsnNode(IRETURN));
            return "W07.fluidHoleBits";
        }else if(n.name.equals(HOLDER)&&m.name.equals("cycle")){
            var call=find(m,HOLDER,"findNextInCollection");
            if(call==null||!call.desc.equals("(Ljava/util/List;Ljava/lang/Object;)Ljava/lang/Object;")
                    ||!m.desc.equals("(L"+PROP+"Property;)Ljava/lang/Object;"))return null;
            m.instructions.insertBefore(call,new VarInsnNode(ALOAD,1));
            m.instructions.set(call,invoke(n,"advance"));m.maxStack++;
            return "W08.propertySuccessor";
        }else if(n.name.equals(PIECES)&&field(n,"pieces","Ljava/util/List;")){
            boolean inside=m.name.equals("isInsidePiece")&&m.desc.equals("(L"+POS+";)Z")&&find(m,TYPES.get("Box"),"isInside")!=null;
            boolean bounds=m.name.equals("calculateBoundingBox")&&m.desc.equals("()L"+TYPES.get("Box")+";")
                    &&find(m,TYPES.get("Piece"),"createBoundingBox")!=null;
            if(!inside&&!bounds)return null;
            reset(m,inside?2:1,2);
            m.instructions.add(new VarInsnNode(ALOAD,0));
            m.instructions.add(new FieldInsnNode(GETFIELD,PIECES,"pieces","Ljava/util/List;"));
            if(inside)m.instructions.add(new VarInsnNode(ALOAD,1));
            m.instructions.add(invoke(n,inside?"inside":"bounds"));m.instructions.add(new InsnNode(inside?IRETURN:ARETURN));
            return inside?"W09.pieceMembership":"W10.pieceEnvelope";
        }else if(n.name.equals(TEMPLATE)&&m.name.equals("blocks")&&m.desc.equals("(L"+ROOT+"block/Block;)Ljava/util/List;")
                &&field(n,"cache","Ljava/util/Map;")&&find(m,"java/util/Map","computeIfAbsent")!=null){
            var prefix=new InsnList();var miss=new LabelNode();
            prefix.add(new VarInsnNode(ALOAD,0));prefix.add(new FieldInsnNode(GETFIELD,TEMPLATE,"cache","Ljava/util/Map;"));
            prefix.add(new VarInsnNode(ALOAD,1));
            prefix.add(new MethodInsnNode(INVOKEINTERFACE,"java/util/Map","get","(Ljava/lang/Object;)Ljava/lang/Object;",true));
            prefix.add(new InsnNode(DUP));prefix.add(new JumpInsnNode(IFNULL,miss));
            prefix.add(new TypeInsnNode(CHECKCAST,"java/util/List"));prefix.add(new InsnNode(ARETURN));
            prefix.add(miss);prefix.add(new FrameNode(F_NEW,2,new Object[]{TEMPLATE,ROOT+"block/Block"},1,new Object[]{"java/lang/Object"}));
            prefix.add(new InsnNode(POP));
            m.instructions.insert(prefix);return "W11.templateHit";
        }else if(n.name.equals(HEIGHT)&&m.name.equals("primeHeightmaps")&&m.desc.equals("(L"+CHUNK+"ChunkAccess;Ljava/util/Set;)V")
                 &&find(m,"java/util/List","remove")!=null&&find(m,"java/util/List","addAll")!=null
                 &&find(m,HEIGHT,"setHeight")!=null&&field(n,"isOpaque","Ljava/util/function/Predicate;")){
            // Only the newer implementation initializes each heightmap once outside the column loop.
            var prefix=new InsnList();var skip=new LabelNode();
            prefix.add(new VarInsnNode(ALOAD,1));prefix.add(new TypeInsnNode(INSTANCEOF,"java/util/EnumSet"));
            prefix.add(new JumpInsnNode(IFEQ,skip));
            prefix.add(new VarInsnNode(ALOAD,1));
            prefix.add(new MethodInsnNode(INVOKEINTERFACE,"java/util/Set","size","()I",true));
            prefix.add(new InsnNode(ICONST_1));prefix.add(new InsnNode(ISUB));
            prefix.add(new IntInsnNode(BIPUSH,30));
            prefix.add(new MethodInsnNode(INVOKESTATIC,"java/lang/Integer","compareUnsigned","(II)I",false));
            prefix.add(new JumpInsnNode(IFGT,skip));
            prefix.add(new VarInsnNode(ALOAD,0));prefix.add(new VarInsnNode(ALOAD,1));
            prefix.add(invoke(n,"prime"));prefix.add(new InsnNode(RETURN));
            prefix.add(skip);prefix.add(locals(CHUNK+"ChunkAccess","java/util/Set"));
            m.instructions.insert(prefix);return "W12.heightmapMask";
        }
        return null;
    }
}
