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
 * PHANTOM_CLOAK — Layered dark-prismarine & cyan wraith mantle plumes trailing behind player yaw
 * and billowing dramatically upward and backward during sprints and jumps.
 */
public final class PhantomCloakPreset implements PresetChoreographer {

    private static final int PLUMES = 9;

    private final List<DisplaySpec> specs;
    private final Vec3f forward = new Vec3f();
    private final Vec3f right = new Vec3f();
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf yawQuat = new Quaternionf();
    private final Quaternionf billowQuat = new Quaternionf();

    public PhantomCloakPreset() {
        DisplaySpec[] arr = new DisplaySpec[PLUMES];
        for (int i = 0; i < PLUMES; i++) {
            String mat = switch (i % 3) {
                case 0 -> "minecraft:dark_prismarine";
                case 1 -> "minecraft:cyan_stained_glass";
                default -> "minecraft:black_stained_glass";
            };
            arr[i] = DisplaySpec.block(mat)
                    .interpolation(3, 2).glow(0x2DD4BF).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.PHANTOM_CLOAK;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, PLUMES);
        PresetHelper.horizontalBasis(ctx.yawDeg, forward, right);
        yawQuat.setFromAxisAngleDeg(0.0f, 1.0f, 0.0f, -ctx.yawDeg);

        float billowStrength = 1.0f + (ctx.sprinting ? 1.15f : ctx.horizontalSpeed * 2.5f) + (ctx.airborne ? 0.75f : 0.0f);
        billowStrength = Math.min(2.6f, billowStrength);

        // 3 columns (left, center, right) x 3 vertical tiers forming an articulated wraith cloak
        for (int i = 0; i < PLUMES; i++) {
            if (i >= slots) {
                break;
            }
            DisplayTransform t = out.transform(i);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = (i % 2 == 0) ? 0x14B8A6 : 0x2DD4BF;

            int col = (i % 3) - 1; // -1, 0, +1
            int tier = i / 3;      // 0 (shoulders), 1 (mid), 2 (hem)

            float wave = TrigLut.sinDeg(ctx.tick * (10.0f + billowStrength * 4.0f) - tier * 52.0f + col * 30.0f);
            float lateral = col * (0.28f + tier * 0.14f) + wave * 0.07f * (tier + 1);
            float back = 0.28f + tier * (0.18f * billowStrength) + wave * 0.08f * tier;
            float y = 1.42f - tier * (0.44f / (0.85f + 0.15f * billowStrength))
                    + (ctx.airborne ? 0.14f * tier : 0.0f)
                    + wave * 0.05f;

            float wx = right.x * lateral - forward.x * back;
            float wz = right.z * lateral - forward.z * back;

            float pitchBillow = 12.0f + tier * 14.0f * billowStrength + wave * 12.0f;
            float rollSway = col * 10.0f + wave * 8.0f;
            billowQuat.setFromEulerYXZDeg(0.0f, pitchBillow, rollSway);
            t.leftRotation.set(yawQuat).mul(billowQuat);

            float width = 0.26f + tier * 0.07f;
            float height = 0.42f;
            PresetHelper.placeCenteredBlock(t, wx, y, wz, width, height, 0.07f, scratchHalf);
        }

        if (ctx.tick % 3 == 0) {
            out.emitParticle(ParticleCue.Kind.SOUL_FIRE_FLAME, -forward.x * 0.55f, 0.9, -forward.z * 0.55f,
                    0.35f, 0.03f, ctx.sprinting ? 3 : 2);
            out.emitDust(-forward.x * 0.65f, 0.75, -forward.z * 0.65f, 0.4f, 2, 0x2DD4BF, 0.95f);
        }
    }
}
