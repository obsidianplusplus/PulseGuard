package io.pulseguard;

import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.util.TriState;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.ArmorStandMock;
import static io.pulseguard.Decor.Action.*;
import static io.pulseguard.Decor.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class DecorTest {
    private ServerMock server;
    private Stand stand;

    private static final class Stand extends ArmorStandMock {
        boolean riding, occupied, lava, bubble, refuseThaw, throwOnFreeze;
        Stand(ServerMock server) {
            super(server, UUID.randomUUID());
            setPersistent(true);
            setInvulnerable(true);
            setGravity(false);
            setMarker(true);
            addScoreboardTag("pulse.static");
            setCanTick(true);
        }
        // MockBukkit has no fluid simulation. Test the actor's state explicitly.
        @Override public boolean isInLava() { return lava; }
        @Override public boolean isInBubbleColumn() { return bubble; }
        @Override public boolean isEmpty() { return !occupied; }
        @Override public boolean isInsideVehicle() { return riding; }
        @Override public void setCanTick(boolean value) {
            if (value && refuseThaw) return;
            super.setCanTick(value);
            if (!value && throwOnFreeze) throw new IllegalStateException("test setter failed after commit");
        }
        boolean marked() { return getPersistentDataContainer().has(Decor.OWNER); }
    }

    @BeforeEach void setup() {
        server = MockBukkit.mock();
        server.addSimpleWorld("decor");
        stand = new Stand(server);
    }
    @AfterEach void cleanup() { MockBukkit.unmock(); }

    @Test void previewDoesNotMutateAndFreezeIsIdempotent() {
        assertEquals(ELIGIBLE, Decor.apply(stand, PREVIEW));
        assertTrue(stand.canTick());
        assertFalse(stand.marked());
        assertEquals(FROZEN, Decor.apply(stand, FREEZE));
        assertFalse(stand.canTick());
        assertEquals(stand.getUniqueId().toString(), stand.getPersistentDataContainer()
                .get(Decor.OWNER, PersistentDataType.STRING));
        assertEquals(OWNED, Decor.apply(stand, PREVIEW));
        assertEquals(OWNED, Decor.apply(stand, FREEZE));
        assertFalse(stand.canTick());
    }

    @Test void recoveryIgnoresTagAndEligibilityChanges() {
        assertEquals(FROZEN, Decor.apply(stand, FREEZE));
        stand.removeScoreboardTag("pulse.static");
        stand.setGravity(true);
        stand.setMarker(false);
        stand.setFireTicks(7);
        assertEquals(THAWED, Decor.apply(stand, THAW));
        assertTrue(stand.canTick());
        assertFalse(stand.marked());
        assertTrue(stand.hasGravity());
        assertFalse(stand.isMarker());
        assertEquals(7, stand.getFireTicks());
        assertEquals(SKIP, Decor.apply(stand, THAW));
    }

    @Test void alreadyFrozenStandsAreNeverClaimedOrThawed() {
        stand.setCanTick(false);
        for (var action : Decor.Action.values()) assertEquals(SKIP, Decor.apply(stand, action));
        assertFalse(stand.canTick());
        assertFalse(stand.marked());
    }

    private void skip(Consumer<Stand> change) {
        Stand other = new Stand(server);
        change.accept(other);
        assertEquals(SKIP, Decor.apply(other, FREEZE));
        assertFalse(other.marked());
        assertTrue(other.canTick());
    }

    @Test void exactTagAndAllPermanentPropertiesAreRequired() {
        skip(s -> { s.removeScoreboardTag("pulse.static"); s.addScoreboardTag("Pulse.Static"); });
        skip(s -> s.setPersistent(false));
        skip(s -> s.setInvulnerable(false));
        skip(s -> s.setGravity(true));
        skip(s -> s.setMarker(false));
    }

    @Test void movementPassengersAndTransientEffectsPreventFreezing() {
        skip(s -> s.occupied = true);
        skip(s -> s.riding = true);
        skip(s -> s.setVelocity(new Vector(0, 0.001, 0)));
        skip(s -> s.setFallDistance(1));
        skip(s -> s.setFireTicks(1));
        skip(s -> s.setVisualFire(TriState.TRUE));
        skip(s -> s.setFreezeTicks(1));
        skip(s -> s.lava = true);
        skip(s -> s.bubble = true);
    }

    @Test void foreignAndMalformedMarkersAreNotOverwritten() {
        var data = stand.getPersistentDataContainer();
        data.set(Decor.OWNER, PersistentDataType.BYTE, (byte) 1);
        assertEquals(CONFLICT, Decor.apply(stand, FREEZE));
        assertTrue(data.has(Decor.OWNER, PersistentDataType.BYTE));
        stand.setCanTick(false);
        String other = UUID.randomUUID().toString();
        data.set(Decor.OWNER, PersistentDataType.STRING, other);
        assertEquals(CONFLICT, Decor.apply(stand, THAW));
        assertFalse(stand.canTick());
        assertEquals(other, data.get(Decor.OWNER, PersistentDataType.STRING));
    }

    @Test void failedThawRetainsRecoveryDataAndAllowsRetry() {
        assertEquals(FROZEN, Decor.apply(stand, FREEZE));
        stand.refuseThaw = true;
        assertEquals(FAILED, Decor.apply(stand, THAW));
        assertTrue(stand.marked());
        stand.refuseThaw = false;
        assertEquals(THAWED, Decor.apply(stand, THAW));
        assertFalse(stand.marked());
    }

    @Test void freezeSetterExceptionAfterMutationRollsBack() {
        stand.throwOnFreeze = true;
        assertThrows(IllegalStateException.class, () -> Decor.apply(stand, FREEZE));
        assertTrue(stand.canTick());
        assertFalse(stand.marked());
    }

    @Test void externallyReactivatedStandIsNotReclaimed() {
        assertEquals(FROZEN, Decor.apply(stand, FREEZE));
        stand.setCanTick(true);
        assertEquals(OWNED, Decor.apply(stand, FREEZE));
        assertTrue(stand.canTick());
        assertEquals(RELEASED, Decor.apply(stand, THAW));
        assertFalse(stand.marked());
    }
}
