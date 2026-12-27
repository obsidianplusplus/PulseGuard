import java.util.*;
import java.io.*;
import java.nio.file.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.*;
/** Run against actual Paper classes twice in separate JVMs, without and with Core. Compare output bytes. */
public final class GeometryProbe{
    static void write(DataOutputStream out,Optional<Vec3> point)throws IOException{
        out.writeBoolean(point.isPresent());
        if(point.isEmpty())return;
        Vec3 p=point.get();
        out.writeLong(Double.doubleToRawLongBits(p.x));
        out.writeLong(Double.doubleToRawLongBits(p.y));
        out.writeLong(Double.doubleToRawLongBits(p.z));
    }
    static Vec3 random(Random r){
        return new Vec3(r.nextDouble()*6-3,r.nextDouble()*6-3,r.nextDouble()*6-3);
    }
    public static void main(String[] args)throws Exception{
        var r=new Random(613272);
        var boxes=List.of(new AABB(-0.5,0,-0.25,0.5,1,0.25),new AABB(-2,-2,-2,-1,-1,-1),new AABB(1,1,1,2,2,2));
        var shape=Shapes.or(Shapes.create(boxes.get(0)),Shapes.create(boxes.get(1)),Shapes.create(boxes.get(2)));
        double[] special={-0.0,+0.0,1.0E-7,-1.0E-7,Math.nextUp(1.0E-7),Math.nextDown(-1.0E-7),1.0,-1.0,0.5,-0.5,Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY};
        int sweeps=0,clips=0,nearest=0;
        try(var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[0]))))){
            for(int i=0;i<100000;i++){
                var a=random(r);var b=random(r);
                if(i<2197)a=new Vec3(special[i%13],special[(i/13)%13],special[i/169]);
                var box=boxes.get(i%boxes.size());
                var clip=box.clip(a,b);
                write(out,clip);if(clip.isPresent())clips++;
                var moving=new AABB(a.x-0.1,a.y-0.1,a.z-0.1,a.x+0.1,a.y+0.1,a.z+0.1);
                boolean hit=moving.collidedAlongVector(b,boxes);
                out.writeBoolean(hit);
                if(hit)sweeps++;
                var point=shape.closestPointTo(a);
                write(out,point);if(point.isPresent())nearest++;
            }
        }
        System.out.println("GeometryProbe rows=100000 clips="+clips+" sweeps="+sweeps+" nearest="+nearest);
    }
}
