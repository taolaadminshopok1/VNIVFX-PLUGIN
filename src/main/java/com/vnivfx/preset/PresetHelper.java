package com.vnivfx.preset;

import com.vnivfx.math.DisplayTransform;
import com.vnivfx.math.Quaternionf;
import com.vnivfx.math.TrigLut;
import com.vnivfx.math.Vec3f;

/**
 * Zero-GC geometry helpers for centering BlockDisplay pivots, computing yaw basis vectors,
 * and mapping 3-act choreography sub-progress safely.
 */
public final class PresetHelper {

    private PresetHelper() {
    }

    /**
     * Positions a BlockDisplay so its geometric center sits at (cx, cy, cz) after scaling (sx, sy, sz)
     * and leftRotation are applied, avoiding Minecraft's default (0,0,0) corner pivot wobble.
     */
    public static void placeCenteredBlock(
            DisplayTransform t,
            float cx, float cy, float cz,
            float sx, float sy, float sz,
            Vec3f scratchHalf
    ) {
        t.scale.set(sx, sy, sz);
        scratchHalf.set(-0.5f * sx, -0.5f * sy, -0.5f * sz);
        t.leftRotation.rotateVector(scratchHalf, scratchHalf);
        t.translation.set(cx + scratchHalf.x, cy + scratchHalf.y, cz + scratchHalf.z);
        t.visible = (sx > 0.002f && sy > 0.002f && sz > 0.002f);
    }

    /**
     * Positions an ItemDisplay or TextDisplay (already centered natively) at (cx, cy, cz).
     */
    public static void placeCenteredItem(
            DisplayTransform t,
            float cx, float cy, float cz,
            float sx, float sy, float sz
    ) {
        t.scale.set(sx, sy, sz);
        t.translation.set(cx, cy, cz);
        t.visible = (sx > 0.002f && sy > 0.002f && sz > 0.002f);
    }

    /**
     * Maps global progress p in [0, 1] into a local sub-interval [start, end] clamped to [0, 1].
     */
    public static float phase(float p, float start, float end) {
        if (end <= start) {
            return p >= end ? 1.0f : 0.0f;
        }
        return TrigLut.clamp01((p - start) / (end - start));
    }

    /**
     * Computes horizontal forward vector (fx, fz) and right vector (rx, rz) from Minecraft yaw degrees.
     * In Minecraft: yaw 0 -> +Z, yaw 90 -> -X, yaw 180 -> -Z, yaw 270 -> +X.
     */
    public static void horizontalBasis(float yawDeg, Vec3f forwardOut, Vec3f rightOut) {
        float fx = -TrigLut.sinDeg(yawDeg);
        float fz = TrigLut.cosDeg(yawDeg);
        forwardOut.set(fx, 0.0f, fz);
        // Right = forward x up(0,1,0) = (-fz, 0, fx)
        rightOut.set(-fz, 0.0f, fx);
    }

    /**
     * Composes yaw (Y) then tilt (X) then roll (Z) cleanly into target quaternion using scratch.
     */
    public static void composeAxisTiltSpin(
            Quaternionf target,
            float tiltAxisX, float tiltAxisY, float tiltAxisZ, float tiltDeg,
            float spinDeg,
            Quaternionf scratch
    ) {
        target.setFromAxisAngleDeg(tiltAxisX, tiltAxisY, tiltAxisZ, tiltDeg);
        scratch.setFromAxisAngleDeg(0.0f, 1.0f, 0.0f, spinDeg);
        target.mul(scratch);
    }
}
