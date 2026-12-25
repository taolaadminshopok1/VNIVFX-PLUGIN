package com.vnivfx.preset.aura;

import com.vnivfx.engine.FrameContext;
import com.vnivfx.engine.FrameOutput;
import com.vnivfx.engine.ParticleCue;
import com.vnivfx.engine.PresetChoreographer;
import com.vnivfx.engine.PresetId;
import com.vnivfx.math.DisplayTransform;
import com.vnivfx.math.TrigLut;
import com.vnivfx.math.Vec3f;
import com.vnivfx.packet.DisplaySpec;
import com.vnivfx.preset.PresetHelper;

import java.util.List;

/**
 * FROST_CROWN — Levitating crystalline diadem of blue-ice & packed-ice spires orbiting crown height,
 * tilting gracefully with yaw turns and flaring outward during jumps or sprints.
 */
public final class FrostCrownPreset implements PresetChoreographer {

    private static final int SPIRES = 8;

    private final List<DisplaySpec> specs;
    private final Vec3f scratchHalf = new Vec3f();

    public FrostCrownPreset() {
        DisplaySpec[] arr = new DisplaySpec[SPIRES];
        for (int i = 0; i < SPIRES; i++) {
            String mat = (i % 2 == 0) ? "minecraft:blue_ice" : "minecraft:packed_ice";
            arr[i] = DisplaySpec.block(mat)
                    .interpolation(3, 2).glow(0x7DD3FC).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.FROST_CROWN;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, SPIRES);
        float flare = ctx.airborne ? 0.28f : (ctx.sprinting ? 0.14f : 0.0f);
        float radius = 0.56f + flare;
        float baseY = 2.18f + 0.08f * TrigLut.sinDeg(ctx.tick * 9.0f) + (ctx.airborne ? 0.14f : 0.0f);
        float spin = ctx.tick * (ctx.sprinting ? 8.0f : 4.5f) - ctx.yawDeg * 0.4f;

        for (int i = 0; i < SPIRES; i++) {
            if (i >= slots) {
                break;
            }
            DisplayTransform t = out.transform(i);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = (i % 2 == 0) ? 0x38BDF8 : 0xBAE6FD;

            float angle = (360.0f / SPIRES) * i + spin;
            float bob = 0.06f * TrigLut.sinDeg(ctx.tick * 12.0f + i * 90.0f);
            boolean tall = (i % 2 == 0);
            float h = (tall ? 0.38f : 0.24f) + (ctx.airborne ? 0.10f : 0.0f);
            float w = tall ? 0.12f : 0.10f;
            float outwardTilt = tall ? -18.0f - flare * 45.0f : -10.0f;

            t.leftRotation.setFromEulerYXZDeg(-angle, 0.0f, outwardTilt);
            PresetHelper.placeCenteredBlock(t,
                    TrigLut.cosDeg(angle) * radius,
                    baseY + bob,
                    TrigLut.sinDeg(angle) * radius,
                    w, h, w, scratchHalf);
        }

        if (ctx.tick % 3 == 0) {
            out.emitParticle(ParticleCue.Kind.SNOWFLAKE, 0.0, baseY + 0.05, 0.0, 0.5f, 0.02f, 2);
            out.emitDust(0.0, baseY, 0.0, 0.45f, 2, 0x7DD3FC, 0.85f);
        }
    }
}
