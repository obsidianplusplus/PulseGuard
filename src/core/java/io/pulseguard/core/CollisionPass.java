package io.pulseguard.core;

import java.util.*;
import java.io.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.objectweb.asm.Opcodes.*;

/** Three geometry transformations for reviewed Paper classes. No cache or world access. */
final class CollisionPass {
    static final String BOX="net/minecraft/world/phys/AABB", VEC="net/minecraft/world/phys/Vec3",
            SHAPE="net/minecraft/world/phys/shapes/VoxelShape", DIR="net/minecraft/core/Direction";
    static final String V="L"+VEC+";", D="L"+DIR+";", OPT="Ljava/util/Optional;";
    static boolean scope(String name){return BOX.equals(name)||SHAPE.equals(name);}

    // These four types are *only* compile-time vocabulary for the templates below.
    // The emitted method bodies have no references to this JAR.
    static class Face {}
    static class Vector {
        double x,y,z;
        Vector(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
        double distanceToSqr(double x,double y,double z){throw new AssertionError();}
    }
    static abstract class Box {
        double minX,minY,minZ,maxX,maxY,maxZ;
        abstract Optional<Vector> clip(Vector from,Vector to);
    }
    static abstract class Shape {
        boolean isEmpty;
        abstract List<Box> toAabbs();
    }

    private static final class Logic {
        // Calculate each projection only after cheaper rejection tests have passed.
        static Face projected(double[] best,Face old,double da,double db,double dc,double plane,
                double minB,double maxB,double minC,double maxC,Face face,double a,double b,double c) {
            double t=(plane-a)/da;
            if(!(0.0<t && t<best[0]))return old;
            double p=b+t*db;
            if(!(minB-1.0E-7<p && p<maxB+1.0E-7))return old;
            double q=c+t*dc;
            if(!(minC-1.0E-7<q && q<maxC+1.0E-7))return old;
            best[0]=t;
            return face;
        }
        // Only used for clip(...).isPresent(). Neither direction nor nearest distance escapes.
        static boolean pulseguard$face(double da,double db,double dc,double low,double high,
                double minB,double maxB,double minC,double maxC,double a,double b,double c) {
            double plane;
            if(da>1.0E-7)plane=low;
            else if(da< -1.0E-7)plane=high;
            else return false;
            double t=(plane-a)/da;
            if(!(0.0<t && t<1.0))return false;
            double p=b+t*db;
            if(!(minB-1.0E-7<p && p<maxB+1.0E-7))return false;
            double q=c+t*dc;
            return minC-1.0E-7<q && q<maxC+1.0E-7;
        }
        static boolean pulseguard$crosses(Box box,Vector from,Vector to) {
            if(box.getClass()!=Box.class || from.getClass()!=Vector.class || to.getClass()!=Vector.class)
                return box.clip(from,to).isPresent();
            double x=from.x,y=from.y,z=from.z;
            double a=to.x-x,b=to.y-y,c=to.z-z;
            return pulseguard$face(a,b,c,box.minX,box.maxX,box.minY,box.maxY,box.minZ,box.maxZ,x,y,z)
                || pulseguard$face(b,c,a,box.minY,box.maxY,box.minZ,box.maxZ,box.minX,box.maxX,y,z,x)
                || pulseguard$face(c,a,b,box.minZ,box.maxZ,box.minX,box.maxX,box.minY,box.maxY,z,x,y);
        }
        static Optional<Vector> bestPoint(Shape shape,Vector p) {
            if(shape.isEmpty)return Optional.empty();
            double distance=Double.MAX_VALUE,bx=0,by=0,bz=0;
            List<Box> boxes=shape.toAabbs();
            for(int i=0,end=boxes.size();i<end;i++){
                Box box=boxes.get(i);
                double x=Math.clamp(p.x,box.minX,box.maxX);
                double y=Math.clamp(p.y,box.minY,box.maxY);
                double z=Math.clamp(p.z,box.minZ,box.maxZ);
                double d=p.distanceToSqr(x,y,z);
                if(d<distance){distance=d;bx=x;by=y;bz=z;}
            }
            if(distance==Double.MAX_VALUE)return Optional.empty();
            return Optional.of(new Vector(bx,by,bz));
        }
    }

