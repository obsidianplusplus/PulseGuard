package io.pulseguard;

import java.util.Arrays;

/** Main thread. One rolling window and one scratch area, no allocation per tick. */
final class Governor {
    enum Band { NORMAL, BUSY, CRITICAL }
    record Sample(long ticks, double average, double p95, double peak, int late, Band band) { }
    private final double[] ring = new double[200], sorted = new double[200];
    private final double low, busy, critical;
    private final int enter, exit;
    private int index, up, down, cooldown;
    private long ticks;
    private Band band = Band.NORMAL;
    private Sample sample;
    Governor(double low, double busy, double critical, int enter, int exit) {
        this.low = low; this.busy = busy; this.critical = critical;
        this.enter = enter; this.exit = exit;
    }
    Band band() { return band; }
    Sample sample() { return sample; }
    double p99() { return sorted[197]; }
    boolean safeToGenerate() {
        return sample != null && cooldown == 0 && band == Band.NORMAL
                && sample.average <= low && sample.p95 < busy;
    }
    boolean record(double ms) {
        if (!Double.isFinite(ms) || ms < 0) return false;
        if (ms >= busy) cooldown = 40;
        else if (cooldown > 0) cooldown--;
        ring[index] = Math.min(ms,60000);
        index = (index+1)%ring.length;
        if (++ticks < ring.length || ticks%100 != 0) return false;
        double total=0;
        int late=0;
        for (double v : ring) { total+=v; if (v>50) late++; }
        System.arraycopy(ring,0,sorted,0,ring.length);
        Arrays.sort(sorted);
        double average = total/ring.length;
        double p95 = sorted[189];
        // A single long GC stall cannot by itself promote the server.
        boolean sustained = p95 >= busy && (average >= busy || p95 >= critical);
        boolean severe = p95 >= critical && (average >= critical || p95 >= critical*1.5);
        boolean raise = band == Band.NORMAL ? sustained : band == Band.BUSY && severe;
        boolean relax = band == Band.CRITICAL ? average < busy && p95 < critical :
                band == Band.BUSY && average <= low && p95 < busy;
        up = raise ? up+1 : 0;
        down = relax ? down+1 : 0;
        if (up >= enter) {
            band = band == Band.NORMAL ? Band.BUSY : Band.CRITICAL;
            up = down = 0;
        } else if (down >= exit) {
            band = band == Band.CRITICAL ? Band.BUSY : Band.NORMAL;
            up = down = 0;
        }
        sample = new Sample(ticks,average,p95,sorted[199],late,band);
        return true;
    }
}
