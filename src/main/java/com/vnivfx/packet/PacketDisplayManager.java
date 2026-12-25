package com.vnivfx.packet;

import com.vnivfx.engine.ParticleCue;
import com.vnivfx.math.DisplayTransform;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages the full lifecycle of all active pure-packet Display Entities:
 * global active display cap enforcement, per-viewer spawn/update/despawn diffing,
 * distance culling, private preview isolation, disconnect cleanup, and shutdown destroyAll.
 */
public final class PacketDisplayManager {

    public static final int DEFAULT_GLOBAL_CAP = 512;

    private final SyntheticEntityIdPool idPool;
    private final PacketDisplayBridge bridge;
    private final ViewerFilter viewerFilter;
    private final Map<Integer, PacketDisplayHandle> activeHandles = new ConcurrentHashMap<>();

    // Reusable main-thread scratch containers to avoid GC churn per tick
    private final List<UUID> scratchDesiredViewers = new ArrayList<>(32);
    private final List<UUID> scratchRemoveViewers = new ArrayList<>(16);

    private volatile int globalDisplayCap;

    public PacketDisplayManager(
            SyntheticEntityIdPool idPool,
            PacketDisplayBridge bridge,
            ViewerFilter viewerFilter,
            int globalDisplayCap
    ) {
        this.idPool = Objects.requireNonNull(idPool, "idPool");
        this.bridge = Objects.requireNonNull(bridge, "bridge");
        this.viewerFilter = Objects.requireNonNull(viewerFilter, "viewerFilter");
        this.globalDisplayCap = Math.max(16, globalDisplayCap);
    }

    public int globalDisplayCap() {
        return globalDisplayCap;
    }

    public void setGlobalDisplayCap(int cap) {
        this.globalDisplayCap = Math.max(16, cap);
    }

    public int activeDisplayCount() {
        return activeHandles.size();
    }

    public ViewerFilter viewerFilter() {
        return viewerFilter;
    }

    public SyntheticEntityIdPool idPool() {
        return idPool;
    }

    /**
     * Reserves a new virtual PacketDisplayHandle if global active display cap allows it.
     *
     * @return new handle, or null when global display cap is reached
     */
    public PacketDisplayHandle createDisplay(
            DisplaySpec spec,
            String worldName,
            double x,
            double y,
            double z,
            UUID privateViewer
    ) {
        if (activeHandles.size() >= globalDisplayCap) {
            return null;
        }
        int entityId = idPool.allocate();
        PacketDisplayHandle handle = new PacketDisplayHandle(
                entityId,
                UUID.randomUUID(),
                spec,
                worldName,
                x,
                y,
                z,
                privateViewer
        );
        activeHandles.put(entityId, handle);
        return handle;
    }

    /**
     * Synchronizes a handle's position, transform metadata, and visible viewer set in one pass.
     */
    public void syncDisplay(
            PacketDisplayHandle handle,
            String worldName,
            double anchorX,
            double anchorY,
            double anchorZ,
            DisplayTransform nextTransform,
            Collection<ViewerSnapshot> candidates
    ) {
        if (handle == null || handle.isDestroyed()) {
            return;
        }
        nextTransform.sanitize();
        handle.transform().copyFrom(nextTransform);

        double targetX = anchorX + nextTransform.worldOffsetX;
        double targetY = anchorY + nextTransform.worldOffsetY;
        double targetZ = anchorZ + nextTransform.worldOffsetZ;
        boolean moved = handle.updatePosition(
                worldName,
                targetX,
                targetY,
                targetZ,
                nextTransform.yawDeg,
                nextTransform.pitchDeg
        );

        viewerFilter.filterInto(
                candidates,
                worldName,
                targetX,
                targetY,
                targetZ,
                handle.privateViewer(),
                scratchDesiredViewers
        );

        Set<UUID> currentViewers = handle.activeViewersMutable();
        // 1. Remove viewers who left range, changed world, or toggled off VFX
        scratchRemoveViewers.clear();
        for (UUID existing : currentViewers) {
            if (!scratchDesiredViewers.contains(existing)) {
                scratchRemoveViewers.add(existing);
            }
        }
        for (int i = 0; i < scratchRemoveViewers.size(); i++) {
            UUID removed = scratchRemoveViewers.get(i);
            currentViewers.remove(removed);
            bridge.destroyEntities(removed, handle.entityId());
        }

        // 2. Spawn for newly eligible viewers; update metadata (+ teleport if moved) for existing viewers
        for (int i = 0; i < scratchDesiredViewers.size(); i++) {
            UUID viewerId = scratchDesiredViewers.get(i);
            if (currentViewers.add(viewerId)) {
                bridge.spawnDisplay(viewerId, handle);
            } else {
                if (moved) {
                    bridge.teleportDisplay(viewerId, handle);
                }
                bridge.updateMetadata(viewerId, handle, false);
            }
        }
    }

