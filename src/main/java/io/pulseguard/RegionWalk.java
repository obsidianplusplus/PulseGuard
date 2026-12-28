package io.pulseguard;

/** Deterministic region-major traversal. One 32 x 32 Hilbert lookup, clipped at exact task edges. */
final class RegionWalk {
    private static final int[] ORDER=hilbert();
    private final int[] ends;
    private final short[][] clipped;
    private final int minRX,minRZ,columns;
    private int lastTile;
    RegionWalk(Pregenerator.Area a){
        int minX=a.x()-a.radius(),minZ=a.z()-a.radius();
        int maxX=a.x()+a.radius(),maxZ=a.z()+a.radius();
        minRX=minX>>5;minRZ=minZ>>5;
        columns=(maxX>>5)-minRX+1;
        ends=new int[columns*((maxZ>>5)-minRZ+1)];
        clipped=new short[ends.length][];
        int reach=a.radius()*a.radius(),hole=a.inner()<0?-1:a.inner()*a.inner();
        int end=0;
        short[] scratch=null;
        for(int tile=0;tile<ends.length;tile++){
            int bx=(minRX+tile%columns)<<5,bz=(minRZ+tile/columns)<<5;
            int nx=Math.max(0,Math.max(bx-a.x(),a.x()-bx-31));
            int nz=Math.max(0,Math.max(bz-a.z(),a.z()-bz-31));
            int fx=Math.max(a.x()-bx,bx+31-a.x()),fz=Math.max(a.z()-bz,bz+31-a.z());
            int near=nx*nx+nz*nz,far=fx*fx+fz*fz;
            if(a.round() && (near>reach || far<=hole)){
                ends[tile]=end;
                continue;
            }
            if(a.round()?far<=reach && near>hole:fx<=a.radius() && fz<=a.radius()){
                ends[tile]=end+=1024; // shared complete Hilbert tile
                continue;
            }
            if(scratch==null)scratch=new short[1024];
            int len=0;
            for(int code:ORDER){
                int x=bx+(code&31),z=bz+(code>>5);
                if(x>=minX&&x<=maxX&&z>=minZ&&z<=maxZ&&a.includes(x,z))scratch[len++]=(short)code;
            }
            if(len>0)clipped[tile]=java.util.Arrays.copyOf(scratch,len);
            ends[tile]=end+=len;
        }
        if(end!=a.total())throw new IllegalStateException("范围计算失败");
    }
    int storedPositions(){
        int n=0;for(short[] a:clipped)if(a!=null)n+=a.length;
        return n;
    }
    Pregenerator.Point at(int index){
        java.util.Objects.checkIndex(index,ends[ends.length-1]);
        int tile=lastTile;
        if(index>=ends[tile] || (tile>0&&index<ends[tile-1])){
            int lo=0,hi=ends.length-1;
            while(lo<hi){
                int mid=(lo+hi)>>>1;
                if(ends[mid]<=index)lo=mid+1;
                else hi=mid;
            }
            tile=lastTile=lo;
        }
        int local=index-(tile==0?0:ends[tile-1]);
        int code=clipped[tile]==null?ORDER[local]:clipped[tile][local];
        return new Pregenerator.Point(((minRX+tile%columns)<<5)+(code&31),
                ((minRZ+tile/columns)<<5)+(code>>5));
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
