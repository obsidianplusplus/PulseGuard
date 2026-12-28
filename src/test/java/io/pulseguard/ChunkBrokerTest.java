package io.pulseguard;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import static io.pulseguard.ChunkBroker.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class ChunkBrokerTest {
    private static class ColdWorld extends WorldMock {
        int requests;
        boolean reject;
        CompletableFuture<Chunk> source;
        @Override public CompletableFuture<Chunk> getChunkAtAsync(int x, int z, boolean gen) {
            assertFalse(gen);
            requests++;
            if (reject) throw new IllegalStateException("test read rejected");
            return source = new CompletableFuture<>();
        }
    }
    private ServerMock server;
    private ColdWorld world;
    private ChunkBroker broker;
    private static final String[] TRAVEL = {"travel", "cold", "-310", "90", "509"};

    private ColdWorld world(String name) {
        ColdWorld w = new ColdWorld();
        w.setName(name);
        server.addWorld(w);
        return w;
    }

    @BeforeEach void setup() {
        server = MockBukkit.mock();
        world = world("cold");
        broker = new ChunkBroker();
    }
    @AfterEach void teardown() {
        broker.close();
        MockBukkit.unmock();
    }

    @Test void  sixtyFourColdClientsHaveOnePaperSubmissionAndOneOutcomeEach() {
        var pending=new java.util.ArrayList<CompletableFuture<ChunkBroker.Result>>();
        for(int i=0;i<64;i++)pending.add(broker.prepare(world,-66,123));
        assertEquals(1,world.requests);
        world.source.complete(world.getChunkAt(-66,123));
        broker.tick();
        for(var f:pending)assertEquals(READY,f.getNow(null));
        assertEquals(1,world.requests);
    }
    @Test void duplicateColdReadAndLoadedShortcut() {
        var a = broker.prepare(world, -20, 31);
        var b = broker.prepare(world, -20, 31);
        var c = broker.prepare(world, -20, 31);
        assertNotSame(a,b);
        assertEquals(1, world.requests);
        c.cancel(false);
        world.source.complete(world.getChunkAt(-20,31));
        assertFalse(a.isDone());
        broker.tick();
        assertEquals(READY, a.getNow(null));
        assertEquals(READY, b.getNow(null));
        assertTrue(c.isCancelled());
        assertEquals(READY, broker.prepare(world,-20,31).getNow(null));
        assertEquals(1, world.requests);
        assertTrue(broker.summary().contains("合并 2"));
    }

    @Test void unloadIsolatedFromOtherWorldReentryAndClose() {
        var other = world("other");
        var a = broker.prepare(world, 50, 27);
        var b = broker.prepare(other, 50, 27);
        var reentrant = a.thenCompose(ignored -> broker.prepare(world, 50, 28));
        broker.unload(world.getUID());
        assertEquals(UNLOADED, a.getNow(null));
        assertEquals(UNLOADED, reentrant.getNow(null));
        assertFalse(b.isDone());
        broker.close();
        assertEquals(CLOSED, b.getNow(null));
        assertEquals(CLOSED, broker.prepare(other, 50, 27).getNow(null));
        assertFalse(other.source.isCancelled());
    }

    @Test void timeoutIgnoresStaleCompletion() {
        var a = broker.prepare(world, -40, 31);
        var late = world.source;
        for (int i=0;i<ChunkBroker.TIMEOUT;i++) broker.tick();
        assertEquals(TIMEOUT, a.getNow(null));
        var b = broker.prepare(world, -40, 31);
        late.complete(world.getChunkAt(-40,31));
        broker.tick();
        assertFalse(b.isDone());
        world.source.complete(null);
        broker.tick();
        assertEquals(UNAVAILABLE,b.getNow(null));
    }

    @Test void handlesFailureAndWrongChunk() {
        world.reject = true;
        assertEquals(FAILED,broker.prepare(world,35,50).getNow(null));
        world.reject = false;
        var a = broker.prepare(world,35,50);
        world.source.completeExceptionally(new IllegalArgumentException());
        broker.tick();
        assertEquals(FAILED, a.getNow(null));
        var b = broker.prepare(world,35,50);
        world.source.complete(world.getChunkAt(34,50));
        broker.tick();
        assertEquals(FAILED, b.getNow(null));
        assertEquals(3, world.requests);
    }

    @Test void boundsAndWaiterCapacity() {
        assertEquals(OUTSIDE,broker.prepare(world,Integer.MAX_VALUE,0).getNow(null));
        assertEquals(OUTSIDE,broker.prepare(world,0,Integer.MIN_VALUE).getNow(null));
        for (int i=0;i<ChunkBroker.MAX_READS;i++) assertFalse(broker.prepare(world,100+i,32).isDone());
        assertEquals(BUSY,broker.prepare(world,500,32).getNow(null));
        for (int i=1;i<ChunkBroker.MAX_WAITERS;i++) assertFalse(broker.prepare(world,100,32).isDone());
        assertEquals(BUSY,broker.prepare(world,100,32).getNow(null));
        assertEquals(ChunkBroker.MAX_READS, world.requests);
    }

    @Test void rejectsAsyncCallBeforeWorldAccess() {
        var a = CompletableFuture.supplyAsync(() -> broker.prepare(world, 40, 40));
        assertInstanceOf(IllegalStateException.class,assertThrows(CompletionException.class,a::join).getCause());
        assertEquals(0, world.requests);
    }

    @Test void callbackCanRequestAnotherRead() {
        var a = broker.prepare(world, -20, 31);
        var b = a.thenCompose(ignored -> broker.prepare(world, 90, 99));
        world.source.complete(null);
        broker.tick();
        assertFalse(b.isDone());
        assertEquals(2,world.requests);
        world.source.complete(world.getChunkAt(90,99));
        broker.tick();
        assertEquals(READY,b.getNow(null));
    }

    @Test void borderRecheckedAfterLoad() {
        var a = broker.prepare(world, -20, 31);
        world.getWorldBorder().setSize(50);
        world.source.complete(world.getChunkAt(-20,31));
        broker.tick();
        assertEquals(OUTSIDE,a.getNow(null));
        assertEquals(OUTSIDE,broker.prepare(world,-20,31).getNow(null));
    }

    private PlayerMock staff() {
        PlayerMock p = server.addPlayer("Admin");
        p.setLocation(new Location(world,0.5,70,0.5));
        p.addAttachment(MockBukkit.createMockPlugin(),"pulseguard.admin",true);
        return p;
    }
    private void landing(Material floor) {
        var chunk = world.getChunkAt(-20,31);
        world.getBlockAt(-310,89,509).setType(floor);
        world.getBlockAt(-310,90,509).setType(Material.AIR);
        world.getBlockAt(-310,91,509).setType(Material.AIR);
        world.source.complete(chunk);
    }

    @Test void travelOnReadyAtExactBlock() {
        var p = staff();
        broker.command(p,TRAVEL);
        assertEquals(1,world.requests);
        landing(Material.STONE);
        broker.tick();
        assertEquals(-309.5, p.getLocation().getX());
        assertEquals(90, p.getLocation().getY());
        assertEquals(509.5, p.getLocation().getZ());
    }

    @Test void respectsCancellationOnce() {
        var p = staff();
        var before = p.getLocation();
        var events = new AtomicInteger();
        var cause = new AtomicReference<PlayerTeleportEvent.TeleportCause>();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler public void teleport(PlayerTeleportEvent event) {
                cause.set(event.getCause());
                events.incrementAndGet();
                event.setCancelled(true);
            }
        }, MockBukkit.createMockPlugin());
        broker.command(p,TRAVEL);
        landing(Material.STONE);
        broker.tick(); broker.tick();
        assertEquals(before, p.getLocation());
        assertEquals(1,events.get());
        assertEquals(PlayerTeleportEvent.TeleportCause.COMMAND,cause.get());
    }

    @Test void movementInvalidatesEvenWhenReturningLater() {
        var p = staff();
        var before = p.getLocation();
        broker.command(p,TRAVEL);
        p.setLocation(before.clone().add(1,0,0));
        broker.tick();
        p.setLocation(before);
        landing(Material.STONE);
        broker.tick();
        assertEquals(before,p.getLocation());
    }

    @Test void rejectsHazardsNoSearchOrFallback() {
        var p = staff();
        var before = p.getLocation();
        broker.command(p,TRAVEL);
        landing(Material.MAGMA_BLOCK);
        broker.tick();
        assertEquals(before,p.getLocation());
        world.getBlockAt(-310,89,509).setType(Material.STONE);
        world.getBlockAt(-310,91,509).setType(Material.STONE);
        broker.command(p,TRAVEL);
        broker.tick();
        assertEquals(before,p.getLocation());
        assertEquals(1,world.requests);
    }

    @Test void cancelledWaitersReleaseSlotsWithoutRepeatingTheRead(){
        var cancelled=new java.util.ArrayList<CompletableFuture<ChunkBroker.Result>>();
        for(int i=0;i<64;i++)cancelled.add(broker.prepare(world,10,-37));
        for(var waiter:cancelled)assertTrue(waiter.cancel(false));
        var replacement=broker.prepare(world,10,-37);
        assertFalse(replacement.isDone());
        assertEquals(1,world.requests);
        world.source.complete(world.getChunkAt(10,-37));
        broker.tick();
        assertEquals(READY,replacement.getNow(null));
        assertTrue(cancelled.stream().allMatch(CompletableFuture::isCancelled));
    }
    @Test void cancelledOnlyReadRetiresAfterCompletion(){
        var f=broker.prepare(world,10,-37);
        f.cancel(false);broker.tick();
        assertFalse(world.source.isCancelled());
        world.source.completeExceptionally(new RuntimeException());
        broker.tick();
        assertTrue(broker.summary().contains("在途 0"));
    }
}
