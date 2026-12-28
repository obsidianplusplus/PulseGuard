package io.pulseguard.core;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.objectweb.asm.Opcodes.*;

/** Server-local optimizations. Both sides of every transformation are also pinned by Startup. */
final class NetworkPass {
    private static final String VIEW="net/minecraft/server/level/ChunkTrackingView",POS="net/minecraft/world/level/ChunkPos",
        MC="net/minecraft/network/",FBUF=MC+"FriendlyByteBuf",UTF=MC+"Utf8String",NET="io/netty/buffer/",
        NBT="net/minecraft/nbt/",COMPOUND=NBT+"CompoundTag",LIST=NBT+"ListTag",TAG=NBT+"Tag",
        SNBT=NBT+"StringTag",VISITOR=NBT+"StringTagVisitor",OPS=NBT+"NbtOps",ID="net/minecraft/resources/Identifier",
        FAST="it/unimi/dsi/fastutil/objects/",PREFIX="io/pulseguard/core/NetworkTemplates",
        MAP="Ljava/util/Map;",STR="Ljava/lang/String;",CACHE="pulseguard$identifierText";
    private static final Set<String> HOSTS=Set.of(VIEW,UTF,FBUF,COMPOUND,LIST,VISITOR,SNBT,OPS,ID,
        NBT+"ByteArrayTag",NBT+"IntArrayTag",NBT+"LongArrayTag");
    private static final Map<String,String> TYPES=Map.ofEntries(
        Map.entry("View",VIEW),Map.entry("Positioned",VIEW+"$Positioned"),Map.entry("Pos",POS),
        Map.entry("Buf",NET+"ByteBuf"),Map.entry("Friendly",FBUF),Map.entry("Registry",MC+"RegistryFriendlyByteBuf"),
        Map.entry("Net",NET+"ByteBufUtil"),Map.entry("Var",MC+"VarInt"),
        Map.entry("Tag",TAG),Map.entry("Tags",LIST),Map.entry("Compound",COMPOUND),
        Map.entry("I",NBT+"IntTag"),Map.entry("L",NBT+"LongTag"),Map.entry("S",SNBT),Map.entry("B",NBT+"ByteTag"),
        Map.entry("FastEntries",FAST+"Object2ObjectMap$FastEntrySet"),Map.entry("FastMap",FAST+"Object2ObjectOpenHashMap"),
        Map.entry("FastIterator",FAST+"ObjectIterator"));
    private static final Pattern STUB=Pattern.compile(Pattern.quote(PREFIX+"$")+"([A-Za-z]+)");
    static boolean scope(String owner){return HOSTS.contains(owner);}
    private static String map(String s){
        if(!s.contains(PREFIX))return s;
        String result=STUB.matcher(s).replaceAll(m->Matcher.quoteReplacement(Objects.requireNonNull(TYPES.get(m.group(1)))));
        if(result.contains(PREFIX))throw new IllegalStateException("Unexpected template dependency");
        return result;
    }
    private static void adjust(List<Object> types){
        if(types!=null)types.replaceAll(x->x instanceof String s?map(s):x);
    }
    private static void verify(String owner,MethodNode method)throws AnalyzerException{
        new Analyzer<>(new BasicVerifier()).analyze(owner,method);
    }
    private static MethodInsnNode helper(ClassNode c,String key)throws AnalyzerException{
        var source=new ClassNode();
        try(var in=NetworkPass.class.getResourceAsStream("NetworkTemplates.class")){
            if(in==null)throw new IllegalStateException("Missing templates");
            new ClassReader(in).accept(source,ClassReader.EXPAND_FRAMES|ClassReader.SKIP_DEBUG);
        }catch(IOException e){throw new UncheckedIOException(e);}
        MethodNode f=source.methods.stream().filter(v->v.name.equals(key)).findFirst().orElseThrow();
        f.access=ACC_STATIC|ACC_PRIVATE|ACC_SYNTHETIC;
        f.name="pulseguard$net$"+key;
        f.desc=map(f.desc);
        f.signature=null;
        for(var ins:f.instructions){
            if(ins instanceof MethodInsnNode m){m.owner=map(m.owner);m.desc=map(m.desc);}
            else if(ins instanceof TypeInsnNode t)t.desc=map(t.desc);
            else if(ins instanceof FrameNode frame){adjust(frame.stack);adjust(frame.local);}
            else if(ins instanceof LdcInsnNode v&&v.cst instanceof Type t)v.cst=Type.getType(map(t.getDescriptor()));
            else if(ins instanceof FieldInsnNode||ins instanceof InvokeDynamicInsnNode)throw new IllegalStateException("Unexpected template member");
        }
        verify(c.name,f);c.methods.add(f);
        return new MethodInsnNode(INVOKESTATIC,c.name,f.name,f.desc,(c.access&ACC_INTERFACE)!=0);
    }
    private static MethodInsnNode find(MethodNode m,String owner,String name){
        for(var ins:m.instructions)if(ins instanceof MethodInsnNode v&&v.owner.equals(owner)&&v.name.equals(name))return v;
        return null;
    }
    private static boolean method(MethodNode m,String name,String desc){
        return m.name.equals(name)&&m.desc.equals(desc);
    }
    private static boolean text(MethodNode m,String s){
        for(var ins:m.instructions)if(ins instanceof LdcInsnNode v&&s.equals(v.cst))return true;
        return false;
    }
    private static FrameNode entryFrame(ClassNode c,MethodNode m,Object... stack){
        var types=new ArrayList<Object>();
        if((m.access&ACC_STATIC)==0)types.add(c.name);
        for(Type t:Type.getArgumentTypes(m.desc))types.add(t.getSort()==Type.OBJECT?t.getInternalName():INTEGER);
        return new FrameNode(F_NEW,types.size(),types.toArray(),stack.length,stack);
    }
    // Prepend a guarded specialized implementation, retaining the original method body and its exception table.
    private static void guard(ClassNode c,MethodNode m,String key,String field,String fieldType)throws AnalyzerException{
        var body=new InsnList();
        var fallback=new LabelNode();
        var call=helper(c,key);
        int slot=0;
        if((m.access&ACC_STATIC)==0){
            body.add(new VarInsnNode(ALOAD,slot++));
            if(field!=null)body.add(new FieldInsnNode(GETFIELD,c.name,field,fieldType));
        }
        for(Type arg:Type.getArgumentTypes(m.desc))body.add(new VarInsnNode(arg.getOpcode(ILOAD),slot++));
        body.add(call);
        switch(Type.getReturnType(m.desc).getSort()){
            case Type.VOID -> {
                body.add(new JumpInsnNode(IFEQ,fallback));body.add(new InsnNode(RETURN));
                body.add(fallback);body.add(entryFrame(c,m));
            }
            case Type.BOOLEAN -> {
                body.add(new InsnNode(DUP));body.add(new JumpInsnNode(IFLT,fallback));body.add(new InsnNode(IRETURN));
                body.add(fallback);body.add(entryFrame(c,m,INTEGER));body.add(new InsnNode(POP));
            }
            case Type.OBJECT -> {
                body.add(new InsnNode(DUP));body.add(new JumpInsnNode(IFNULL,fallback));body.add(new InsnNode(ARETURN));
                body.add(fallback);body.add(entryFrame(c,m,Type.getReturnType(m.desc).getInternalName()));body.add(new InsnNode(POP));
            }
            default -> throw new IllegalStateException(m.desc);
        }
        m.maxStack=Math.max(m.maxStack,Math.max(2,slot));
        m.instructions.insert(body);
    }
    private static void container(ClassNode c,MethodNode m,String key)throws AnalyzerException{
        var body=new InsnList();
        body.add(new VarInsnNode(ALOAD,0));body.add(new FieldInsnNode(GETFIELD,c.name,"tags",MAP));
        body.add(new VarInsnNode(ALOAD,1));body.add(helper(c,key));body.add(new InsnNode(ARETURN));
        m.instructions=body;m.maxStack=2;m.maxLocals=2;m.localVariables=null;m.tryCatchBlocks.clear();
    }
    // N11. The cache has no global roots. A benign race can only compute the same immutable String twice.
    private static boolean cacheText(ClassNode c,MethodNode m){
        if((c.access&ACC_FINAL)==0||c.fields.stream().anyMatch(v->v.name.equals(CACHE)))return false;
        for(String name:List.of("namespace","path")){
            if(c.fields.stream().noneMatch(v->name.equals(v.name)&&v.desc.equals(STR)&&(v.access&ACC_FINAL)!=0))return false;
        }
        var last=m.instructions.getLast();
        while(last!=null&&last.getOpcode()<0)last=last.getPrevious();
        if(last==null||last.getOpcode()!=ARETURN||!(last.getPrevious() instanceof InvokeDynamicInsnNode indy)||
            indy.bsmArgs.length!=1||!"\1:\1".equals(indy.bsmArgs[0]))return false;
        c.fields.add(new FieldNode(ACC_PRIVATE|ACC_TRANSIENT|ACC_SYNTHETIC,CACHE,STR,null,null));
        var start=new InsnList();var miss=new LabelNode();
        start.add(new VarInsnNode(ALOAD,0));start.add(new FieldInsnNode(GETFIELD,c.name,CACHE,STR));
        start.add(new InsnNode(DUP));start.add(new JumpInsnNode(IFNULL,miss));start.add(new InsnNode(ARETURN));
        start.add(miss);start.add(entryFrame(c,m,"java/lang/String"));start.add(new InsnNode(POP));
        m.instructions.insert(start);
        var end=new InsnList();var skip=new LabelNode();
        end.add(new InsnNode(DUP));end.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/String","length","()I",false));
        end.add(new IntInsnNode(SIPUSH,128));end.add(new JumpInsnNode(IF_ICMPGT,skip));
        end.add(new InsnNode(DUP));end.add(new VarInsnNode(ALOAD,0));end.add(new InsnNode(SWAP));
        end.add(new FieldInsnNode(PUTFIELD,c.name,CACHE,STR));end.add(skip);end.add(entryFrame(c,m,"java/lang/String"));
        m.instructions.insertBefore(last,end);m.maxStack=Math.max(m.maxStack,3);
        return true;
    }
    // N12. Fuse nested string-concat recipes without changing the localization separator.
    private static boolean language(ClassNode c,MethodNode m){
        var inner=find(m,ID,"toLanguageKey");
        if(inner==null||!inner.desc.equals("()"+STR))return false;
        int args=Type.getArgumentTypes(m.desc).length;
        if(args!=1&&args!=2)return false;
        if(!m.desc.equals("("+STR.repeat(args)+")"+STR))return false;
        InvokeDynamicInsnNode concat=null;
        for(var p:m.instructions)if(p instanceof InvokeDynamicInsnNode v)concat=v;
        if(concat==null||!concat.bsm.getOwner().equals("java/lang/invoke/StringConcatFactory")||
            concat.bsmArgs.length!=1||!("\1"+".\1".repeat(args)).equals(concat.bsmArgs[0]))return false;
        var load=new InsnList();
        load.add(new FieldInsnNode(GETFIELD,c.name,"namespace",STR));
        load.add(new VarInsnNode(ALOAD,0));
        load.add(new FieldInsnNode(GETFIELD,c.name,"path",STR));
        m.instructions.insertBefore(inner,load);m.instructions.remove(inner);
        concat.bsmArgs=new Object[]{"\1"+".\1".repeat(args+1)};
        concat.desc="("+STR.repeat(args+2)+")"+STR;
        m.maxStack=Math.max(m.maxStack,args+2);
        return true;
    }
    static void rewrite(ClassNode c,List<String> sites)throws AnalyzerException{
        if(!scope(c.name)||c.methods.stream().anyMatch(m->m.name.startsWith("pulseguard$net$")))return;
        for(var m:List.copyOf(c.methods)){
            String tag=apply(c,m);
            if(tag!=null){
                verify(c.name,m);
                sites.add("network "+m.name+" "+tag);
            }
        }
    }

