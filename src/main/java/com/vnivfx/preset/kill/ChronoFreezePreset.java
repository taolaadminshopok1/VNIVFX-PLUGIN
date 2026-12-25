package com.vnivfx.preset.kill;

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
 * CHRONO_FREEZE — 3-act kill effect:
 * Act 1 (0.00-0.30) Charge: Dual concentric clock-face rings & copper/gold hands winding rapidly.
 * Act 2 (0.30-0.62) Impact Shockwave: Elastic time-stop snap locking hands & radiating emerald chrono wave.
 * Act 3 (0.62-1.00) Afterglow: Reverse-spin rewind dissolve into time-dust.
 */
public final class ChronoFreezePreset implements PresetChoreographer {

    private static final int DIAL_TICKS = 8;
    private static final int HOUR_HAND = 0;
    private static final int MINUTE_HAND = 1;
    private static final int HOURGLASS_CORE = 2;
    private static final int DIAL_START = 3;

    private final List<DisplaySpec> specs;
    private final Vec3f scratchHalf = new Vec3f();

    public ChronoFreezePreset() {
        DisplaySpec[] arr = new DisplaySpec[3 + DIAL_TICKS];
        arr[HOUR_HAND] = DisplaySpec.block("minecraft:gold_block")
                .interpolation(2, 2).glow(0xFBBF24).build();
        arr[MINUTE_HAND] = DisplaySpec.block("minecraft:oxidized_copper")
                .interpolation(2, 2).glow(0x34D399).build();
        arr[HOURGLASS_CORE] = DisplaySpec.block("minecraft:emerald_block")
                .interpolation(2, 2).glow(0x10B981).build();
        for (int i = 0; i < DIAL_TICKS; i++) {
            String mat = (i % 2 == 0) ? "minecraft:waxed_copper_block" : "minecraft:lime_stained_glass";
            arr[DIAL_START + i] = DisplaySpec.block(mat)
                    .interpolation(3, 2).glow(0x34D399).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.CHRONO_FREEZE;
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

        float dialY = groundY + 0.25f;

        // Slot 0 & 1: Sweeping Clock Hands (accelerate -> freeze elastic snap -> rewind)
        float handAngle;
        if (p < 0.30f) {
            handAngle = Easing.EASE_IN_CUBIC.apply(act1) * 420.0f;
        } else if (p < 0.62f) {
            handAngle = 420.0f + Easing.ELASTIC.apply(act2) * 30.0f;
        } else {
            handAngle = 450.0f - Easing.EASE_OUT_EXPO.apply(act3) * 360.0f;
        }
        float handFade = (p < 0.30f) ? Easing.EASE_OUT_BACK.apply(act1)
                : (p < 0.62f ? 1.0f : (1.0f - Easing.EASE_OUT_CUBIC.apply(act3)));

        if (slots > HOUR_HAND) {
            DisplayTransform h = out.transform(HOUR_HAND);
            h.transformationDuration = 2;
            h.glowing = true;
            h.glowColorOverride = 0xFBBF24;
            float a = handAngle * 0.5f;
            float len = 1.45f * handFade;
            h.leftRotation.setFromEulerYXZDeg(-a, 0.0f, 0.0f);
            PresetHelper.placeCenteredBlock(h, TrigLut.cosDeg(a) * len * 0.45f, dialY + 0.14f, TrigLut.sinDeg(a) * len * 0.45f,
                    len, 0.12f * handFade, 0.18f * handFade, scratchHalf);
        }

        if (slots > MINUTE_HAND) {
            DisplayTransform m = out.transform(MINUTE_HAND);
            m.transformationDuration = 2;
            m.glowing = true;
            m.glowColorOverride = 0x34D399;
            float len = 2.25f * handFade;
            m.leftRotation.setFromEulerYXZDeg(-handAngle, 0.0f, 0.0f);
            PresetHelper.placeCenteredBlock(m, TrigLut.cosDeg(handAngle) * len * 0.45f, dialY + 0.22f, TrigLut.sinDeg(handAngle) * len * 0.45f,
                    len, 0.10f * handFade, 0.14f * handFade, scratchHalf);
        }

        // Slot 2: Floating Hourglass Chrono Crystal
        if (slots > HOURGLASS_CORE) {
            DisplayTransform c = out.transform(HOURGLASS_CORE);
            c.transformationDuration = 2;
            c.glowing = true;
            c.glowColorOverride = 0x10B981;
            float s;
            float y = groundY + 1.8f;
            if (p < 0.30f) {
                s = TrigLut.lerp(0.15f, 0.72f, Easing.EASE_OUT_BACK.apply(act1));
            } else if (p < 0.62f) {
                s = 0.72f * (0.9f + 0.35f * Easing.ELASTIC.apply(act2));
            } else {
                s = 0.85f * (1.0f - Easing.EASE_OUT_EXPO.apply(act3));
                y += 0.7f * act3;
            }
            float spin = (p < 0.30f) ? ctx.tick * 18.0f : (p < 0.62f ? 18.0f * 17.0f : 18.0f * 17.0f - act3 * 540.0f);
            c.leftRotation.setFromEulerYXZDeg(spin, 45.0f, 45.0f);
            PresetHelper.placeCenteredBlock(c, 0.0f, y, 0.0f, s * 0.7f, s * 1.4f, s * 0.7f, scratchHalf);
        }

        // Slots 3..10: Terrain-Snapped Chrono Dial Ring Markers
        for (int i = 0; i < DIAL_TICKS; i++) {
            int slot = DIAL_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = (i % 2 == 0) ? 0xFBBF24 : 0x34D399;
            float baseAngle = (360.0f / DIAL_TICKS) * i;
            float spin = (p < 0.30f) ? baseAngle + ctx.tick * 6.0f
                    : (p < 0.62f ? baseAngle + 102.0f : baseAngle + 102.0f - act3 * 180.0f);
            float r;
            float sx;
            float sy;
            if (p < 0.30f) {
                float e = Easing.EASE_OUT_BACK.apply(act1);
                r = TrigLut.lerp(0.6f, 2.2f, e);
                sx = 0.55f * e;
                sy = 0.22f * e;
            } else if (p < 0.62f) {
                float e = Easing.ELASTIC.apply(act2);
                r = TrigLut.lerp(2.2f, 3.05f, e);
                sx = 0.65f;
                sy = 0.28f;
            } else {
                float fade = 1.0f - Easing.EASE_OUT_EXPO.apply(act3);
                r = TrigLut.lerp(3.05f, 0.4f, act3);
                sx = 0.65f * fade;
                sy = 0.28f * fade;
            }
            t.leftRotation.setFromEulerYXZDeg(-spin, 0.0f, 0.0f);
            PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(spin) * r, dialY + 0.08f, TrigLut.sinDeg(spin) * r,
                    sx, sy, 0.22f * (sx > 0.01f ? 1.0f : 0.0f), scratchHalf);
        }

        if (ctx.tick == 0) {
            out.emitAudio(
                    "block.note_block.hat", 0.9f, 1.4f,
                    "block.bell.use", 0.7f, 1.6f,
                    "block.amethyst_block.chime", 0.65f, 1.25f, 4
            );
        } else if (ctx.tick == 17) {
            out.emitAudio(
                    "block.bell.resonate", 0.95f, 0.65f,
                    "entity.illusioner.cast_spell", 0.85f, 0.7f,
                    "block.conduit.deactivate", 0.75f, 1.15f, 7
            );
            out.emitParticle(ParticleCue.Kind.ELECTRIC_SPARK, 0.0, groundY + 1.2, 0.0, 1.1f, 0.18f, 18);
            out.emitParticle(ParticleCue.Kind.ENCHANT, 0.0, groundY + 1.6, 0.0, 0.9f, 0.25f, 16);
        } else if (ctx.tick == 37) {
            out.emitAudio(
                    "block.respawn_anchor.charge", 0.75f, 1.45f,
                    "block.note_block.chime", 0.75f, 1.8f,
                    "block.amethyst_cluster.hit", 0.55f, 1.5f, 4
            );
        }

        if (ctx.tick % 2 == 0) {
            out.emitDust(0.0, groundY + 1.1, 0.0, 0.85f, 4, 0x34D399, 1.2f);
            out.emitParticle(ParticleCue.Kind.ELECTRIC_SPARK, 0.0, groundY + 0.5, 0.0, 0.9f, 0.06f, 3);
        }
    }
}
