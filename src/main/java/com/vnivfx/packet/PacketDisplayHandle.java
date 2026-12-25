package com.vnivfx.packet;

import com.vnivfx.math.DisplayTransform;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure virtual packet Display Entity handle.
 * Never creates or touches a real Bukkit/NMS world entity.
 */
public final class PacketDisplayHandle {

    private final int entityId;
    private final UUID entityUuid;
    private final DisplaySpec spec;
    private final UUID privateViewer;
    private final DisplayTransform transform = new DisplayTransform();
    private final Set<UUID> activeViewers = ConcurrentHashMap.newKeySet();

    private String worldName;
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;
    private boolean destroyed;

    public PacketDisplayHandle(
            int entityId,
            UUID entityUuid,
            DisplaySpec spec,
            String worldName,
            double x,
            double y,
            double z,
            UUID privateViewer
    ) {
        this.entityId = entityId;
        this.entityUuid = entityUuid;
        this.spec = spec;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.privateViewer = privateViewer;

        // Seed transform defaults from DisplaySpec
        this.transform.billboard = spec.billboard();
        this.transform.transformationDuration = spec.transformationDuration();
        this.transform.posRotDuration = spec.posRotDuration();
        this.transform.brightnessOverride = spec.brightnessOverride();
        this.transform.viewRange = spec.viewRange();
        this.transform.shadowRadius = spec.shadowRadius();
        this.transform.glowColorOverride = spec.glowColorOverride();
        this.transform.glowing = spec.glowing();
    }

    public int entityId() {
        return entityId;
    }

    public UUID entityUuid() {
        return entityUuid;
    }

    public DisplaySpec spec() {
        return spec;
    }

    public UUID privateViewer() {
        return privateViewer;
    }

    public DisplayTransform transform() {
        return transform;
    }

    public String worldName() {
        return worldName;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    public boolean updatePosition(String worldName, double x, double y, double z, float yaw, float pitch) {
        boolean moved = Math.abs(this.x - x) > 1.0e-4
                || Math.abs(this.y - y) > 1.0e-4
                || Math.abs(this.z - z) > 1.0e-4
                || Math.abs(this.yaw - yaw) > 0.05f
                || Math.abs(this.pitch - pitch) > 0.05f
                || (worldName != null && !worldName.equals(this.worldName));
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        return moved;
    }

    public Set<UUID> activeViewersMutable() {
        return activeViewers;
    }

    public Set<UUID> activeViewersView() {
        return Collections.unmodifiableSet(activeViewers);
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    void markDestroyed() {
        this.destroyed = true;
    }
}
