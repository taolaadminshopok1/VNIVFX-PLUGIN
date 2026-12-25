package com.vnivfx.preset.trail;

import com.vnivfx.engine.FrameContext;
import com.vnivfx.engine.FrameOutput;
import com.vnivfx.engine.ParticleCue;
import com.vnivfx.engine.PresetChoreographer;
import com.vnivfx.engine.PresetId;
import com.vnivfx.math.DisplayTransform;
import com.vnivfx.math.Easing;
import com.vnivfx.math.TrigLut;
import com.vnivfx.math.Vec3f;
import com.vnivfx.packet.DisplaySpec;
import com.vnivfx.preset.PresetHelper;

import java.util.List;

/**
 * FROST_STEP — Terrain-snapped hexagonal ice & snow crystal footprint plates laid along the
 * player's movement path at sampled ground surface height (ctx.groundY), melting via EASE_OUT_EXPO.
 */
public final class FrostStepPreset implements PresetChoreographer {

    private static final int PLATES = 8;

    private final List<DisplaySpec> specs;
    private final Vec3f dir = new Vec3f();
    private final Vec3f right = new Vec3f();
    private final Vec3f scratchHalf = new Vec3f();

    public FrostStepPreset() {
        DisplaySpec[] arr = new DisplaySpec[PLATES];
        for (int i = 0; i < PLATES; i++) {
            String mat = switch (i % 3) {
                case 0 -> "minecraft:blue_ice";
                case 1 -> "minecraft:packed_ice";
                default -> "minecraft:light_blue_stained_glass";
            };
            arr[i] = DisplaySpec.block(mat)
                    .interpolation(2, 2).glow(0x67E8F9).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.FROST_STEP;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, PLATES);
        float speed = PrismRibbonPreset.resolveTrailDirection(ctx, dir, right);
        float active = ctx.preview ? 1.0f : Math.min(1.0f, speed / 0.12f);
        float groundY = ctx.groundDeltaY();

        // Cycle plates smoothly so footprints appear beneath alternating left/right stride steps and melt away
        for (int i = 0; i < PLATES; i++) {
            if (i >= slots) {
                break;
            }
            DisplayTransform t = out.transform(i);
            t.transformationDuration = 2;
            t.glowing = true;
            t.glowColorOverride = (i % 2 == 0) ? 0x38BDF8 : 0x67E8F9;

            if (active < 0.12f) {
                t.setHidden();
                continue;
            }

            float age = ((ctx.tick * 0.14f) + (i / (float) PLATES)) % 1.0f;
            float emerge = Easing.EASE_OUT_BACK.apply(PresetHelper.phase(age, 0.0f, 0.22f));
            float melt = 1.0f - Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(age, 0.55f, 1.0f));
            float scale = emerge * melt * active;

            float side = (i % 2 == 0) ? -0.26f : 0.26f;
            float distBehind = 0.18f + age * (2.4f + speed * 2.5f);

            float wx = -dir.x * distBehind + right.x * side;
            float wz = -dir.z * distBehind + right.z * side;
            float wy = groundY + 0.04f;

            float rotY = (i * 45.0f) + ctx.yawDeg;
            t.leftRotation.setFromEulerYXZDeg(rotY, 0.0f, 0.0f);
            PresetHelper.placeCenteredBlock(t, wx, wy, wz,
                    0.46f * scale, 0.06f * scale, 0.46f * scale, scratchHalf);
        }

        if (active >= 0.15f && ctx.tick % 2 == 0) {
            out.emitParticle(ParticleCue.Kind.SNOWFLAKE, -dir.x * 0.5, groundY + 0.15, -dir.z * 0.5, 0.35f, 0.02f, 3);
            out.emitDust(-dir.x * 0.7, groundY + 0.10, -dir.z * 0.7, 0.3f, 2, 0x67E8F9, 0.9f);
        }
    }
}
