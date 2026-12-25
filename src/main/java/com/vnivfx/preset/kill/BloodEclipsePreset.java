package com.vnivfx.preset.kill;

import com.vnivfx.engine.FrameContext;
import com.vnivfx.engine.FrameOutput;
import com.vnivfx.engine.ParticleCue;
import com.vnivfx.engine.PresetChoreographer;
import com.vnivfx.engine.PresetId;
import com.vnivfx.math.DisplayTransform;
import com.vnivfx.math.Easing;
import com.vnivfx.math.Quaternionf;
import com.vnivfx.math.TrigLut;
import com.vnivfx.math.Vec3f;
import com.vnivfx.packet.DisplaySpec;
import com.vnivfx.preset.PresetHelper;

import java.util.List;

/**
 * BLOOD_ECLIPSE — 3-act kill effect:
 * Act 1 (0.00-0.30) Charge: Twin crimson crescent arcs converging around an obsidian moon core.
 * Act 2 (0.30-0.62) Impact Shockwave: Blood-moon torus ring expanding along ground + erupting obsidian lances.
 * Act 3 (0.62-1.00) Afterglow: Eclipsed corona spinning slowly while bleeding crimson ash.
 */
public final class BloodEclipsePreset implements PresetChoreographer {

    private static final int ECLIPSE_RING = 8;
    private static final int LANCE_COUNT = 6;
    private static final int MOON_CORE = 0;
    private static final int RING_START = 1;
    private static final int LANCE_START = RING_START + ECLIPSE_RING;

    private final List<DisplaySpec> specs;
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf scratchQuat = new Quaternionf();

    public BloodEclipsePreset() {
        DisplaySpec[] arr = new DisplaySpec[1 + ECLIPSE_RING + LANCE_COUNT];
        arr[MOON_CORE] = DisplaySpec.block("minecraft:black_concrete")
                .interpolation(3, 2).glow(0xDC2626).build();
        for (int i = 0; i < ECLIPSE_RING; i++) {
            arr[RING_START + i] = DisplaySpec.block((i % 2 == 0) ? "minecraft:redstone_block" : "minecraft:red_stained_glass")
                    .interpolation(3, 2).glow(0xEF4444).build();
        }
        for (int i = 0; i < LANCE_COUNT; i++) {
            arr[LANCE_START + i] = DisplaySpec.block("minecraft:obsidian")
                    .interpolation(2, 2).glow(0x991B1B).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.BLOOD_ECLIPSE;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, specs.size());
        float p = TrigLut.clamp01(ctx.progress);
        float groundY = ctx.groundDeltaY();

        float act1 = PresetHelper.phase(p, 0.0f, 0.30f);
        float act2 = PresetHelper.phase(p, 0.30f, 0.62f);
        float act3 = PresetHelper.phase(p, 0.62f, 1.0f);

        // Slot 0: Dark Eclipse Core Orb
        if (slots > MOON_CORE) {
            DisplayTransform core = out.transform(MOON_CORE);
            core.transformationDuration = 3;
            core.glowing = true;
            core.glowColorOverride = 0xDC2626;
            float s;
            float y = groundY + 1.85f;
            if (p < 0.30f) {
                s = TrigLut.lerp(0.15f, 1.05f, Easing.EASE_IN_OUT_CUBIC.apply(act1));
            } else if (p < 0.62f) {
                s = TrigLut.lerp(1.05f, 1.35f, Easing.EASE_OUT_BACK.apply(act2));
            } else {
                s = TrigLut.lerp(1.35f, 0.0f, Easing.EASE_OUT_EXPO.apply(act3));
                y += 0.65f * act3;
            }
            core.leftRotation.setFromEulerYXZDeg(ctx.tick * 8.0f, 35.0f, ctx.tick * 6.0f);
            PresetHelper.placeCenteredBlock(core, 0.0f, y, 0.0f, s, s, s, scratchHalf);
        }

        // Slots 1..8: Crimson Eclipse Corona Ring
        for (int i = 0; i < ECLIPSE_RING; i++) {
            int slot = RING_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = 0xEF4444;
            float angle = (360.0f / ECLIPSE_RING) * i + ctx.tick * 11.0f;
            float r;
            float y;
            float s;
            if (p < 0.30f) {
                float e = Easing.EASE_IN_OUT_CUBIC.apply(act1);
                r = TrigLut.lerp(2.7f, 1.0f, e);
                y = groundY + 1.85f + 0.4f * TrigLut.sinDeg(angle);
                s = TrigLut.lerp(0.2f, 0.46f, e);
            } else if (p < 0.62f) {
                float e = Easing.EASE_OUT_EXPO.apply(act2);
                r = TrigLut.lerp(1.0f, 3.2f, e);
                y = groundY + TrigLut.lerp(1.85f, 0.35f, e);
                s = TrigLut.lerp(0.46f, 0.62f, e);
            } else {
                float fade = 1.0f - Easing.EASE_OUT_CUBIC.apply(act3);
                r = 3.2f - 0.8f * act3;
                y = groundY + 0.35f + 1.8f * act3;
                s = 0.62f * fade;
            }
            PresetHelper.composeAxisTiltSpin(t.leftRotation, 0.0f, 0.0f, 1.0f, 32.0f, -angle, scratchQuat);
            PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * r, y, TrigLut.sinDeg(angle) * r,
                    s * 1.15f, s * 0.25f, s * 0.45f, scratchHalf);
        }

