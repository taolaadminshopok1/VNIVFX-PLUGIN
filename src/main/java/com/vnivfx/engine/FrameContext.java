package com.vnivfx.engine;

/**
 * Reusable zero-GC frame input context passed into every PresetChoreographer on tick evaluation.
 */
public final class FrameContext {

    public double anchorX;
    public double anchorY;
    public double anchorZ;
    public double groundY;

    public float yawDeg;
    public float pitchDeg;

    public float velocityX;
    public float velocityY;
    public float velocityZ;
    public float horizontalSpeed;

    public boolean sprinting;
    public boolean airborne;
    public boolean preview;

    public int tick;
    public int durationTicks;
    public float progress;
    public int allowedDisplaySlots;
    public float particleDensity;

    public void reset() {
        anchorX = 0.0;
        anchorY = 0.0;
        anchorZ = 0.0;
        groundY = 0.0;
        yawDeg = 0.0f;
        pitchDeg = 0.0f;
        velocityX = 0.0f;
        velocityY = 0.0f;
        velocityZ = 0.0f;
        horizontalSpeed = 0.0f;
        sprinting = false;
        airborne = false;
        preview = false;
        tick = 0;
        durationTicks = 1;
        progress = 0.0f;
        allowedDisplaySlots = 32;
        particleDensity = 1.0f;
    }

    /**
     * Vertical offset from anchorY down to sampled ground surface (typically <= 0).
     */
    public float groundDeltaY() {
        double delta = groundY - anchorY;
        if (!Double.isFinite(delta)) {
            return 0.0f;
        }
        return (float) Math.max(-6.0, Math.min(3.0, delta));
    }
}
