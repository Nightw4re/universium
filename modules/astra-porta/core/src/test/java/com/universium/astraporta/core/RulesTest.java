package com.universium.astraporta.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.universium.astraporta.core.address.Addresses;
import com.universium.astraporta.core.connection.Link;
import com.universium.astraporta.core.connection.Reservations;
import com.universium.astraporta.core.energy.Costs;
import com.universium.astraporta.core.energy.EnergyBuffer;
import com.universium.astraporta.core.energy.Meter;
import com.universium.astraporta.core.security.Access;
import com.universium.astraporta.core.security.Access.Permission;
import com.universium.astraporta.core.security.KeyRing;
import com.universium.astraporta.core.security.RateLimit;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RulesTest {
    @Test
    void addresses() {
        assertEquals("ABC1234", Addresses.parse(" abc1234 ").orElseThrow());
        assertTrue(Addresses.parse("ABC123").isEmpty());
        assertTrue(Addresses.parse("ABC-234").isEmpty());
        Set<String> taken = new HashSet<>();
        Random random = new Random(1);
        for (int i = 0; i < 1000; i++) {
            assertTrue(taken.add(Addresses.generate(random, taken::contains)));
        }
        // A collision is retried.
        String first = Addresses.generate(new Random(2), a -> false);
        assertFalse(first.equals(Addresses.generate(new Random(2), first::equals)));
    }

    @Test
    void addressFragments() {
        List<Addresses.Fragment> parts = Addresses.split("ABCDEFG", 3);
        assertEquals("ABCDEFG", Addresses.join(parts.reversed()).orElseThrow());
        assertTrue(Addresses.join(parts.subList(0, 2)).isEmpty());
    }

    @Test
    void energyNeverAppears() {
        EnergyBuffer buffer = new EnergyBuffer(1_000_000_000_000L);
        assertEquals(1_000_000_000_000L, buffer.add(Long.MAX_VALUE));
        assertFalse(buffer.resize(10));
        assertEquals(0, buffer.add(5));
        assertFalse(buffer.take(-1));
        assertTrue(buffer.take(1_000_000_000_000L));
        assertFalse(buffer.take(1));
    }

    @Test
    void theRemainderIsNotLost() {
        Meter upkeep = new Meter();
        long charged = 0;
        for (int tick = 0; tick < 20; tick++) {
            charged += upkeep.step(100_001, 1, 20);
        }
        assertEquals(100_001, charged);
        Meter transfer = new Meter();
        long moved = 0;
        for (int i = 0; i < 101; i++) {
            moved += transfer.step(1, 50, 100);
        }
        assertEquals(50, moved);
    }

    @Test
    void distanceDecidesTheCost() {
        Costs costs = Costs.DEFAULT;
        Costs.Point home = new Costs.Point("milky", 0, 0, 0);
        Costs.Point near = new Costs.Point("milky", 10, 0, 0);
        Costs.Point far = new Costs.Point("other", 10, 0, 0);
        long nearby = costs.betweenDimensions(home, near, 9, 0);
        assertTrue(nearby >= 10_000_000 && nearby <= 50_000_000);
        assertTrue(costs.betweenDimensions(home, far, 9, 0) > 50 * nearby);
        assertTrue(costs.sameDimension(100, 9, 0) < costs.sameDimension(10_000, 9, 0));
        // Four hundred times the area is far from four hundred times the price.
        assertTrue(costs.sameDimension(100, 3600, 0) < 3 * costs.sameDimension(100, 9, 0));
        assertTrue(costs.sameDimension(100, 9, 50) < costs.sameDimension(100, 9, 0));
    }

    @Test
    void timeLimits() {
        Link link = new Link(0);
        assertNull(link.expired(1199, 1200, 6000));
        assertEquals(Link.CloseReason.IDLE, link.expired(1200, 1200, 6000));
        link.transit(1199, false);
        assertNull(link.expired(1200, 1200, 6000));
        assertFalse(link.hasSuccessfulPlayerTransit());
        link.transit(5999, true);
        assertTrue(link.hasSuccessfulPlayerTransit());
        assertEquals(Link.CloseReason.MAX_DURATION, link.expired(6000, 1200, 6000));
    }

    @Test
    void aGateIsInOneConnection() {
        Reservations gates = new Reservations();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        assertTrue(gates.dial(a));
        assertFalse(gates.dial(a));
        // While A dials, B stays free and may dial itself; then A cannot take it.
        assertTrue(gates.dial(b));
        assertFalse(gates.connect(a, b));
        assertFalse(gates.connect(a, a));
        assertTrue(gates.connect(a, c));
        assertFalse(gates.connect(b, c));
        gates.release(c);
        assertFalse(gates.busy(a));
        assertTrue(gates.connect(b, a));
    }

    @Test
    void permissionsAndKeys() {
        UUID owner = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        Access access = new Access();
        assertTrue(access.may(stranger, Permission.DIAL));
        assertFalse(access.may(stranger, Permission.KEYS));
        access.owner(owner);
        assertFalse(access.may(stranger, Permission.DIAL));
        assertTrue(access.may(owner, Permission.KEYS));
        access.grant(stranger, EnumSet.of(Permission.SHIELD));
        assertTrue(access.may(stranger, Permission.SHIELD));
        access.open(true);
        assertTrue(access.may(stranger, Permission.DIAL));
        assertFalse(access.may(stranger, Permission.CONFIGURE));

        KeyRing ring = new KeyRing();
        String first = ring.create("first", new Random(1));
        String second = ring.create("second", new Random(2));
        assertTrue(ring.matches(first) && ring.matches(second));
        assertFalse(ring.matches(first + "x"));
        ring.revoke("first");
        assertFalse(ring.matches(first));
        assertTrue(ring.matches(second));
    }

    @Test
    void spamIsLimited() {
        RateLimit limit = new RateLimit(2, 20);
        UUID player = UUID.randomUUID();
        assertTrue(limit.allow(player, 0));
        assertTrue(limit.allow(player, 1));
        assertFalse(limit.allow(player, 2));
        assertTrue(limit.allow(player, 20));
    }
}
