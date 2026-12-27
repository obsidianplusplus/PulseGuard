package io.pulseguard;

/** A severe microburst can arrive well before a 200-tick sample. */
final class BurstFuse {
    private final boolean[] ring=new boolean[20];
    private final int threshold, quorum, hold;
    private int at,count,remaining;
    private long trips;
    BurstFuse(int threshold,int quorum,int hold){
        this.threshold=threshold;this.quorum=quorum;this.hold=hold;
    }
    boolean update(double ms) {
        if(threshold==0)return false;
        if(ring[at])count--;
        ring[at]=Double.isFinite(ms) && ms>=threshold;
        if(ring[at])count++;
        at=(at+1)%ring.length;
        boolean entered=false;
        if(count>=quorum) {
            if(remaining==0){trips++;entered=true;}
            remaining=hold;
        } else if(remaining>0)remaining--;
        return entered;
    }
    boolean active(){return remaining>0;}
    long trips(){return trips;}
    String summary(){return threshold==0?"快速保护已关闭":"快速保护 "+(active()?"生效中 · "+remaining+" tick":"待命")+"  触发 "+trips+" 次";}
}
