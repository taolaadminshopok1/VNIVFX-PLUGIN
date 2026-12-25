package com.vnivfx.packet;

import com.vnivfx.engine.ParticleCue;

import java.util.UUID;

/**
 * Transport boundary for pure-packet 3D Display Entities and Particles.
 * Implemented by {@link PacketEventsDisplayBridge} at runtime and mock/recording bridges in unit tests.
 */
public interface PacketDisplayBridge {

    boolean isReady();

    void spawnDisplay(UUID viewerId, PacketDisplayHandle handle);

    void updateMetadata(UUID viewerId, PacketDisplayHandle handle, boolean includeStaticSpec);

    void teleportDisplay(UUID viewerId, PacketDisplayHandle handle);

    void destroyEntities(UUID viewerId, int... entityIds);

    void sendParticle(UUID viewerId, double anchorX, double anchorY, double anchorZ, ParticleCue cue, int scaledCount);
}
