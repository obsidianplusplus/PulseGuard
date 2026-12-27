package io.pulseguard.core;

import java.util.*;
import java.io.*;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;
import static io.pulseguard.core.CollisionPass.*;

public class CollisionPassTest {
    public static class P {
        public double x,y,z;
        public static int created;
        public P(double x,double y,double z){this.x=x;this.y=y;this.z=z;created++;}
        public double distanceToSqr(double a,double b,double c){
            double dx=x-a,dy=y-b,dz=z-c;
            return dx*dx+dy*dy+dz*dz;
        }
    }
    public static class Bounds {
        public double minX,minY,minZ,maxX,maxY,maxZ;
        public Bounds(double x){
            minX=x;maxX=x+1;
            minY=minZ=-1;maxY=maxZ=1;
        }
        public static Direction clipPoint(double[] best,Direction old,double a,double b,double c,
                double face,double lo,double hi,double bottom,double top,Direction next,double x,double y,double z){
            double t=(face-x)/a;
            double iy=y+t*b,iz=z+t*c;
            if(0<t&&t<best[0]&&lo-1.0E-7<iy&&iy<hi+1.0E-7&&bottom-1.0E-7<iz&&iz<top+1.0E-7){
                best[0]=t;return next;
            }
            return old;
        }
        public Optional<P> clip(P start,P end){return Optional.of(start);}
        public boolean collidedAlongVector(P start,List<P> ends){return clip(start,ends.get(0)).isPresent();}
    }
    public static class Custom extends Bounds {
        public Custom(){super(1);}
        @Override public Optional<P> clip(P a,P b){return Optional.of(b);}
    }
    public static class Volume {
        public boolean isEmpty;
        public List<Bounds> boxes;
        public List<Bounds> toAabbs(){return boxes;}
        public Optional<P> closestPointTo(P p){
            if(isEmpty)return Optional.empty();
            P answer=null;
            double nearest=Double.MAX_VALUE;
            List<Bounds> a=toAabbs();
            for(int i=0,n=a.size();i<n;i++){
                Bounds box=a.get(i);
                double x=Math.clamp(p.x,box.minX,box.maxX);
                double y=Math.clamp(p.y,box.minY,box.maxY);
                double z=Math.clamp(p.z,box.minZ,box.maxZ);
                double dist=p.distanceToSqr(x,y,z);
                if(dist<nearest){answer=new P(x,y,z);nearest=dist;}
            }
            return Optional.ofNullable(answer);
        }
    }
    static String renamed(String t) {
        return t.replace(Type.getInternalName(Bounds.class),BOX)
                .replace(Type.getInternalName(P.class),VEC)
                .replace(Type.getInternalName(Volume.class),SHAPE)
                .replace(Type.getInternalName(Custom.class),BOX+"Derived");
    }
    static ClassNode fixture(Class<?> type)throws Exception{
        ClassNode node=new ClassNode();
        try(var in=type.getResourceAsStream("/"+Type.getInternalName(type)+".class")){
            new ClassReader(in).accept(node,ClassReader.SKIP_DEBUG|ClassReader.EXPAND_FRAMES);
        }
        node.nestHostClass=null;node.innerClasses.clear();
        node.name=renamed(node.name);node.superName=renamed(node.superName);
        for(var field:node.fields){field.desc=renamed(field.desc);field.signature=null;}
        for(var m:node.methods){
            m.desc=renamed(m.desc);m.signature=null;
            for(var i:m.instructions){
                if(i instanceof MethodInsnNode c){c.owner=renamed(c.owner);c.desc=renamed(c.desc);}
                else if(i instanceof FieldInsnNode f){f.owner=renamed(f.owner);f.desc=renamed(f.desc);}
                else if(i instanceof TypeInsnNode t)t.desc=renamed(t.desc);
                else if(i instanceof FrameNode f){
                    if(f.stack!=null)f.stack.replaceAll(x->x instanceof String s?renamed(s):x);
                    if(f.local!=null)f.local.replaceAll(x->x instanceof String s?renamed(s):x);
                }
            }
        }
        return node;
    }

