package com.vnivfx.preset.aura;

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
 * SERAPH_WINGS — Continuous articulated dual 3D flapping wings.
 * Anchored cleanly behind the player's torso, aligned to player yaw, with wingbeat frequency,
 * sweep-back angle, and dihedral lift reacting dynamically to movement, sprinting, and jumping.
 */
public final class SeraphWingsPreset implements PresetChoreographer {

    private static final int FEATHERS_PER_WING = 6; // 5 primary/secondary quartz-gold blades + 1 golden tip item display
    private static final int TOTAL_SLOTS = FEATHERS_PER_WING * 2;

    private final List<DisplaySpec> specs;
    private final Vec3f forward = new Vec3f();
    private final Vec3f right = new Vec3f();
    private final Vec3f localPos = new Vec3f();
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf yawQuat = new Quaternionf();
    private final Quaternionf wingQuat = new Quaternionf();

    public SeraphWingsPreset() {
        DisplaySpec[] arr = new DisplaySpec[TOTAL_SLOTS];
        for (int side = 0; side < 2; side++) {
            int base = side * FEATHERS_PER_WING;
            arr[base] = DisplaySpec.block("minecraft:gold_block")
                    .interpolation(3, 2).glow(0xFDE68A).build();
            arr[base + 1] = DisplaySpec.block("minecraft:quartz_block")
                    .interpolation(3, 2).glow(0xFEF3C7).build();
            arr[base + 2] = DisplaySpec.block("minecraft:smooth_quartz")
                    .interpolation(3, 2).glow(0xFFFFFF).build();
            arr[base + 3] = DisplaySpec.block("minecraft:quartz_pillar")
                    .interpolation(3, 2).glow(0xFEF3C7).build();
            arr[base + 4] = DisplaySpec.block("minecraft:white_stained_glass")
                    .interpolation(3, 2).glow(0xFDE68A).build();
            arr[base + 5] = DisplaySpec.item("minecraft:feather")
                    .interpolation(3, 2).glow(0xFDE68A).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.SERAPH_WINGS;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, TOTAL_SLOTS);
        PresetHelper.horizontalBasis(ctx.yawDeg, forward, right);

        // Dynamic wingbeat frequency & sweep angle responding to sprint/jump/speed
        float flapSpeed = ctx.airborne ? 24.0f : (ctx.sprinting ? 18.0f : 9.5f);
        float flapAmp = ctx.airborne ? 28.0f : (ctx.sprinting ? 22.0f : 12.0f);
        float sweepBackBase = ctx.sprinting ? 34.0f : (ctx.horizontalSpeed > 0.08f ? 22.0f : 14.0f);
        float liftBoost = ctx.airborne ? 0.25f : 0.0f;

        float primaryBeat = TrigLut.sinDeg(ctx.tick * flapSpeed);
        float secondaryLag = TrigLut.sinDeg(ctx.tick * flapSpeed - 38.0f);
        yawQuat.setFromAxisAngleDeg(0.0f, 1.0f, 0.0f, -ctx.yawDeg);

        for (int sideIdx = 0; sideIdx < 2; sideIdx++) {
            float side = (sideIdx == 0) ? -1.0f : 1.0f;
            int base = sideIdx * FEATHERS_PER_WING;

            for (int f = 0; f < FEATHERS_PER_WING; f++) {
                int slot = base + f;
                if (slot >= slots) {
                    continue;
                }
                DisplayTransform t = out.transform(slot);
                t.transformationDuration = 3;
                t.posRotDuration = 2;
                t.glowing = true;
                t.glowColorOverride = (f == 0 || f == 5) ? 0xFBBF24 : 0xFEF3C7;

                // Articulated span outward along wing arm with cascading phase lag
                float frac = (f + 1) / (float) FEATHERS_PER_WING;
                float beat = (f < 2) ? primaryBeat : TrigLut.lerp(primaryBeat, secondaryLag, frac);
                float flapDeg = beat * flapAmp * (0.45f + 0.75f * frac);
                float sweepRad = (sweepBackBase + flapDeg * 0.45f) * TrigLut.DEG_TO_RAD;

                float span = 0.28f + f * 0.30f;
                float archY = 1.22f + liftBoost + TrigLut.sinDeg(frac * 135.0f) * 0.65f
                        + (beat * 0.22f * frac) - (f >= 4 ? 0.16f : 0.0f);
                float backOffset = 0.26f + span * TrigLut.sinRad(sweepRad);
                float sideOffset = side * (0.14f + span * TrigLut.cosRad(sweepRad));

                // Convert local (sideOffset along right, archY up, -backOffset behind player) to world offset
                float wx = right.x * sideOffset - forward.x * backOffset;
                float wy = archY;
                float wz = right.z * sideOffset - forward.z * backOffset;

                float rollDeg = side * (22.0f + f * 8.0f + flapDeg * 0.6f);
                float yawFanDeg = side * (sweepBackBase + flapDeg * 0.5f);
                wingQuat.setFromEulerYXZDeg(yawFanDeg, -8.0f - f * 3.0f, rollDeg);
                t.leftRotation.set(yawQuat).mul(wingQuat);

                if (f == 5) {
                    PresetHelper.placeCenteredItem(t, wx, wy, wz, 0.55f, 0.55f, 0.55f);
                } else {
                    float bladeLen = 0.62f + (2 - Math.abs(f - 2)) * 0.14f;
                    float bladeThick = (f == 0) ? 0.18f : 0.12f;
                    PresetHelper.placeCenteredBlock(t, wx, wy, wz, bladeLen, bladeThick, 0.08f, scratchHalf);
                }
            }
        }

        if (ctx.tick % (ctx.sprinting || ctx.airborne ? 2 : 5) == 0) {
            float wx = -forward.x * 0.45f;
            float wz = -forward.z * 0.45f;
            out.emitParticle(ParticleCue.Kind.END_ROD, wx, 1.35, wz, 0.55f, 0.03f, ctx.sprinting ? 3 : 1);
            out.emitDust(wx, 1.25, wz, 0.45f, 2, 0xFDE68A, 0.9f);
        }
    }
}
