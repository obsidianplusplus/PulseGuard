package net.minecraft.world.level;
import net.minecraft.core.Direction;
/** Compiled against the actual server. Does not require or load any world. */
public final class Faces {
    public static int read(int omit,int cut){
        int h=1;
        for(Direction dir:Direction.Plane.HORIZONTAL){
            if(dir.ordinal()==omit)continue;
            if(dir.ordinal()==cut)break;
            h=31*h+dir.ordinal();
        }
        return h;
    }
}
