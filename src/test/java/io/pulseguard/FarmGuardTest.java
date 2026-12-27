package io.pulseguard;

import com.destroystokyo.paper.event.entity.EntityPathfindEvent;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Mob;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityBreedEvent;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.CowMock;
import org.mockbukkit.mockbukkit.entity.VillagerMock;

import static org.junit.jupiter.api.Assertions.*;

class FarmGuardTest {
    private ServerMock server;
    private World world;
    private FarmGuard guard;
    private CowMock a,b;
    private long tick;
    private CowMock cow(int i) {
        CowMock m=new CowMock(server,new UUID(0,i)) {
            @Override public boolean isInLava() { return false; } // absent in MockBukkit
        };
        m.setLocation(new Location(world,-1,67,1));
        return m;
    }
    private static final class Trader extends VillagerMock {
        boolean trading;
        Trader(ServerMock server,int i) { super(server,new UUID(0,i)); }
        @Override public boolean isInLava() { return false; }
        @Override public boolean isTrading() { return trading; }
    }
    @BeforeEach void setup() {
        server=MockBukkit.mock();
        world=server.addSimpleWorld("pasture");
        a=cow(1); b=cow(2);
        var y=new YamlConfiguration();
        y.set("farm.livestock-density",2);
        y.set("farm.villager-density",2);
        y.set("farm.natural-limit",1);
        y.set("farm.spawner-limit",1);
        y.set("farm.breeding-limit",1);
        y.set("farm.budget-micros",10000);
        guard=new FarmGuard(y,Set.of());
    }
    @AfterEach void done() { MockBukkit.unmock(); }
    private boolean path(Mob m,boolean adaptive) {
        guard.tick(++tick,Governor.Band.CRITICAL,adaptive);
        var e=new EntityPathfindEvent(m,new Location(world,-4,67,1),null);
        guard.path(e);
        return e.isCancelled();
    }
    private boolean spawn(SpawnReason reason) {
        guard.tick(++tick,Governor.Band.CRITICAL,true);
        var e=new CreatureSpawnEvent(cow(3),reason);
        guard.spawn(e);
        return e.isCancelled();
    }
    private boolean breed(Mob breeder) {
        guard.tick(++tick,Governor.Band.CRITICAL,true);
        var e=new EntityBreedEvent(cow(4),a,b,breeder,null,0);
        guard.breed(e);
        return e.isCancelled();
    }
    @Test void denseSectionOnlyThrottlesRepeatsAndRespectsExclusions() {
        assertFalse(path(a,true));
        assertFalse(path(a,true));
        assertFalse(path(b,true));
        assertTrue(path(b,true));
        assertFalse(path(b,false));
        assertFalse(path(b,true));
        b.addScoreboardTag("custom");
        assertFalse(path(b,true));
        guard.unload(world.getUID());
        assertFalse(path(a,true));
        assertFalse(path(a,true));
    }
    @Test void optionalQuotasUseDifferentReasonsAndDoNotAffectEggs() {
        path(a,false);
        path(b,false);
        assertFalse(spawn(SpawnReason.NATURAL));
        assertTrue(spawn(SpawnReason.NATURAL));
        assertFalse(spawn(SpawnReason.SPAWNER));
        assertTrue(spawn(SpawnReason.SPAWNER));
        assertFalse(spawn(SpawnReason.SPAWNER_EGG));
        assertFalse(breed(null));
        assertTrue(breed(null));
        assertFalse(breed(b));
    }
    @Test void tradingVillagerIsProtectedEvenInDenseSection() {
        Trader one=new Trader(server,1), two=new Trader(server,2);
        one.setLocation(a.getLocation());
        two.setLocation(a.getLocation());
        assertFalse(path(one,true));
        assertFalse(path(two,true));
        assertTrue(path(two,true));
        two.trading=true;
        assertFalse(path(two,true));
        assertFalse(path(a,true));
        assertFalse(path(a,true)); // village and livestock are independent
    }
}
