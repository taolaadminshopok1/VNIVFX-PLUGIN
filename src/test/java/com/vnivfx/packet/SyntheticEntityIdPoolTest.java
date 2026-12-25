package com.vnivfx.packet;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyntheticEntityIdPoolTest {

    @Test
    void allocatesStrictlyWithinFlagshipSyntheticRangeWithoutCollision() {
        SyntheticEntityIdPool pool = new SyntheticEntityIdPool();
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            int id = pool.allocate();
            assertTrue(id >= SyntheticEntityIdPool.MIN_ENTITY_ID && id <= SyntheticEntityIdPool.MAX_ENTITY_ID);
            assertTrue(seen.add(id), "Duplicate ID allocated: " + id);
            assertTrue(pool.isAllocated(id));
        }
        assertEquals(2000, pool.activeCount());

        int[] drained = pool.drainAll();
        assertEquals(2000, drained.length);
        assertEquals(0, pool.activeCount());
    }

    @Test
    void wrapAroundSkipsStillActiveIdsAndReusesReleasedIds() {
        SyntheticEntityIdPool pool = new SyntheticEntityIdPool(1_700_000_000, 1_700_000_004);
        int id0 = pool.allocate();
        int id1 = pool.allocate();
        int id2 = pool.allocate();
        int id3 = pool.allocate();
        int id4 = pool.allocate();

        assertEquals(5, pool.activeCount());
        assertThrows(IllegalStateException.class, pool::allocate);

        // Release id1 and id3; subsequent allocations must reuse strictly those two without touching active IDs
        assertTrue(pool.release(id1));
        assertTrue(pool.release(id3));
        assertFalse(pool.release(id1)); // idempotent

        int r1 = pool.allocate();
        int r2 = pool.allocate();
        assertTrue((r1 == id1 && r2 == id3) || (r1 == id3 && r2 == id1));
        assertTrue(pool.isAllocated(id0));
        assertTrue(pool.isAllocated(id2));
        assertTrue(pool.isAllocated(id4));
    }
}
