package io.pulseguard.core;
import java.nio.file.*;
public class VerifyFaces extends ClassLoader {
    Class<?> define(byte[] b){return defineClass(null,b,0,b.length);}
    public static void main(String[] args)throws Exception{
        String n="net/minecraft/world/level/Faces";
        byte[] src=Files.readAllBytes(Path.of(args[0],n+".class"));
        var p=Edits.patch(n,src);
        if(p==null||p.count("plane")!=1)throw new AssertionError();
        var raw=new VerifyFaces().define(src).getMethod("read",int.class,int.class);
        var changed=new VerifyFaces().define(p.bytes()).getMethod("read",int.class,int.class);
        for(int omit=-1;omit<=5;omit++)for(int cut=-1;cut<=5;cut++){
            if(!raw.invoke(null,omit,cut).equals(changed.invoke(null,omit,cut)))throw new AssertionError();
        }
        System.out.println("real Direction.Plane.HORIZONTAL and Guava: 49 ordered comparisons PASS");
    }
}
