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
 * EMBER_WAKE — Twin velocity-aligned blazing magma/gold ember chevrons and swirling flame sparks
 * fanning out behind a sprinting or moving player.
 */
public final class EmberWakePreset implements PresetChoreographer {

    private static final int PAIRS = 4; // 4 left + 4 right chevron wakes = 8 slots
    private static final int TOTAL_SLOTS = PAIRS * 2;

    private final List<DisplaySpec> specs;
    private final Vec3f dir = new Vec3f();
    private final Vec3f right = new Vec3f();
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf alignQuat = new Quaternionf();
    private final Quaternionf chevronQuat = new Quaternionf();

    public EmberWakePreset() {
        DisplaySpec[] arr = new DisplaySpec[TOTAL_SLOTS];
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            String mat = (i < 4) ? "minecraft:magma_block" : "minecraft:orange_stained_glass";
            arr[i] = DisplaySpec.block(mat)
                    .interpolation(2, 2).glow((i % 2 == 0) ? 0xF97316 : 0xFBBF24).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.EMBER_WAKE;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, TOTAL_SLOTS);
        float speed = PrismRibbonPreset.resolveTrailDirection(ctx, dir, right);
        float intensity = ctx.preview ? 1.0f : Math.min(1.0f, speed / 0.14f);
        float sprintBoost = ctx.sprinting ? 1.35f : 1.0f;

        alignQuat.setFromDirection(dir.x, 0.0f, dir.z);

        for (int p = 0; p < PAIRS; p++) {
            float frac = (p + 1) / (float) PAIRS;
            float back = 0.42f + p * (0.36f * sprintBoost);
            float spread = 0.24f + p * (0.20f * sprintBoost);
            float scale = (1.0f - frac * 0.62f) * intensity * (ctx.sprinting ? 1.15f : 0.95f);
            float flicker = 0.08f * TrigLut.sinDeg(ctx.tick * 24.0f + p * 75.0f);

            for (int s = 0; s < 2; s++) {
                int slot = p * 2 + s;
                if (slot >= slots) {
                    continue;
                }
                DisplayTransform t = out.transform(slot);
                t.transformationDuration = 2;
                t.glowing = true;
                t.glowColorOverride = (s == 0) ? 0xF97316 : 0xFBBF24;

                if (intensity < 0.12f) {
                    t.setHidden();
                    continue;
                }
                float side = (s == 0) ? -1.0f : 1.0f;
                float wx = -dir.x * back + right.x * (side * spread);
                float wy = 0.32f + p * 0.10f + flicker;
                float wz = -dir.z * back + right.z * (side * spread);

                chevronQuat.setFromEulerYXZDeg(side * -28.0f, 18.0f, side * 14.0f);
                t.leftRotation.set(alignQuat).mul(chevronQuat);

                PresetHelper.placeCenteredBlock(t, wx, wy, wz,
                        0.16f * scale, 0.14f * scale, 0.48f * scale, scratchHalf);
            }
        }

        if (intensity >= 0.15f && ctx.tick % 2 == 0) {
            out.emitParticle(ParticleCue.Kind.FLAME, -dir.x * 0.65, 0.35, -dir.z * 0.65, 0.32f, 0.05f, ctx.sprinting ? 4 : 2);
            out.emitDust(-dir.x * 0.9, 0.4, -dir.z * 0.9, 0.35f, 3, 0xF97316, 1.05f);
        }
    }
}