    static class Geometry extends ClassLoader {
        Class<?> vec,box,custom,shape;
        Geometry()throws Exception{
            super(CollisionPassTest.class.getClassLoader());
            vec=emit(P.class,0);box=emit(Bounds.class,2);custom=emit(Custom.class,0);shape=emit(Volume.class,1);
        }
        Class<?> emit(Class<?> type,int expected)throws Exception{
            ClassNode node=fixture(type);
            var sites=new ArrayList<String>();
            rewrite(node,sites);
            assertEquals(expected,sites.size());
            ClassWriter w=new ClassWriter(0);node.accept(w);
            byte[] b=w.toByteArray();
            return defineClass(null,b,0,b.length);
        }
        Object point(double x,double y,double z)throws Exception{
            return vec.getConstructor(double.class,double.class,double.class).newInstance(x,y,z);
        }
        Object box(double x)throws Exception{return box.getConstructor(double.class).newInstance(x);}
    }
    @Test void projectionRejectsTiesEndpointsAndNonFiniteCoordinates()throws Exception{
        var g=new Geometry();
        var method=Arrays.stream(g.box.getMethods()).filter(m->m.getName().equals("clipPoint")).findFirst().orElseThrow();
        double[] samples={0,1,-1,-0d,0.5,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NaN,
                Math.nextDown(1+1.0E-7),1+1.0E-7,Math.nextUp(1+1.0E-7)};
        for(double face:samples)for(double y:samples)for(double z:samples){
            double[] old={1};double[] now={1};
            var a=Bounds.clipPoint(old,Direction.EAST,1,0,0,face,-1,1,-1,1,Direction.WEST,0,y,z);
            var b=method.invoke(null,now,Direction.EAST,1d,0d,0d,face,-1d,1d,-1d,1d,Direction.WEST,0d,y,z);
            assertSame(a,b);assertArrayEquals(old,now);
        }
    }

    @Test void booleanSweepUsesEachAxisAndKeepsSubclassDispatch()throws Exception {
        var g=new Geometry();
        var sweep=g.box.getMethod("collidedAlongVector",g.vec,List.class);
        var cube=g.box(0);
        for(int axis=0;axis<3;axis++)for(int sign:new int[]{-1,1}){
            double[] p={0.5,0,0},q=p.clone();
            p[axis]+=sign*3;q[axis]-=sign*3;
            var a=g.point(p[0],p[1],p[2]);var b=g.point(q[0],q[1],q[2]);
            assertEquals(true,sweep.invoke(cube,a,List.of(b)));
            assertEquals(false,sweep.invoke(cube,a,List.of(a)));
        }
        var a=g.point(-1,0,0);
        var end=List.of(g.point(0,0,0));
        assertEquals(false,sweep.invoke(cube,a,end));
        assertEquals(true,sweep.invoke(g.custom.getConstructor().newInstance(),a,end));
        assertEquals(false,sweep.invoke(cube,a,List.of(g.point(2,Double.NaN,0))));
    }

    @Test void nearestCreatesOneWinnerAndBreaksTiesInInputOrder()throws Exception{
        var g=new Geometry();
        var p=g.point(0,0,0);
        var obj=g.shape.getConstructor().newInstance();
        var method=g.shape.getMethod("closestPointTo",g.vec);
        g.shape.getField("boxes").set(obj,List.of(g.box(8),g.box(3),g.box(2),g.box(-3)));
        g.vec.getField("created").setInt(null,0);
        var result=((Optional<?>)method.invoke(obj,p)).orElseThrow();
        assertEquals(2d,g.vec.getField("x").getDouble(result));
        assertEquals(1,g.vec.getField("created").getInt(null));
        assertEquals(Optional.empty(),method.invoke(obj,g.point(Double.NaN,0,0)));
        g.shape.getField("isEmpty").setBoolean(obj,true);
        assertEquals(Optional.empty(),method.invoke(obj,p));
    }

    @Test void unknownNameOrIncompleteGeometryIsNotPatched()throws Exception{
        var shape=fixture(Volume.class);
        shape.name="other/Shape";
        var sites=new ArrayList<String>();
        rewrite(shape,sites);
        shape.name=SHAPE;
        for(var m:shape.methods)for(var i:m.instructions)if(i instanceof MethodInsnNode call&&call.name.equals("clamp"))call.name="other";
        rewrite(shape,sites);
        assertTrue(sites.isEmpty());
    }
}