        // Slots 9..14: Obsidian Blood Lances erupting from ground in Act 2
        for (int i = 0; i < LANCE_COUNT; i++) {
            int slot = LANCE_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 2;
            t.glowing = true;
            t.glowColorOverride = 0x991B1B;
            if (p < 0.30f) {
                t.setHidden();
                continue;
            }
            float angle = (360.0f / LANCE_COUNT) * i + 15.0f;
            float e = Easing.EASE_OUT_BACK.apply(PresetHelper.phase(p, 0.30f, 0.58f));
            float fade = (p < 0.62f) ? 1.0f : (1.0f - Easing.EASE_IN_CUBIC.apply(act3));
            float r = TrigLut.lerp(1.1f, 2.5f, e);
            float len = 2.15f * e * fade;
            float w = 0.24f * fade;
            t.leftRotation.setFromEulerYXZDeg(-angle, 0.0f, -26.0f);
            PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * r, groundY + len * 0.45f, TrigLut.sinDeg(angle) * r,
                    w, len, w, scratchHalf);
        }

        if (ctx.tick == 0) {
            out.emitAudio(
                    "entity.wither.spawn", 0.4f, 0.55f,
                    "block.nether_wart.break", 0.9f, 0.7f,
                    "block.soul_sand.step", 0.8f, 0.65f, 5
            );
        } else if (ctx.tick == 17) {
            out.emitAudio(
                    "entity.ravager.roar", 0.65f, 0.55f,
                    "entity.warden.heartbeat", 0.95f, 0.85f,
                    "block.respawn_anchor.ambient", 0.6f, 0.75f, 6
            );
            out.emitDust(0.0, groundY + 1.4, 0.0, 1.0f, 18, 0xDC2626, 1.6f);
            out.emitParticle(ParticleCue.Kind.CRIMSON_SPORE, 0.0, groundY + 1.5, 0.0, 1.2f, 0.1f, 16);
        } else if (ctx.tick == 36) {
            out.emitAudio(
                    "entity.warden.heartbeat", 0.75f, 0.65f,
                    "block.basalt.break", 0.6f, 0.8f,
                    "block.campfire.crackle", 0.55f, 0.7f, 4
            );
        }

        if (ctx.tick % 2 == 0) {
            out.emitDust(0.0, groundY + 1.6, 0.0, 0.8f, 5, 0xEF4444, 1.35f);
            out.emitParticle(ParticleCue.Kind.CRIMSON_SPORE, 0.0, groundY + 1.2, 0.0, 0.9f, 0.04f, 4);
        }
    }
}