    private static String apply(ClassNode c,MethodNode m)throws AnalyzerException{
        String name=c.name;
        if(name.equals(VIEW)){
            if(method(m,"difference","(L"+VIEW+";L"+VIEW+";Ljava/util/function/Consumer;Ljava/util/function/Consumer;)V")&&
               find(m,VIEW+"$Positioned","squareIntersects")!=null&&find(m,VIEW+"$Positioned","contains")!=null){
                guard(c,m,"difference",null,null);return "N01.columns";
            }
            if(method(m,"containsChunkAround","(IIIIII)Z")&&find(m,VIEW,"contains")!=null){
                guard(c,m,"around",null,null);return "N02.nearest";
            }
        }else if(name.equals(UTF)&&method(m,"write","(Lio/netty/buffer/ByteBuf;Ljava/lang/CharSequence;I)V")&&
                 find(m,NET+"ByteBufUtil","writeUtf8")!=null&&find(m,MC+"VarInt","write")!=null){
            guard(c,m,"ascii",null,null);return "N03.ascii";
        }else if(name.equals(FBUF)&&method(m,"writeEnumSet","(Ljava/util/EnumSet;Ljava/lang/Class;)V")&&
                 find(m,FBUF,"writeFixedBitSet")!=null){
            guard(c,m,"enums",null,null);return "N04.enumMask";
        }else if(name.equals(COMPOUND)){
            if(method(m,"sizeInBytes","()I")){
                var entry=find(m,"java/util/Map","entrySet");
                if(entry!=null&&entry.getNext() instanceof MethodInsnNode it&&it.name.equals("iterator")){
                    m.instructions.set(entry,helper(c,"entries"));m.instructions.remove(it);return "N05.entryCursor";
                }
            }else if(method(m,"write","(Ljava/io/DataOutput;)V")&&find(m,COMPOUND,"writeNamedTag")!=null&&find(m,"java/util/Map","keySet")!=null){
                guard(c,m,"directMap","tags",MAP);return "N05.entryCursor";
            }else if(method(m,"getCompoundOrEmpty","("+STR+")L"+COMPOUND+";")&&find(m,COMPOUND,"getCompound")!=null){
                container(c,m,"compound");return "N07.typedLookup";
            }else if(method(m,"getListOrEmpty","("+STR+")L"+LIST+";")&&find(m,COMPOUND,"getList")!=null){
                container(c,m,"list");return "N07.typedLookup";
            }
        }else if(name.equals(LIST)){
            if(method(m,"copy","()L"+LIST+";")&&find(m,TAG,"copy")!=null){
                guard(c,m,"numericCopy","list","Ljava/util/List;");return "N06.bulkScalarCopy";
            }else if(method(m,"write","(Ljava/io/DataOutput;)V")){
                var wrap=find(m,LIST,"wrapIfNeeded");
                if(wrap!=null&&wrap.getNext() instanceof VarInsnNode load&&load.getOpcode()==ALOAD&&load.var==1&&
                   load.getNext() instanceof MethodInsnNode write&&write.name.equals("write")&&write.owner.equals(TAG)){
                    m.instructions.remove(wrap);m.instructions.set(write,helper(c,"writeElement"));
                    m.maxStack=Math.max(m.maxStack,3);return "N13.inlineWrapper";
                }
            }
        }else if(name.equals(VISITOR)){
            if(method(m,"handleKeyEscape","("+STR+")V")&&c.methods.stream().anyMatch(v->v.name.equals("<clinit>")&&text(v,"[A-Za-z._]+[A-Za-z0-9._+-]*"))){
                var match=find(m,"java/util/regex/Pattern","matcher");
                if(match!=null&&match.getPrevious() instanceof VarInsnNode load&&load.getOpcode()==ALOAD&&
                   load.getPrevious() instanceof FieldInsnNode pattern&&pattern.name.equals("UNQUOTED_KEY_MATCH")&&
                   match.getNext() instanceof MethodInsnNode matches&&matches.name.equals("matches")){
                    m.instructions.remove(pattern);m.instructions.remove(match);m.instructions.set(matches,helper(c,"identifierKey"));
                    return "N08.keyGrammar";
                }
            }else if(method(m,"visitString","(L"+SNBT+";)V")){
                var quote=find(m,SNBT,"quoteAndEscape");
                if(quote!=null&&quote.desc.equals("("+STR+")"+STR)&&quote.getNext() instanceof MethodInsnNode append&&
                   append.owner.equals("java/lang/StringBuilder")&&append.name.equals("append")&&append.getNext().getOpcode()==POP){
                    var check=new InsnList();
                    // A malformed StringTag(null) must fail before the output builder receives any character.
                    check.add(new InsnNode(DUP));
                    check.add(new MethodInsnNode(INVOKESTATIC,"java/util/Objects","requireNonNull","(Ljava/lang/Object;)Ljava/lang/Object;",false));
                    check.add(new InsnNode(POP));check.add(new InsnNode(SWAP));
                    m.instructions.insertBefore(quote,check);m.maxStack=Math.max(m.maxStack,3);
                    quote.desc="("+STR+"Ljava/lang/StringBuilder;)V";
                    m.instructions.remove(append.getNext());m.instructions.remove(append);return "N09.directQuote";
                }
            }
        }else if(name.equals(SNBT)&&method(m,"quoteAndEscape","("+STR+"Ljava/lang/StringBuilder;)V")&&
                 find(m,"java/lang/StringBuilder","setCharAt")!=null){
            guard(c,m,"quote",null,null);return "N09.directQuote";
        }else if(name.equals(OPS)&&method(m,"createByteList","(Ljava/nio/ByteBuffer;)L"+TAG+";")){
            var dup=find(m,"java/nio/ByteBuffer","duplicate");
            if(dup!=null&&dup.getNext() instanceof MethodInsnNode clear&&clear.name.equals("clear")&&
               find(m,"java/nio/ByteBuffer","get")!=null){
                m.instructions.remove(clear);m.instructions.set(dup,helper(c,"source"));return "N10.absoluteRead";
            }
        }else if(name.equals(ID)){
            if(method(m,"toString","()"+STR)&&cacheText(c,m))return "N11.identifierText";
            if(m.name.equals("toLanguageKey")&&language(c,m))return "N12.fusedKey";
        }else if(m.name.equals("remove")&&m.desc.startsWith("(I)L"+NBT)){
            var call=find(m,"org/apache/commons/lang3/ArrayUtils","remove");
            if(call!=null){
                String type=switch(call.desc){
                    case "([BI)[B" -> "Bytes";
                    case "([II)[I" -> "Ints";
                    case "([JI)[J" -> "Longs";
                    default -> null;
                };
                if(type!=null){
                    m.instructions.set(call,helper(c,"remove"+type));return "N14.primitiveSlices";
                }
            }
        }
        return null;
    }
}