    /**
     * Emits a packet particle strictly to filtered viewers around the anchor.
     */
    public void emitParticle(
            String worldName,
            double anchorX,
            double anchorY,
            double anchorZ,
            UUID privateViewer,
            ParticleCue cue,
            float particleDensityScale,
            Collection<ViewerSnapshot> candidates
    ) {
        if (cue == null || !cue.isFinite() || cue.count <= 0 || particleDensityScale <= 0.0f) {
            return;
        }
        int scaledCount = Math.max(1, Math.round(cue.count * particleDensityScale));
        viewerFilter.filterInto(
                candidates,
                worldName,
                anchorX + cue.offsetX,
                anchorY + cue.offsetY,
                anchorZ + cue.offsetZ,
                privateViewer,
                scratchDesiredViewers
        );
        for (int i = 0; i < scratchDesiredViewers.size(); i++) {
            bridge.sendParticle(scratchDesiredViewers.get(i), anchorX, anchorY, anchorZ, cue, scaledCount);
        }
    }

    /**
     * Destroys a single handle for all viewers currently tracking it and returns its synthetic Entity ID to the pool.
     */
    public void destroyDisplay(PacketDisplayHandle handle) {
        if (handle == null || handle.isDestroyed()) {
            return;
        }
        handle.markDestroyed();
        activeHandles.remove(handle.entityId());
        for (UUID viewerId : handle.activeViewersMutable()) {
            bridge.destroyEntities(viewerId, handle.entityId());
        }
        handle.activeViewersMutable().clear();
        idPool.release(handle.entityId());
    }

    /**
     * Destroys a batch of handles using batched DESTROY_ENTITIES packets per viewer for minimal wire overhead.
     */
    public void destroyDisplays(List<PacketDisplayHandle> handles) {
        if (handles == null || handles.isEmpty()) {
            return;
        }
        Map<UUID, List<Integer>> perViewerIds = new HashMap<>();
        for (PacketDisplayHandle handle : handles) {
            if (handle == null || handle.isDestroyed()) {
                continue;
            }
            handle.markDestroyed();
            activeHandles.remove(handle.entityId());
            for (UUID viewerId : handle.activeViewersMutable()) {
                perViewerIds.computeIfAbsent(viewerId, k -> new ArrayList<>()).add(handle.entityId());
            }
            handle.activeViewersMutable().clear();
            idPool.release(handle.entityId());
        }
        for (Map.Entry<UUID, List<Integer>> entry : perViewerIds.entrySet()) {
            bridge.destroyEntities(entry.getKey(), toIntArray(entry.getValue()));
        }
    }

    /**
     * Immediately removes a viewer from all tracked displays (used on PlayerQuitEvent / PlayerChangedWorldEvent / opt-out toggle).
     */
    public void purgeViewer(UUID viewerId, boolean sendDestroyPacket) {
        if (viewerId == null) {
            return;
        }
        List<Integer> toDestroy = sendDestroyPacket ? new ArrayList<>() : null;
        for (PacketDisplayHandle handle : activeHandles.values()) {
            if (handle.activeViewersMutable().remove(viewerId) && toDestroy != null) {
                toDestroy.add(handle.entityId());
            }
        }
        if (toDestroy != null && !toDestroy.isEmpty()) {
            bridge.destroyEntities(viewerId, toIntArray(toDestroy));
        }
    }

    /**
     * Destroys ALL active packet displays across all viewers and drains the synthetic ID pool.
     * Invoked cleanly on plugin disable so ZERO ghost displays ever survive reload or shutdown.
     */
    public int destroyAll() {
        List<PacketDisplayHandle> snapshot = new ArrayList<>(activeHandles.values());
        destroyDisplays(snapshot);
        // Defensive drain for any stray IDs
        idPool.drainAll();
        return snapshot.size();
    }

    private static int[] toIntArray(List<Integer> list) {
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i);
        }
        return out;
    }
}
