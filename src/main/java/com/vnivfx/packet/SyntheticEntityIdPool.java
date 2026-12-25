package com.vnivfx.packet;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Collision-free synthetic Entity ID allocator restricted strictly to
 * [1_700_000_000, 1_799_999_999] so packet displays never collide with real server entities.
 */
public final class SyntheticEntityIdPool {

    public static final int MIN_ENTITY_ID = 1_700_000_000;
    public static final int MAX_ENTITY_ID = 1_799_999_999;
    public static final int CAPACITY = (MAX_ENTITY_ID - MIN_ENTITY_ID) + 1;

    private final int minId;
    private final int maxId;
    private final int range;
    private final AtomicInteger cursor;
    private final Set<Integer> activeIds = ConcurrentHashMap.newKeySet();

    public SyntheticEntityIdPool() {
        this(MIN_ENTITY_ID, MAX_ENTITY_ID);
    }

    public SyntheticEntityIdPool(int minId, int maxId) {
        if (minId < 1 || maxId < minId) {
            throw new IllegalArgumentException("Invalid synthetic entity ID range: [" + minId + ", " + maxId + "]");
        }
        this.minId = minId;
        this.maxId = maxId;
        this.range = (maxId - minId) + 1;
        this.cursor = new AtomicInteger(0);
    }

    /**
     * Allocates a unique synthetic Entity ID currently not in use.
     *
     * @throws IllegalStateException if the entire pool is exhausted
     */
    public int allocate() {
        for (int attempt = 0; attempt < range; attempt++) {
            int offset = Math.floorMod(cursor.getAndIncrement(), range);
            int candidate = minId + offset;
            if (activeIds.add(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Synthetic Entity ID pool exhausted (capacity=" + range + ")");
    }

    /**
     * Releases a previously allocated synthetic Entity ID back into the pool.
     */
    public boolean release(int entityId) {
        return activeIds.remove(entityId);
    }

    public boolean isAllocated(int entityId) {
        return activeIds.contains(entityId);
    }

    public int activeCount() {
        return activeIds.size();
    }

    /**
     * Drains and returns all currently allocated synthetic Entity IDs for shutdown cleanup.
     */
    public int[] drainAll() {
        Integer[] snapshot = activeIds.toArray(new Integer[0]);
        int[] out = new int[snapshot.length];
        int count = 0;
        for (Integer id : snapshot) {
            if (id != null && activeIds.remove(id)) {
                out[count++] = id;
            }
        }
        if (count == out.length) {
            return out;
        }
        int[] trimmed = new int[count];
        System.arraycopy(out, 0, trimmed, 0, count);
        return trimmed;
    }

    public int minId() {
        return minId;
    }

    public int maxId() {
        return maxId;
    }
}
