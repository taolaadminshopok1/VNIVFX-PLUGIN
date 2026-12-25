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
 * SOLAR_CORONA — Radiant rotating sun-crest blades mounted behind the player's shoulders
 * with a pulsing golden core halo that flares brightly when sprinting or airborne.
 */
public final class SolarCoronaPreset implements PresetChoreographer {

    private static final int SUN_RAYS = 8;
    private static final int CORE_RING = 2;
    private static final int TOTAL_SLOTS = SUN_RAYS + CORE_RING;

    private final List<DisplaySpec> specs;
    private final Vec3f forward = new Vec3f();
    private final Vec3f right = new Vec3f();
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf yawQuat = new Quaternionf();
    private final Quaternionf rayQuat = new Quaternionf();

    public SolarCoronaPreset() {
        DisplaySpec[] arr = new DisplaySpec[TOTAL_SLOTS];
        for (int i = 0; i < SUN_RAYS; i++) {
            String mat = (i % 2 == 0) ? "minecraft:gold_block" : "minecraft:orange_stained_glass";
            arr[i] = DisplaySpec.block(mat)
                    .interpolation(3, 2).glow(0xFB923C).build();
        }
        arr[SUN_RAYS] = DisplaySpec.block("minecraft:glowstone")
                .interpolation(3, 2).glow(0xFDE047).build();
        arr[SUN_RAYS + 1] = DisplaySpec.item("minecraft:blaze_powder")
                .interpolation(3, 2).glow(0xF97316).build();
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.SOLAR_CORONA;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, TOTAL_SLOTS);
        PresetHelper.horizontalBasis(ctx.yawDeg, forward, right);
        yawQuat.setFromAxisAngleDeg(0.0f, 1.0f, 0.0f, -ctx.yawDeg);

        float pulse = 1.0f + 0.14f * TrigLut.sinDeg(ctx.tick * 12.0f) + (ctx.sprinting ? 0.22f : 0.0f) + (ctx.airborne ? 0.18f : 0.0f);
        float spinSpeed = ctx.sprinting ? 10.5f : 5.5f;
        float backDist = 0.58f + ctx.horizontalSpeed * 0.4f;
        float centerY = 1.52f + (ctx.airborne ? 0.14f : 0.0f);

        for (int i = 0; i < SUN_RAYS; i++) {
            if (i >= slots) {
                break;
            }
            DisplayTransform t = out.transform(i);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = (i % 2 == 0) ? 0xFBBF24 : 0xFB923C;

            float angle = (360.0f / SUN_RAYS) * i + ctx.tick * spinSpeed;
            float r = (i % 2 == 0 ? 0.86f : 0.66f) * pulse;
            float localX = TrigLut.cosDeg(angle) * r;
            float localY = TrigLut.sinDeg(angle) * r;

            float wx = right.x * localX - forward.x * backDist;
            float wy = centerY + localY;
            float wz = right.z * localX - forward.z * backDist;

            rayQuat.setFromAxisAngleDeg(0.0f, 0.0f, 1.0f, angle - 90.0f);
            t.leftRotation.set(yawQuat).mul(rayQuat);
            float rayLen = (i % 2 == 0 ? 0.44f : 0.30f) * pulse;
            PresetHelper.placeCenteredBlock(t, wx, wy, wz, 0.12f, rayLen, 0.10f, scratchHalf);
        }

        if (slots > SUN_RAYS) {
            DisplayTransform core = out.transform(SUN_RAYS);
            core.transformationDuration = 3;
            core.glowing = true;
            core.glowColorOverride = 0xFDE047;
            rayQuat.setFromEulerYXZDeg(0.0f, 0.0f, ctx.tick * -8.0f);
            core.leftRotation.set(yawQuat).mul(rayQuat);
            float s = 0.34f * pulse;
            PresetHelper.placeCenteredBlock(core, -forward.x * backDist, centerY, -forward.z * backDist,
                    s, s, 0.12f, scratchHalf);
        }

        if (slots > SUN_RAYS + 1) {
            DisplayTransform item = out.transform(SUN_RAYS + 1);
            item.transformationDuration = 3;
            item.glowing = true;
            item.glowColorOverride = 0xF97316;
            item.leftRotation.setFromEulerYXZDeg(ctx.tick * 12.0f, 0.0f, 0.0f);
            PresetHelper.placeCenteredItem(item, -forward.x * (backDist + 0.12f), centerY, -forward.z * (backDist + 0.12f),
                    0.55f * pulse, 0.55f * pulse, 0.55f * pulse);
        }

        if (ctx.tick % 3 == 0) {
            out.emitParticle(ParticleCue.Kind.SMALL_FLAME, -forward.x * backDist, centerY, -forward.z * backDist,
                    0.45f, 0.03f, ctx.sprinting ? 4 : 2);
            out.emitDust(-forward.x * backDist, centerY, -forward.z * backDist, 0.55f, 2, 0xFB923C, 1.0f);
        }
    }
}
