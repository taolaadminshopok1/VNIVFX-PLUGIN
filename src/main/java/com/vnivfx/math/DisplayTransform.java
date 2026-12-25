package com.vnivfx.math;

/**
 * Reusable mutable Display Entity transform state for zero-GC frame evaluation.
 * Encapsulates translation, left/right quaternion rotations, scale, interpolation timing,
 * brightness, glow override, and optional world-relative anchor offsets.
 */
public final class DisplayTransform {

    public static final byte BILLBOARD_FIXED = 0;
    public static final byte BILLBOARD_VERTICAL = 1;
    public static final byte BILLBOARD_HORIZONTAL = 2;
    public static final byte BILLBOARD_CENTER = 3;

    public final Vec3f translation = new Vec3f();
    public final Quaternionf leftRotation = new Quaternionf();
    public final Vec3f scale = new Vec3f(1.0f, 1.0f, 1.0f);
    public final Quaternionf rightRotation = new Quaternionf();

    public float worldOffsetX;
    public float worldOffsetY;
    public float worldOffsetZ;
    public float yawDeg;
    public float pitchDeg;

    public int interpolationDelay;
    public int transformationDuration = 3;
    public int posRotDuration = 3;
    public byte billboard = BILLBOARD_FIXED;
    public int brightnessOverride = (15 << 4) | (15 << 20);
    public float viewRange = 1.0f;
    public float shadowRadius = 0.0f;
    public int glowColorOverride = -1;
    public boolean glowing = false;
    public boolean visible = true;

    public DisplayTransform reset() {
        translation.set(0.0f, 0.0f, 0.0f);
        leftRotation.identity();
        scale.set(1.0f, 1.0f, 1.0f);
        rightRotation.identity();
        worldOffsetX = 0.0f;
        worldOffsetY = 0.0f;
        worldOffsetZ = 0.0f;
        yawDeg = 0.0f;
        pitchDeg = 0.0f;
        interpolationDelay = 0;
        transformationDuration = 3;
        posRotDuration = 3;
        billboard = BILLBOARD_FIXED;
        brightnessOverride = (15 << 4) | (15 << 20);
        viewRange = 1.0f;
        shadowRadius = 0.0f;
        glowColorOverride = -1;
        glowing = false;
        visible = true;
        return this;
    }

    public DisplayTransform setHidden() {
        visible = false;
        scale.set(0.0f, 0.0f, 0.0f);
        return this;
    }

    public DisplayTransform copyFrom(DisplayTransform other) {
        this.translation.set(other.translation);
        this.leftRotation.set(other.leftRotation);
        this.scale.set(other.scale);
        this.rightRotation.set(other.rightRotation);
        this.worldOffsetX = other.worldOffsetX;
        this.worldOffsetY = other.worldOffsetY;
        this.worldOffsetZ = other.worldOffsetZ;
        this.yawDeg = other.yawDeg;
        this.pitchDeg = other.pitchDeg;
        this.interpolationDelay = other.interpolationDelay;
        this.transformationDuration = other.transformationDuration;
        this.posRotDuration = other.posRotDuration;
        this.billboard = other.billboard;
        this.brightnessOverride = other.brightnessOverride;
        this.viewRange = other.viewRange;
        this.shadowRadius = other.shadowRadius;
        this.glowColorOverride = other.glowColorOverride;
        this.glowing = other.glowing;
        this.visible = other.visible;
        return this;
    }

    public boolean isFinite() {
        return translation.isFinite()
                && leftRotation.isFinite()
                && scale.isFinite()
                && rightRotation.isFinite()
                && Float.isFinite(worldOffsetX)
                && Float.isFinite(worldOffsetY)
                && Float.isFinite(worldOffsetZ)
                && Float.isFinite(yawDeg)
                && Float.isFinite(pitchDeg)
                && Float.isFinite(viewRange)
                && Float.isFinite(shadowRadius);
    }

    public void sanitize() {
        translation.sanitize(0.0f);
        leftRotation.sanitize();
        scale.sanitize(0.0f);
        if (!visible) {
            scale.set(0.0f, 0.0f, 0.0f);
        }
        rightRotation.sanitize();
        if (!Float.isFinite(worldOffsetX)) {
            worldOffsetX = 0.0f;
        }
        if (!Float.isFinite(worldOffsetY)) {
            worldOffsetY = 0.0f;
        }
        if (!Float.isFinite(worldOffsetZ)) {
            worldOffsetZ = 0.0f;
        }
        if (!Float.isFinite(yawDeg)) {
            yawDeg = 0.0f;
        }
        if (!Float.isFinite(pitchDeg)) {
            pitchDeg = 0.0f;
        }
        if (!Float.isFinite(viewRange) || viewRange < 0.0f) {
            viewRange = 1.0f;
        }
        if (!Float.isFinite(shadowRadius) || shadowRadius < 0.0f) {
            shadowRadius = 0.0f;
        }
        if (interpolationDelay < 0) {
            interpolationDelay = 0;
        }
        if (transformationDuration < 0) {
            transformationDuration = 0;
        }
        if (posRotDuration < 0) {
            posRotDuration = 0;
        }
    }
}
