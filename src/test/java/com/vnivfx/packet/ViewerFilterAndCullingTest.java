package com.vnivfx.packet;

import com.vnivfx.engine.ParticleCue;
import com.vnivfx.math.DisplayTransform;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViewerFilterAndCullingTest {

    private static final class RecordingBridge implements PacketDisplayBridge {
        final List<String> events = new ArrayList<>();
        final List<UUID> spawnedFor = new ArrayList<>();
        final List<UUID> updatedFor = new ArrayList<>();
        final List<UUID> teleportedFor = new ArrayList<>();
        final List<UUID> destroyedFor = new ArrayList<>();
        final List<Integer> destroyedIds = new ArrayList<>();

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void spawnDisplay(UUID viewerId, PacketDisplayHandle handle) {
            spawnedFor.add(viewerId);
            events.add("SPAWN:" + viewerId + ":" + handle.entityId());
        }

        @Override
        public void updateMetadata(UUID viewerId, PacketDisplayHandle handle, boolean includeStaticSpec) {
            updatedFor.add(viewerId);
            events.add("META:" + viewerId + ":" + handle.entityId());
        }

        @Override
        public void teleportDisplay(UUID viewerId, PacketDisplayHandle handle) {
            teleportedFor.add(viewerId);
            events.add("TP:" + viewerId + ":" + handle.entityId());
        }

        @Override
        public void destroyEntities(UUID viewerId, int... entityIds) {
            destroyedFor.add(viewerId);
            for (int id : entityIds) {
                destroyedIds.add(id);
            }
            events.add("DESTROY:" + viewerId + ":" + entityIds.length);
        }

        @Override
        public void sendParticle(UUID viewerId, double anchorX, double anchorY, double anchorZ, ParticleCue cue, int scaledCount) {
            events.add("PARTICLE:" + viewerId + ":" + scaledCount);
        }
    }

    @Test
    void viewerFilterEnforcesDistanceWorldOptOutAndStrictPrivatePreview() {
        ViewerFilter filter = new ViewerFilter(36.0);
        UUID pNear = UUID.randomUUID();
        UUID pFar = UUID.randomUUID();
        UUID pOptOut = UUID.randomUUID();
        UUID pOtherWorld = UUID.randomUUID();

        List<ViewerSnapshot> candidates = List.of(
                new ViewerSnapshot(pNear, "world", 10.0, 64.0, 10.0, true, false),
                new ViewerSnapshot(pFar, "world", 50.0, 64.0, 10.0, true, false),
                new ViewerSnapshot(pOptOut, "world", 12.0, 64.0, 10.0, false, false),
                new ViewerSnapshot(pOtherWorld, "world_nether", 10.0, 64.0, 10.0, true, false)
        );

        List<UUID> out = new ArrayList<>();
        filter.filterInto(candidates, "world", 10.0, 64.0, 10.0, null, out);
        assertEquals(List.of(pNear), out);

        // Private preview for pOptOut (even if public VFX toggle is off, they explicitly previewed it; nobody else sees it)
        filter.filterInto(candidates, "world", 10.0, 64.0, 10.0, pOptOut, out);
        assertEquals(List.of(pOptOut), out);

        // Private preview for pNear must NEVER leak to pOptOut or pFar
        filter.filterInto(candidates, "world", 10.0, 64.0, 10.0, pNear, out);
        assertEquals(List.of(pNear), out);
    }

    @Test
    void packetDisplayManagerDiffsViewersEnforcesCapAndCleansUpOnDestroyAll() {
        SyntheticEntityIdPool pool = new SyntheticEntityIdPool();
        RecordingBridge bridge = new RecordingBridge();
        ViewerFilter filter = new ViewerFilter(36.0);
        PacketDisplayManager manager = new PacketDisplayManager(pool, bridge, filter, 16);

        UUID viewerA = UUID.randomUUID();
        UUID viewerB = UUID.randomUUID();
        DisplaySpec spec = DisplaySpec.block("minecraft:amethyst_block").build();

        PacketDisplayHandle handle = manager.createDisplay(spec, "world", 0.0, 64.0, 0.0, null);
        assertNotNull(handle);
        assertEquals(1, manager.activeDisplayCount());

        // Frame 1: viewerA in range, viewerB out of range -> SPAWN only for viewerA
        DisplayTransform t = new DisplayTransform();
        manager.syncDisplay(handle, "world", 0.0, 64.0, 0.0, t, List.of(
                new ViewerSnapshot(viewerA, "world", 5.0, 64.0, 0.0, true, false),
                new ViewerSnapshot(viewerB, "world", 45.0, 64.0, 0.0, true, false)
        ));
        assertEquals(List.of(viewerA), bridge.spawnedFor);
        assertTrue(bridge.destroyedFor.isEmpty());

        // Frame 2: viewerA walks out of range, viewerB walks into range -> DESTROY for A, SPAWN for B
        manager.syncDisplay(handle, "world", 0.0, 64.0, 0.0, t, List.of(
                new ViewerSnapshot(viewerA, "world", 42.0, 64.0, 0.0, true, false),
                new ViewerSnapshot(viewerB, "world", 8.0, 64.0, 0.0, true, false)
        ));
        assertEquals(List.of(viewerA), bridge.destroyedFor);
        assertEquals(List.of(viewerA, viewerB), bridge.spawnedFor);

        // Global cap enforcement (min cap is 16)
        for (int i = 1; i < 16; i++) {
            assertNotNull(manager.createDisplay(spec, "world", i, 64.0, 0.0, null));
        }
        assertNull(manager.createDisplay(spec, "world", 99.0, 64.0, 0.0, null));

        // Shutdown destroyAll cleans everything and releases synthetic entity IDs
        int destroyed = manager.destroyAll();
        assertEquals(16, destroyed);
        assertEquals(0, manager.activeDisplayCount());
        assertEquals(0, pool.activeCount());
        assertFalse(pool.isAllocated(handle.entityId()));
    }
}
