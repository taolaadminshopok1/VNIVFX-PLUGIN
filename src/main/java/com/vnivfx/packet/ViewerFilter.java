package com.vnivfx.packet;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Per-viewer culling, personal opt-out, and strict private preview isolation filter.
 */
public final class ViewerFilter {

    public static final double DEFAULT_VIEW_DISTANCE = 36.0;

    private volatile double maxViewDistance;
    private volatile double maxViewDistanceSquared;

    public ViewerFilter(double maxViewDistance) {
        setMaxViewDistance(maxViewDistance);
    }

    public ViewerFilter() {
        this(DEFAULT_VIEW_DISTANCE);
    }

    public void setMaxViewDistance(double distance) {
        double clamped = Math.max(4.0, Math.min(256.0, Double.isFinite(distance) ? distance : DEFAULT_VIEW_DISTANCE));
        this.maxViewDistance = clamped;
        this.maxViewDistanceSquared = clamped * clamped;
    }

    public double maxViewDistance() {
        return maxViewDistance;
    }

    /**
     * Tests whether a single viewer is eligible to see an effect anchored at (worldName, x, y, z).
     *
     * @param viewer        candidate viewer snapshot
     * @param worldName     effect world name
     * @param x             anchor X
     * @param y             anchor Y
     * @param z             anchor Z
     * @param privateViewer optional UUID restricting visibility strictly to one player (private preview)
     * @return true if the viewer should receive packets for this effect
     */
    public boolean canView(
            ViewerSnapshot viewer,
            String worldName,
            double x,
            double y,
            double z,
            UUID privateViewer
    ) {
        if (viewer == null || worldName == null) {
            return false;
        }
        if (!worldName.equals(viewer.worldName())) {
            return false;
        }
        if (privateViewer != null) {
            // Strict private preview isolation: visible ONLY to the requesting player.
            if (!privateViewer.equals(viewer.playerId())) {
                return false;
            }
            return viewer.distanceSquared(x, y, z) <= maxViewDistanceSquared;
        }
        if (!viewer.vfxEnabled()) {
            return false;
        }
        return viewer.distanceSquared(x, y, z) <= maxViewDistanceSquared;
    }

    /**
     * Appends all eligible viewer UUIDs into the provided target list (caller reuses list for zero GC).
     */
    public void filterInto(
            Collection<ViewerSnapshot> candidates,
            String worldName,
            double x,
            double y,
            double z,
            UUID privateViewer,
            List<UUID> outViewers
    ) {
        outViewers.clear();
        if (candidates == null || candidates.isEmpty()) {
            return;
        }
        for (ViewerSnapshot candidate : candidates) {
            if (canView(candidate, worldName, x, y, z, privateViewer)) {
                outViewers.add(candidate.playerId());
            }
        }
    }
}
