package com.vnivfx.packet;

import java.util.UUID;

/**
 * Immutable main-thread snapshot of an online viewer's position and visibility preferences.
 * Eliminates any Bukkit World/Entity access outside the server main thread.
 */
public record ViewerSnapshot(
        UUID playerId,
        String worldName,
        double x,
        double y,
        double z,
        boolean vfxEnabled,
        boolean bedrockClient
) {
    public double distanceSquared(double ox, double oy, double oz) {
        double dx = x - ox;
        double dy = y - oy;
        double dz = z - oz;
        return dx * dx + dy * dy + dz * dz;
    }
}
