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
 * SOLAR_SMITE — 3-act kill effect:
 * Act 1 (0.00-0.30) Charge: Ascending golden solar dial halo locking overhead.
 * Act 2 (0.30-0.62) Impact Shockwave: Blazing solar spear slamming into ground + expanding terrain-snapped radiant pillars.
 * Act 3 (0.62-1.00) Afterglow: Radiant ember corona dispersing skyward with warm glow fade.
 */
public final class SolarSmitePreset implements PresetChoreographer {

    private static final int HALO_ARCS = 6;
    private static final int SUN_PILLARS = 6;
    private static final int SPEAR_INDEX = 0;
    private static final int BEAM_INDEX = 1;
    private static final int HALO_START = 2;
    private static final int PILLAR_START = HALO_START + HALO_ARCS;

    private final List<DisplaySpec> specs;
    private final Vec3f scratchHalf = new Vec3f();

    public SolarSmitePreset() {
        DisplaySpec[] arr = new DisplaySpec[2 + HALO_ARCS + SUN_PILLARS];
        arr[SPEAR_INDEX] = DisplaySpec.block("minecraft:gold_block")
                .interpolation(2, 2).glow(0xFBBF24).build();
        arr[BEAM_INDEX] = DisplaySpec.block("minecraft:yellow_stained_glass")
                .interpolation(2, 2).glow(0xFEF08A).build();
        for (int i = 0; i < HALO_ARCS; i++) {
            arr[HALO_START + i] = DisplaySpec.block((i % 2 == 0) ? "minecraft:glowstone" : "minecraft:gold_block")
                    .interpolation(3, 2).glow(0xF59E0B).build();
        }
        for (int i = 0; i < SUN_PILLARS; i++) {
            arr[PILLAR_START + i] = DisplaySpec.block("minecraft:orange_stained_glass")
                    .interpolation(2, 2).glow(0xFB923C).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.SOLAR_SMITE;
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

        // Slot 0: Descending Solar Spear
        if (slots > SPEAR_INDEX) {
            DisplayTransform spear = out.transform(SPEAR_INDEX);
            spear.transformationDuration = 2;
            spear.glowing = true;
            spear.glowColorOverride = 0xFBBF24;
            if (p < 0.30f) {
                float e = Easing.EASE_OUT_BACK.apply(act1);
                float y = TrigLut.lerp(6.8f, 4.6f, e);
                spear.leftRotation.setFromEulerYXZDeg(ctx.tick * 12.0f, 0.0f, 0.0f);
                PresetHelper.placeCenteredBlock(spear, 0.0f, y, 0.0f, 0.24f * e, 2.2f * e, 0.24f * e, scratchHalf);
            } else if (p < 0.62f) {
                float drop = Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(p, 0.30f, 0.44f));
                float y = TrigLut.lerp(4.6f, groundY + 1.15f, drop);
                float sx = TrigLut.lerp(0.24f, 0.48f, drop);
                spear.leftRotation.setFromEulerYXZDeg(ctx.tick * 18.0f, 0.0f, 0.0f);
                PresetHelper.placeCenteredBlock(spear, 0.0f, y, 0.0f, sx, 2.5f, sx, scratchHalf);
            } else {
                float fade = 1.0f - Easing.EASE_OUT_EXPO.apply(act3);
                spear.leftRotation.setFromEulerYXZDeg(ctx.tick * 10.0f, 0.0f, 0.0f);
                PresetHelper.placeCenteredBlock(spear, 0.0f, groundY + 1.15f + 0.8f * act3, 0.0f,
                        0.48f * fade, 2.5f * fade, 0.48f * fade, scratchHalf);
            }
        }

        // Slot 1: Radiant Sky Beam
        if (slots > BEAM_INDEX) {
            DisplayTransform beam = out.transform(BEAM_INDEX);
            beam.transformationDuration = 2;
            beam.glowing = true;
            beam.glowColorOverride = 0xFEF08A;
            if (p < 0.32f) {
                beam.setHidden();
            } else if (p < 0.65f) {
                float e = Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(p, 0.32f, 0.50f));
                float width = TrigLut.lerp(0.95f, 0.55f, PresetHelper.phase(p, 0.45f, 0.65f)) * e;
                beam.leftRotation.setFromEulerYXZDeg(ctx.tick * 15.0f, 0.0f, 0.0f);
                PresetHelper.placeCenteredBlock(beam, 0.0f, groundY + 3.2f, 0.0f, width, 6.4f, width, scratchHalf);
            } else {
                float fade = 1.0f - Easing.EASE_OUT_CUBIC.apply(PresetHelper.phase(p, 0.65f, 1.0f));
                beam.leftRotation.setFromEulerYXZDeg(ctx.tick * 8.0f, 0.0f, 0.0f);
                PresetHelper.placeCenteredBlock(beam, 0.0f, groundY + 3.2f, 0.0f, 0.55f * fade, 6.4f, 0.55f * fade, scratchHalf);
            }
        }

