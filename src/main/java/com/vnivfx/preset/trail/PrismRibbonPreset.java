package com.vnivfx.preset.trail;

import com.vnivfx.engine.FrameContext;
import com.vnivfx.engine.FrameOutput;
import com.vnivfx.engine.ParticleCue;
import com.vnivfx.engine.PresetChoreographer;
import com.vnivfx.engine.PresetId;
import com.vnivfx.math.DisplayTransform;
import com.vnivfx.math.Quaternionf;
import com.vnivfx.math.TrigLut;
import com.vnivfx.math.Vec3f;
import com.vnivfx.packet.DisplaySpec;
import com.vnivfx.preset.PresetHelper;

import java.util.List;

/**
 * PRISM_RIBBON — Velocity-aligned twisting prismatic glass & amethyst ribbon segments
 * streaming cleanly along the player's movement vector using quaternion direction alignment.
 */
public final class PrismRibbonPreset implements PresetChoreographer {

    private static final int SEGMENTS = 8;
    private static final int[] PRISM_PALETTE = {
            0xC084FC, 0x818CF8, 0x38BDF8, 0x34D399,
            0xFBBF24, 0xFB7185, 0xA78BFA, 0x22D3EE
    };

    private final List<DisplaySpec> specs;
    private final Vec3f dir = new Vec3f();
    private final Vec3f right = new Vec3f();
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf alignQuat = new Quaternionf();
    private final Quaternionf twistQuat = new Quaternionf();

    public PrismRibbonPreset() {
        DisplaySpec[] arr = new DisplaySpec[SEGMENTS];
        String[] blocks = {
                "minecraft:purple_stained_glass",
                "minecraft:magenta_stained_glass",
                "minecraft:light_blue_stained_glass",
                "minecraft:cyan_stained_glass",
                "minecraft:lime_stained_glass",
                "minecraft:yellow_stained_glass",
                "minecraft:pink_stained_glass",
                "minecraft:amethyst_block"
        };
        for (int i = 0; i < SEGMENTS; i++) {
            arr[i] = DisplaySpec.block(blocks[i % blocks.length])
                    .interpolation(2, 2).glow(PRISM_PALETTE[i % PRISM_PALETTE.length]).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.PRISM_RIBBON;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, SEGMENTS);
        float effectiveSpeed = resolveTrailDirection(ctx, dir, right);

        // Velocity-aligned base orientation pointing along dir (+Z -> dir)
        alignQuat.setFromDirection(dir.x, dir.y, dir.z);

        float activeScale = ctx.preview ? 1.0f : Math.min(1.0f, effectiveSpeed / 0.14f);
        for (int i = 0; i < SEGMENTS; i++) {
            if (i >= slots) {
                break;
            }
            DisplayTransform t = out.transform(i);
            t.transformationDuration = 2;
            t.glowing = true;
            t.glowColorOverride = PRISM_PALETTE[i % PRISM_PALETTE.length];

            if (activeScale < 0.12f) {
                t.setHidden();
                continue;
            }
            float frac = (i + 1) / (float) SEGMENTS;
            float taper = (1.0f - frac * 0.72f) * activeScale;
            float trailDist = 0.35f + i * (0.28f + effectiveSpeed * 0.65f);
            float wave = TrigLut.sinDeg(ctx.tick * 18.0f - i * 42.0f) * (0.18f + 0.12f * frac);
            float verticalWave = TrigLut.cosDeg(ctx.tick * 14.0f - i * 35.0f) * 0.12f;

            float wx = -dir.x * trailDist + right.x * wave;
            float wy = 0.85f - dir.y * trailDist * 0.4f + verticalWave;
            float wz = -dir.z * trailDist + right.z * wave;

            twistQuat.setFromAxisAngleDeg(0.0f, 0.0f, 1.0f, ctx.tick * 12.0f - i * 28.0f);
            t.leftRotation.set(alignQuat).mul(twistQuat);

            PresetHelper.placeCenteredBlock(t, wx, wy, wz,
                    0.34f * taper, 0.07f * taper, 0.42f * taper, scratchHalf);
        }

        if (activeScale >= 0.18f && ctx.tick % 2 == 0) {
            int color = PRISM_PALETTE[(ctx.tick / 2) % PRISM_PALETTE.length];
            out.emitDust(-dir.x * 0.6, 0.85, -dir.z * 0.6, 0.25f, 3, color, 1.0f);
            out.emitParticle(ParticleCue.Kind.END_ROD, -dir.x * 0.9, 0.85, -dir.z * 0.9, 0.2f, 0.02f, 1);
        }
    }

    static float resolveTrailDirection(FrameContext ctx, Vec3f dirOut, Vec3f rightOut) {
        float vx = ctx.velocityX;
        float vy = ctx.velocityY;
        float vz = ctx.velocityZ;
        float speedSq = vx * vx + vz * vz;
        if (speedSq > 1.0e-4f) {
            float speed = (float) Math.sqrt(speedSq + vy * vy);
            float inv = 1.0f / Math.max(1.0e-5f, speed);
            dirOut.set(vx * inv, vy * inv * 0.5f, vz * inv).normalize();
            float hInv = 1.0f / (float) Math.sqrt(speedSq);
            rightOut.set(-vz * hInv, 0.0f, vx * hInv);
            return speed;
        }
        // Fallback for static preview or low velocity: align with yaw facing direction
        float fx = -TrigLut.sinDeg(ctx.yawDeg);
        float fz = TrigLut.cosDeg(ctx.yawDeg);
        dirOut.set(fx, 0.0f, fz);
        rightOut.set(-fz, 0.0f, fx);
        return ctx.preview ? 0.28f : ctx.horizontalSpeed;
    }
}
