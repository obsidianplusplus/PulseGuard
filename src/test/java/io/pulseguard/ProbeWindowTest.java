package io.pulseguard;

import io.pulseguard.Pregenerator.Area;
import io.pulseguard.Pregenerator.Point;
import io.pulseguard.Pregenerator.Queue;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProbeWindowTest {
    private static final Area A=new Area(new UUID(12,34),"unit",-32,-1,8);
    private static final RegionWalk WALK=new RegionWalk(A);
    private enum Status { GENERATED, NOT_GENERATED, OUTDATED, PARTIAL }

    private static class Access implements GenerationProbe.Access {
        boolean supported=true;
        Set<Point> existing=new HashSet<>();
        List<Point> probed=new ArrayList<>(), submitted=new ArrayList<>();
        List<CompletableFuture<?>> states=new ArrayList<>();
        Function<Point,CompletableFuture<?>> query=p->new CompletableFuture<Status>();
        CompletableFuture<Object> loading;

        public boolean supportsState(){return supported;}
        public boolean loaded(Point p){return existing.contains(p);}
        public CompletableFuture<?> state(Point p){
            probed.add(p);
            var result=query.apply(p);
            states.add(result);
            return result;
        }
        public CompletableFuture<?> load(Point p){
            assertTrue(loading==null||loading.isDone(),"only one actual load at a time");
            submitted.add(p);
            return loading=new CompletableFuture<>();
        }
        @SuppressWarnings("unchecked")
        void complete(int i,Status value){((CompletableFuture<Status>)states.get(i)).complete(value);}
    }

    private static Queue region() {
        Queue q=new Queue(()->0L);
        assertTrue(q.start(A,true));
        return q;
    }

    static void drive(Queue q,Access io) {
        int before=io.probed.size();
        Point p=q.advance(true);
        if(p!=null)q.dispatch(p,io);
        assertTrue(io.probed.size()-before<=ProbeWindow.CAPACITY);
    }

    @Test void windowExpandsOnStreakThenShrinksAndResetsPerTask() {
        ProbeWindow w=new ProbeWindow();
        w.reset(true);
        assertEquals(2,w.target());
        for(int i=0;i<20;i++)w.resolved(true);
        assertEquals(8,w.target());
        w.resolved(false);assertEquals(4,w.target());
        for(int i=0;i<10;i++)w.resolved(false);
        assertEquals(1,w.target());
        w.reset(false);
        for(int i=0;i<20;i++)w.resolved(true);
        assertEquals(1,w.target());
        w.reset(true);
        assertEquals(2,w.target());
    }

    @Test void strictOrderingNeverSkipsAnUnresolvedHeadAndNeverPersistsPrefetch() {
        Queue q=region(); Access io=new Access();
        drive(q,io);
        assertEquals(List.of(WALK.at(0),WALK.at(1)),io.probed);
        io.complete(1,Status.GENERATED);
        drive(q,io);
        assertEquals(0,q.snapshot().completed());
        io.complete(0,Status.PARTIAL);
        drive(q,io);
        assertEquals(List.of(WALK.at(0)),io.submitted);
        for(int i=0;i<16;i++)drive(q,io);
        assertEquals(0,q.snapshot().completed());
        io.loading.complete("ok");drive(q,io);
        assertEquals(2,q.snapshot().completed());
        var recovered=new Queue(()->0L);
        assertTrue(recovered.from(q.snapshot(),"again"));
        assertNull(recovered.advance(true));
        recovered.pause(false);
        assertEquals(WALK.at(2),recovered.advance(true));
    }

    @Test void delayedFullMapFinishesInOrderWithBoundedConcurrentReadsAndNoLoad() {
        Queue q=region(); Access io=new Access();
        int ticks=0,peak=0,last=0;
        while(!q.status().contains("已完成")&&ticks++<A.total()){
            int before=io.states.size();
            drive(q,io);
            int pending=io.states.size()-before;
            peak=Math.max(peak,pending);
            int committed=q.status().contains("已完成")?A.total():q.snapshot().completed();
            assertTrue(committed-last<=8);
            last=committed;
            assertTrue(io.states.size()-committed<=8);
            for(int j=io.states.size()-1;j>=before;j--)io.complete(j,Status.GENERATED);
        }
        assertEquals(A.total(),last);
        assertTrue(ticks<A.total()/3);
        assertEquals(8,peak);
        assertTrue(io.submitted.isEmpty());
        assertEquals(A.total(),io.probed.size());
        for(int i=0;i<A.total();i++)assertEquals(WALK.at(i),io.probed.get(i));
        System.out.println("Synthetic region. targets="+A.total()+" ticks="+ticks+" peak="+peak+" loads=0");
    }

    @Test void mixedCoverageGeneratesOnlyHolesAndNeverAcceleratesSubmissionCadence() {
        Queue q=region(); Access io=new Access();
        Map<Point,Status> map=new HashMap<>();
        List<Point> wanted=new ArrayList<>();
        for(int i=0;i<A.total();i++){
            var p=WALK.at(i);
            if(i%11==0)io.existing.add(p);
            else if(i%3==0){wanted.add(p);map.put(p,Status.values()[1+i%5%3]);}
            else map.put(p,Status.GENERATED);
        }
        io.query=p->CompletableFuture.completedFuture(map.get(p));
        int prev=-4;
        for(int tick=0;tick<2000&&!q.status().contains("已完成");tick++){
            int sent=io.submitted.size();
            drive(q,io);
            if(io.submitted.size()>sent){
                assertTrue(tick-prev>=4);prev=tick;
                io.loading.complete("ok");
            }
        }
        assertTrue(q.status().contains("已完成"));
        assertEquals(wanted,io.submitted);
        assertEquals(map.size(),io.probed.size());
        assertEquals(map.keySet(),new HashSet<>(io.probed));
    }

    @Test void softBudgetDefersTheNextProbeWithoutAnAccidentalLoad(){
        AtomicLong n=new AtomicLong();
        Queue q=new Queue(()->n.getAndAdd(Queue.BUDGET_NS+1));
        assertTrue(q.start(A,true));
        var io=new Access();
        io.query=p->CompletableFuture.completedFuture(Status.GENERATED);
        for(int i=0;i<8;i++){drive(q,io);assertEquals(i+1,q.snapshot().completed());}
        assertEquals(8,io.probed.size());
        assertTrue(io.submitted.isEmpty());
    }

    @Test void timeoutNeverWaitsOnMainThreadAndLateSuccessCannotOverwriteProgress(){
        Queue q=region(); Access io=new Access();
        drive(q,io);
        io.complete(1,Status.GENERATED);
        for(int i=1;i<ProbeWindow.TIMEOUT;i++)drive(q,io);
        assertTrue(io.submitted.isEmpty());
        drive(q,io);
        assertEquals(List.of(WALK.at(0)),io.submitted);
        assertTrue(q.status().contains("回退"));
        io.complete(0,Status.GENERATED);
        drive(q,io);
        assertEquals(0,q.snapshot().completed());
        io.loading.complete("ok");
        for(int i=0;i<3;i++)drive(q,io);
        assertEquals(2,q.snapshot().completed());
        assertEquals(List.of(WALK.at(0),WALK.at(2)),io.submitted);
        assertEquals(2,io.probed.size());
    }

    @Test void pausedAndUnsafeNeverIssueWorkAndNegativeProbeRechecksLoadedState(){
        Queue q=region(); Access io=new Access();
        drive(q,io);
        q.pause(true);
        io.complete(0,Status.OUTDATED);
        drive(q,io);
        q.pause(false);assertNull(q.advance(false));
        assertTrue(io.submitted.isEmpty());
        assertEquals(2,io.states.size());
        io.existing.add(WALK.at(0));
        drive(q,io);
        assertEquals(1,q.snapshot().completed());
        assertTrue(io.submitted.isEmpty());
    }

    @Test void failedCancelledOrMissingMetadataAlwaysLoadsHeadAndPreservesOrder(){
        for(int i=0;i<4;i++){
            Queue q=region(); Access io=new Access();
            final int kind=i;
            io.query=p->switch(kind){
                case 0 -> CompletableFuture.failedFuture(new IllegalStateException());
                case 1 -> {var f=new CompletableFuture<>();f.cancel(false);yield f;}
                case 2 -> null;
                default -> throw new IllegalStateException("unsupported");
            };
            drive(q,io);
            assertEquals(List.of(WALK.at(0)),io.submitted);
            assertEquals(0,q.snapshot().completed());
            assertTrue(q.status().contains("回退"));
        }
    }

    @Test void oldApiAndFreshModeNeverAskForGenerationState(){
        for(boolean fresh:new boolean[]{true,false}){
            Queue q=new Queue(()->0L);q.start(A,true,fresh);
            Access io=new Access();io.supported=fresh;
            for(int i=0;i<9;i++)io.existing.add(WALK.at(i));
            drive(q,io);assertEquals(8,q.snapshot().completed());
            drive(q,io);
            assertEquals(List.of(WALK.at(9)),io.submitted);
            assertTrue(io.probed.isEmpty());
        }
    }

    @Test void ringModeHasOnlyOnePendingStateEvenAfterSuccessfulProbes(){
        Queue q=new Queue(()->0L);q.start(A); Access io=new Access();
        for(int i=0;i<16;i++){
            drive(q,io);assertEquals(i+1,io.states.size());
            assertEquals(A.at(i),io.probed.get(i));io.complete(i,Status.GENERATED);
        }
    }

    @Test void discardSpeculativeResultsWithoutCancellingServerOwnedFutures(){
        for(int i=0;i<3;i++){
            Queue q=region(); Access io=new Access();drive(q,io);
            if(i==0)q.unload(A.id());else if(i==1)q.close();else q.stop("stopped");
            assertFalse(io.states.get(0).isCancelled());
            assertFalse(io.states.get(1).isCancelled());
            io.complete(1,Status.GENERATED);io.complete(0,Status.GENERATED);
            assertNull(q.advance(true));
            if(i!=1){
                assertTrue(q.start(A,true));assertEquals(WALK.at(0),q.advance(true));
            } else assertFalse(q.start(A,true));
        }
    }
}
