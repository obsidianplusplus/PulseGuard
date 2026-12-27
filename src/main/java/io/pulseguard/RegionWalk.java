package io.pulseguard;

/** Deterministic region-major traversal. One 32 x 32 Hilbert lookup, clipped at exact task edges. */
final class RegionWalk {
    private static final int[] ORDER=hilbert();
    private final int[] offsets;
    private final int minX,minZ;
    RegionWalk(Pregenerator.Area a){
        offsets=new int[a.total()];
        minX=a.x()-a.radius();minZ=a.z()-a.radius();
        int maxX=a.x()+a.radius(),maxZ=a.z()+a.radius(),i=0;
        for(int rz=minZ>>5;rz<=(maxZ>>5);rz++)for(int rx=minX>>5;rx<=(maxX>>5);rx++){
            for(int code:ORDER){
                int x=(rx<<5)+(code&31),z=(rz<<5)+(code>>5);
                if(x>=minX&&x<=maxX&&z>=minZ&&z<=maxZ&&a.includes(x,z))
                    offsets[i++]=(x-minX)|((z-minZ)<<9);
            }
        }
        if(i!=offsets.length)throw new IllegalStateException("范围计算失败");
    }
    Pregenerator.Point at(int index){
        int key=offsets[index];
        return new Pregenerator.Point(minX+(key&511),minZ+(key>>>9));
    }
    private static int[] hilbert(){
        int[] map=new int[1024];
        for(int distance=0;distance<1024;distance++){
            int t=distance,x=0,z=0;
            for(int edge=1;edge<32;edge*=2,t>>=2){
                int rx=(t>>1)&1,rz=(t^rx)&1;
                if(rz==0){
                    int old=x;
                    x=rx==0?z:edge-1-z;
                    z=rx==0?old:edge-1-old;
                }
                x+=edge*rx;z+=edge*rz;
            }
            map[distance]=x|(z<<5);
        }
        return map;
    }
}
