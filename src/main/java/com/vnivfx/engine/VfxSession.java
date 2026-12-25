package com.vnivfx.engine;

import com.vnivfx.packet.DisplaySpec;
import com.vnivfx.packet.PacketDisplayHandle;
import com.vnivfx.packet.PacketDisplayManager;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Runtime instance of an active VFX choreography (either one-shot cinematic or continuous player aura/trail).
 * Owns pre-allocated FrameContext and FrameOutput buffers and its virtual PacketDisplayHandles.
 */
public final class VfxSession {

    private final UUID sessionId = UUID.randomUUID();
    private final PresetChoreographer choreographer;
    private final EffectCategory slotCategory;
    private final UUID ownerPlayerId;
    private final UUID privateViewer;
    private final boolean continuous;
    private final boolean preview;
    private final int durationTicks;

    private final FrameContext frameContext = new FrameContext();
    private final FrameOutput frameOutput;
    private final List<PacketDisplayHandle> handles;

    private String worldName;
    private double anchorX;
    private double anchorY;
    private double anchorZ;
    private double groundY;
    private float yawDeg;
    private float pitchDeg;

    private int elapsedTicks;
    private boolean pausedByLod;
    private boolean closed;

    public VfxSession(
            PresetChoreographer choreographer,
            EffectCategory slotCategory,
            UUID ownerPlayerId,
            UUID privateViewer,
            boolean continuous,
            boolean preview,
            int durationTicks,
            String worldName,
            double anchorX,
            double anchorY,
            double anchorZ,
            double groundY,
            float yawDeg,
            float pitchDeg
    ) {
        this.choreographer = choreographer;
        this.slotCategory = slotCategory;
        this.ownerPlayerId = ownerPlayerId;
        this.privateViewer = privateViewer;
        this.continuous = continuous;
        this.preview = preview;
        this.durationTicks = Math.max(1, durationTicks);
        this.worldName = worldName;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.groundY = groundY;
        this.yawDeg = yawDeg;
        this.pitchDeg = pitchDeg;

        int slotCount = choreographer.maxDisplaySlots();
        this.frameOutput = new FrameOutput(slotCount);
        this.handles = new ArrayList<>(slotCount);
        for (int i = 0; i < slotCount; i++) {
            this.handles.add(null);
        }
    }

    public UUID sessionId() {
        return sessionId;
    }

    public PresetChoreographer choreographer() {
        return choreographer;
    }

    public PresetId presetId() {
        return choreographer.id();
    }

    public EffectCategory slotCategory() {
        return slotCategory;
    }

    public UUID ownerPlayerId() {
        return ownerPlayerId;
    }

    public UUID privateViewer() {
        return privateViewer;
    }

    public boolean isContinuous() {
        return continuous;
    }

    public boolean isPreview() {
        return preview;
    }

    public boolean isAmbientAura() {
        return continuous && !preview && slotCategory == EffectCategory.AURA;
    }

    public boolean isClosed() {
        return closed;
    }

    public boolean isFinished() {
        return closed || (!continuous && elapsedTicks >= durationTicks);
    }

    public boolean isPausedByLod() {
        return pausedByLod;
    }

    public String worldName() {
        return worldName;
    }

    public double anchorX() {
        return anchorX;
    }

    public double anchorY() {
        return anchorY;
    }

    public double anchorZ() {
        return anchorZ;
    }

    public FrameContext frameContext() {
        return frameContext;
    }

    public FrameOutput frameOutput() {
        return frameOutput;
    }

    public void updateAnchor(
            String worldName,
            double x,
            double y,
            double z,
            double groundY,
            float yawDeg,
            float pitchDeg
    ) {
        this.worldName = worldName;
        this.anchorX = x;
        this.anchorY = y;
        this.anchorZ = z;
        this.groundY = groundY;
        this.yawDeg = yawDeg;
        this.pitchDeg = pitchDeg;
    }

    public void prepareFrame(
            float velocityX,
            float velocityY,
            float velocityZ,
            float horizontalSpeed,
            boolean sprinting,
            boolean airborne,
            int allowedDisplaySlots,
            float particleDensity
    ) {
        frameContext.anchorX = anchorX;
        frameContext.anchorY = anchorY;
        frameContext.anchorZ = anchorZ;
        frameContext.groundY = groundY;
        frameContext.yawDeg = yawDeg;
        frameContext.pitchDeg = pitchDeg;
        frameContext.velocityX = velocityX;
        frameContext.velocityY = velocityY;
        frameContext.velocityZ = velocityZ;
        frameContext.horizontalSpeed = horizontalSpeed;
        frameContext.sprinting = sprinting;
        frameContext.airborne = airborne;
        frameContext.preview = preview;
        frameContext.tick = elapsedTicks;
        frameContext.durationTicks = durationTicks;
        frameContext.progress = continuous
                ? ((elapsedTicks % durationTicks) / (float) durationTicks)
                : Math.min(1.0f, elapsedTicks / (float) Math.max(1, durationTicks - 1));
        frameContext.allowedDisplaySlots = Math.min(allowedDisplaySlots, choreographer.maxDisplaySlots());
        frameContext.particleDensity = particleDensity;
    }

    public void advanceTick() {
        elapsedTicks++;
    }

    /**
     * Ensures virtual PacketDisplayHandles exist up to activeSlots and releases excess slots if LOD dropped.
     */
    public void ensureHandles(PacketDisplayManager displayManager, int activeSlots) {
        List<DisplaySpec> specs = choreographer.displaySpecs();
        int cap = Math.min(activeSlots, specs.size());
        for (int i = 0; i < handles.size(); i++) {
            PacketDisplayHandle existing = handles.get(i);
            if (i < cap) {
                if (existing == null || existing.isDestroyed()) {
                    PacketDisplayHandle created = displayManager.createDisplay(
                            specs.get(i),
                            worldName,
                            anchorX,
                            anchorY,
                            anchorZ,
                            privateViewer
                    );
                    handles.set(i, created);
                }
            } else if (existing != null) {
                displayManager.destroyDisplay(existing);
                handles.set(i, null);
            }
        }
    }

    public PacketDisplayHandle handleAt(int slot) {
        return (slot >= 0 && slot < handles.size()) ? handles.get(slot) : null;
    }

    public void setPausedByLod(boolean paused, PacketDisplayManager displayManager) {
        if (this.pausedByLod == paused) {
            return;
        }
        this.pausedByLod = paused;
        if (paused) {
            releaseHandles(displayManager);
        }
    }

    public void releaseHandles(PacketDisplayManager displayManager) {
        List<PacketDisplayHandle> active = null;
        for (int i = 0; i < handles.size(); i++) {
            PacketDisplayHandle h = handles.get(i);
            if (h != null) {
                if (active == null) {
                    active = new ArrayList<>();
                }
                active.add(h);
                handles.set(i, null);
            }
        }
        if (active != null && !active.isEmpty()) {
            displayManager.destroyDisplays(active);
        }
    }

    public void close(PacketDisplayManager displayManager) {
        if (closed) {
            return;
        }
        closed = true;
        releaseHandles(displayManager);
    }
}
