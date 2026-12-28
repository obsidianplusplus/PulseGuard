package io.pulseguard;

import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.ArmorStandMock;
import static io.pulseguard.Decor.Action.*;
import static io.pulseguard.Decor.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class DecorBatchTest {
    private ServerMock server;
    private World world;

    private static final class Stand extends ArmorStandMock {
        boolean bubble, fail;
        int reads;

        Stand(ServerMock server, Location location, boolean bubble) {
            super(server, UUID.randomUUID());
            setLocation(location);
            this.bubble = bubble;
            setPersistent(true);
            setMarker(true);
            setInvulnerable(true);
            setGravity(false);
            setCanTick(true);
            addScoreboardTag("pulse.static");
        }

        @Override public boolean isInLava() { return false; }
        @Override public boolean isEmpty() { return true; }
        @Override public boolean isInsideVehicle() { return false; }
        @Override public boolean isInBubbleColumn() {
            reads++;
            if (fail) throw new IllegalStateException("block read failed");
            return bubble;
        }
    }

    @BeforeEach void setup() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("decor");
    }

    @AfterEach void cleanup() { MockBukkit.unmock(); }

    @Test void interleavedStacksMatchIndividualPreviewWithFourInsteadOf128Reads() {
        var cache = new Decor.BubbleCache(world, -1, -1);
        int baseline = 0, batched = 0, eligible = 0;
        for (int i = 0; i < 128; i++) {
            int cell = i % 4;
            var location = new Location(world, -0.25 - cell, 63.25 + (i / 4) * 0.01, -0.1);
            var stand = new Stand(server, location, cell % 2 == 0);
            var expected = Decor.apply(stand, PREVIEW);
            baseline += stand.reads;
            stand.reads = 0;
            var actual = Decor.apply(stand, PREVIEW, cache);
            assertEquals(expected, actual);
            if (actual == ELIGIBLE) eligible++;
            assertTrue(stand.canTick());
            batched += stand.reads;
        }
        assertEquals(64, eligible);
        assertEquals(128, baseline);
        assertEquals(4, batched);
    }

    @Test void slotCollisionsOtherWorldAndOtherChunkNeverAlias() {
        var cache = new Decor.BubbleCache(world, -1, -1);
        var dry = new Stand(server, new Location(world, -0.1, -0.1, -0.1), false);
        var above = new Stand(server, new Location(world, -0.1, 31.9, -0.1), true);
        var otherChunk = new Stand(server, new Location(world, 31.9, -0.1, -0.1), true);
        var otherWorld = new Stand(server,
                new Location(server.addSimpleWorld("second"), -0.1, -0.1, -0.1), true);
        assertFalse(cache.contains(dry));
        assertTrue(cache.contains(above));
        assertFalse(cache.contains(dry));
        assertEquals(2, dry.reads);
        assertTrue(cache.contains(otherChunk));
        assertTrue(cache.contains(otherWorld));
        assertFalse(cache.contains(dry));
    }

    @Test void failureDoesNotPopulateAndNextCommandRechecksBlock() {
        var stand = new Stand(server, new Location(world, 0, 12, 2), false);
        var cache = new Decor.BubbleCache(world, 0, 0);
        stand.fail = true;
        assertThrows(IllegalStateException.class, () -> Decor.apply(stand, FREEZE, cache));
        assertTrue(stand.canTick());
        stand.fail = false;
        assertEquals(ELIGIBLE, Decor.apply(stand, PREVIEW, cache));
        stand.bubble = true;
        assertEquals(SKIP, Decor.apply(stand, FREEZE, new Decor.BubbleCache(world, 0, 0)));
        assertTrue(stand.canTick());
        assertEquals(3, stand.reads);
    }

    @Test void aDryHitDoesNotSharePermissionOwnershipOrEntityChecks() {
        var location = new Location(world, 1.5, 100, 2);
        var cache = new Decor.BubbleCache(world, 0, 0);
        var first = new Stand(server, location, false);
        var second = new Stand(server, location, false);
        assertEquals(FROZEN, Decor.apply(first, FREEZE, cache));
        second.removeScoreboardTag("pulse.static");
        assertEquals(SKIP, Decor.apply(second, FREEZE, cache));
        second.addScoreboardTag("pulse.static");
        second.setFireTicks(1);
        assertEquals(SKIP, Decor.apply(second, FREEZE, cache));
        second.setFireTicks(0);
        second.getPersistentDataContainer().set(Decor.OWNER, PersistentDataType.STRING,
                first.getUniqueId().toString());
        assertEquals(CONFLICT, Decor.apply(second, FREEZE, cache));
        assertTrue(second.canTick());
        second.getPersistentDataContainer().remove(Decor.OWNER);
        assertEquals(FROZEN, Decor.apply(second, FREEZE, cache));
        assertEquals(THAWED, Decor.apply(second, THAW, cache));
        assertEquals(0, second.reads);
        assertEquals(1, first.reads);
    }
}