        // Slots 2..7: Overhead Solar Dial Halo
        for (int i = 0; i < HALO_ARCS; i++) {
            int slot = HALO_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = 0xF59E0B;
            float angle = (360.0f / HALO_ARCS) * i + ctx.tick * 9.0f;
            float r;
            float y;
            float scale;
            if (p < 0.30f) {
                float e = Easing.EASE_OUT_BACK.apply(act1);
                r = TrigLut.lerp(0.3f, 1.85f, e);
                y = TrigLut.lerp(2.4f, 4.2f, e);
                scale = TrigLut.lerp(0.05f, 0.45f, e);
            } else if (p < 0.62f) {
                float e = Easing.EASE_OUT_EXPO.apply(act2);
                r = TrigLut.lerp(1.85f, 2.9f, e);
                y = TrigLut.lerp(4.2f, groundY + 0.5f, Easing.EASE_OUT_CUBIC.apply(act2));
                scale = 0.45f;
            } else {
                float fade = 1.0f - Easing.EASE_OUT_CUBIC.apply(act3);
                r = 2.9f + 0.9f * act3;
                y = groundY + 0.5f + 2.2f * act3;
                scale = 0.45f * fade;
            }
            t.leftRotation.setFromEulerYXZDeg(-angle, 22.0f, 0.0f);
            PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * r, y, TrigLut.sinDeg(angle) * r,
                    scale * 1.4f, scale * 0.38f, scale * 0.45f, scratchHalf);
        }

        // Slots 8..13: Terrain-Snapped Radiant Impact Pillars
        for (int i = 0; i < SUN_PILLARS; i++) {
            int slot = PILLAR_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 2;
            t.glowing = true;
            t.glowColorOverride = 0xFB923C;
            if (p < 0.32f) {
                t.setHidden();
                continue;
            }
            float angle = (360.0f / SUN_PILLARS) * i + 30.0f;
            float e = Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(p, 0.32f, 0.62f));
            float fade = (p < 0.62f) ? 1.0f : (1.0f - Easing.EASE_IN_CUBIC.apply(act3));
            float r = TrigLut.lerp(0.6f, 3.1f, e);
            float h = TrigLut.lerp(0.2f, 1.9f, e) * fade;
            float w = 0.32f * fade;
            t.leftRotation.setFromEulerYXZDeg(-angle, 0.0f, -18.0f);
            PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * r, groundY + h * 0.5f, TrigLut.sinDeg(angle) * r,
                    w, h, w, scratchHalf);
        }

        if (ctx.tick == 0) {
            out.emitAudio(
                    "block.beacon.power_select", 0.85f, 0.75f,
                    "entity.blaze.shoot", 0.75f, 1.25f,
                    "block.amethyst_block.chime", 0.6f, 1.35f, 4
            );
        } else if (ctx.tick == 16) {
            out.emitAudio(
                    "entity.lightning_bolt.impact", 0.9f, 0.9f,
                    "entity.generic.explode", 0.65f, 1.35f,
                    "block.fire.extinguish", 0.5f, 0.85f, 6
            );
            out.emitParticle(ParticleCue.Kind.FLAME, 0.0, groundY + 0.5, 0.0, 0.9f, 0.22f, 20);
            out.emitParticle(ParticleCue.Kind.END_ROD, 0.0, 2.4, 0.0, 0.4f, 0.16f, 14);
        } else if (ctx.tick == 35) {
            out.emitAudio(
                    "block.beacon.deactivate", 0.6f, 1.2f,
                    "item.firecharge.use", 0.5f, 1.1f,
                    "block.bell.resonate", 0.45f, 1.5f, 3
            );
        }

        if (ctx.tick % 2 == 0) {
            out.emitDust(0.0, groundY + 1.4, 0.0, 0.7f, 5, 0xFBBF24, 1.3f);
            out.emitParticle(ParticleCue.Kind.SMALL_FLAME, 0.0, groundY + 0.4, 0.0, 0.85f, 0.08f, 4);
        }
    }
}