    private static final String SELF=Type.getInternalName(CollisionPass.class)+"$";
    private static String bind(String s){
        return s.replace(SELF+"Logic",BOX).replace(SELF+"Box",BOX).replace(SELF+"Vector",VEC)
                .replace(SELF+"Shape",SHAPE).replace(SELF+"Face",DIR);
    }
    private static void bindFrame(List<Object> items){
        if(items!=null)items.replaceAll(x->x instanceof String s?bind(s):x);
    }
    private static MethodNode template(String name) {
        ClassNode source=new ClassNode();
        try(InputStream in=CollisionPass.class.getResourceAsStream("CollisionPass$Logic.class")){
            new ClassReader(Objects.requireNonNull(in)).accept(source,ClassReader.SKIP_DEBUG|ClassReader.EXPAND_FRAMES);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        MethodNode m=source.methods.stream().filter(x->x.name.equals(name)).findFirst().orElseThrow();
        m.desc=bind(m.desc);
        m.signature=null;
        m.access=ACC_PRIVATE|ACC_STATIC|ACC_SYNTHETIC;
        for(var i:m.instructions){
            if(i instanceof FieldInsnNode f){f.owner=bind(f.owner);f.desc=bind(f.desc);}
            else if(i instanceof MethodInsnNode c){c.owner=bind(c.owner);c.desc=bind(c.desc);}
            else if(i instanceof LdcInsnNode c && c.cst instanceof Type t)c.cst=Type.getType(bind(t.getDescriptor()));
            else if(i instanceof TypeInsnNode t)t.desc=bind(t.desc);
            else if(i instanceof FrameNode f){bindFrame(f.local);bindFrame(f.stack);}
        }
        return m;
    }

    private static void body(MethodNode m,MethodNode replacement){
        m.instructions=replacement.instructions;
        m.maxStack=replacement.maxStack;
        m.maxLocals=replacement.maxLocals;
        if(m.localVariables!=null)m.localVariables.clear();
        m.visibleLocalVariableAnnotations=null;
        m.invisibleLocalVariableAnnotations=null;
    }
    private static boolean call(AbstractInsnNode i,int op,String owner,String name,String desc){
        return i instanceof MethodInsnNode c && c.getOpcode()==op && c.owner.equals(owner)
            && c.name.equals(name) && c.desc.equals(desc);
    }
    private static int uses(MethodNode m,int opcode){
        int n=0;
        for(var i:m.instructions)if(i.getOpcode()==opcode)n++;
        return n;
    }
    private static boolean plainPoint(MethodNode m){
        if(uses(m,DDIV)!=1||uses(m,DMUL)!=2||uses(m,DALOAD)!=1||uses(m,DASTORE)!=1||uses(m,ARETURN)!=2
                ||uses(m,DCMPG)!=6||uses(m,IFGE)!=6)return false;
        int eps=0;
        for(var i:m.instructions){
            if(i instanceof FieldInsnNode||i instanceof MethodInsnNode||i instanceof InvokeDynamicInsnNode)return false;
            if(i instanceof LdcInsnNode c && Double.valueOf(1.0E-7).equals(c.cst))eps++;
        }
        return eps==4;
    }
    private static boolean plainNearest(MethodNode m){
        int modern=0,legacy=0,lists=0,distances=0,created=0;
        for(var i:m.instructions){
            if(call(i,INVOKESTATIC,"java/lang/Math","clamp","(DDD)D"))modern++;
            else if(call(i,INVOKESTATIC,"net/minecraft/util/Mth","clamp","(DDD)D"))legacy++;
            else if(call(i,INVOKEVIRTUAL,SHAPE,"toAabbs","()Ljava/util/List;"))lists++;
            else if(call(i,INVOKEVIRTUAL,VEC,"distanceToSqr","(DDD)D"))distances++;
            else if(call(i,INVOKESPECIAL,VEC,"<init>","(DDD)V"))created++;
            else if(i instanceof MethodInsnNode c && !c.owner.equals("java/util/List")&&!c.owner.equals("java/util/Optional"))return false;
        }
        return (modern==3&&legacy==0||legacy==3&&modern==0)&&lists==1&&distances==1&&created==1
                &&uses(m,IFGE)==1&&uses(m,DCMPG)==1;
    }
    static void rewrite(ClassNode node,List<String> sites)throws AnalyzerException{
        if(!scope(node.name))return;
        for(MethodNode m:node.methods)if(m.name.startsWith("pulseguard$crosses")||m.name.startsWith("pulseguard$face"))return;
        List<MethodNode> added=new ArrayList<>();
        for(MethodNode m:node.methods){
            if(!m.tryCatchBlocks.isEmpty())continue;
            String target=null;
            if(BOX.equals(node.name)&&m.name.equals("clipPoint")&&(m.access&ACC_STATIC)!=0
                    &&m.desc.equals("([D"+D+"DDDDDDDD"+D+"DDD)"+D)&&plainPoint(m)){
                body(m,template("projected"));
                target="deferred-projections";
            }else if(BOX.equals(node.name)&&m.name.equals("collidedAlongVector")&&(m.access&ACC_STATIC)==0
                    &&m.desc.equals("("+V+"Ljava/util/List;)Z")){
                for(var i:m.instructions){
                    if(call(i,INVOKEVIRTUAL,BOX,"clip","("+V+V+")"+OPT)
                            &&call(i.getNext(),INVOKEVIRTUAL,"java/util/Optional","isPresent","()Z")){
                        var hit=template("pulseguard$crosses");
                        added.add(hit);added.add(template("pulseguard$face"));
                        m.instructions.remove(i.getNext());
                        m.instructions.set(i,new MethodInsnNode(INVOKESTATIC,BOX,hit.name,hit.desc,false));
                        target="boolean-sweep";
                        break;
                    }
                }
            }else if(SHAPE.equals(node.name)&&m.name.equals("closestPointTo")&&(m.access&ACC_STATIC)==0
                    &&m.desc.equals("("+V+")"+OPT)&&plainNearest(m)){
                var nearest=template("bestPoint");
                // Retain the target build's clamp implementation, including signed zero handling.
                for(var i:m.instructions)if(call(i,INVOKESTATIC,"net/minecraft/util/Mth","clamp","(DDD)D")){
                    for(var j:nearest.instructions)if(call(j,INVOKESTATIC,"java/lang/Math","clamp","(DDD)D"))
                        ((MethodInsnNode)j).owner="net/minecraft/util/Mth";
                    break;
                }
                body(m,nearest);
                target="final-vector-only";
            }
            if(target!=null){
                new Analyzer<>(new BasicVerifier()).analyze(node.name,m);
                sites.add("collision "+m.name+" "+target);
            }
        }
        for(var m:added){
            new Analyzer<>(new BasicVerifier()).analyze(node.name,m);
            node.methods.add(m);
        }
    }
}
