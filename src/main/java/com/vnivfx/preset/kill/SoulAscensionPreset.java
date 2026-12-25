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
 * SOUL_ASCENSION — 3-act kill effect:
 * Act 1 (0.00-0.30) Charge: Twin spiraling soul-flame helices anchoring onto terrain.
 * Act 2 (0.30-0.62) Impact Shockwave: Rising spirit monolith & blooming cyan soul-wing crest.
 * Act 3 (0.62-1.00) Afterglow: Ascending phantom lantern wisps dissolving gracefully skyward.
 */
public final class SoulAscensionPreset implements PresetChoreographer {

    private static final int HELIX_WISPS = 8;
    private static final int WING_PLUMES = 4;
    private static final int MONOLITH_INDEX = 0;
    private static final int HELIX_START = 1;
    private static final int WING_START = HELIX_START + HELIX_WISPS;

    private final List<DisplaySpec> specs;
    private final Vec3f scratchHalf = new Vec3f();

    public SoulAscensionPreset() {
        DisplaySpec[] arr = new DisplaySpec[1 + HELIX_WISPS + WING_PLUMES];
        arr[MONOLITH_INDEX] = DisplaySpec.block("minecraft:cyan_stained_glass")
                .interpolation(3, 2).glow(0x22D3EE).build();
        for (int i = 0; i < HELIX_WISPS; i++) {
            String mat = (i % 2 == 0) ? "minecraft:soul_lantern" : "minecraft:sea_lantern";
            arr[HELIX_START + i] = DisplaySpec.block(mat)
                    .interpolation(3, 2).glow(0x38BDF8).build();
        }
        for (int i = 0; i < WING_PLUMES; i++) {
            arr[WING_START + i] = DisplaySpec.block("minecraft:light_blue_stained_glass")
                    .interpolation(3, 2).glow(0x67E8F9).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.SOUL_ASCENSION;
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

        // Slot 0: Rising Spirit Monolith
        if (slots > MONOLITH_INDEX) {
            DisplayTransform mono = out.transform(MONOLITH_INDEX);
            mono.transformationDuration = 3;
            mono.glowing = true;
            mono.glowColorOverride = 0x22D3EE;
            if (p < 0.25f) {
                float e = Easing.EASE_IN_OUT_CUBIC.apply(PresetHelper.phase(p, 0.0f, 0.25f));
                mono.leftRotation.setFromEulerYXZDeg(ctx.tick * 9.0f, 0.0f, 0.0f);
                PresetHelper.placeCenteredBlock(mono, 0.0f, groundY + 0.6f * e, 0.0f,
                        0.45f * e, 1.2f * e, 0.45f * e, scratchHalf);
            } else if (p < 0.65f) {
                float e = Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(p, 0.25f, 0.65f));
                mono.leftRotation.setFromEulerYXZDeg(ctx.tick * 12.0f, 0.0f, 0.0f);
                PresetHelper.placeCenteredBlock(mono, 0.0f, groundY + TrigLut.lerp(0.6f, 2.4f, e), 0.0f,
                        0.62f, TrigLut.lerp(1.2f, 3.2f, e), 0.62f, scratchHalf);
            } else {
                float fade = 1.0f - Easing.EASE_OUT_CUBIC.apply(PresetHelper.phase(p, 0.65f, 1.0f));
                mono.leftRotation.setFromEulerYXZDeg(ctx.tick * 6.0f, 0.0f, 0.0f);
                PresetHelper.placeCenteredBlock(mono, 0.0f, groundY + 2.4f + 2.1f * (1.0f - fade), 0.0f,
                        0.62f * fade, 3.2f * fade, 0.62f * fade, scratchHalf);
            }
        }

        // Slots 1..8: Twin Spiraling Soul Helices rising from ground to sky
        for (int i = 0; i < HELIX_WISPS; i++) {
            int slot = HELIX_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = 0x38BDF8;
            float strandOffset = (i % 2 == 0) ? 0.0f : 180.0f;
            float idxFrac = (i / 2) * 0.25f;
            float angle = strandOffset + idxFrac * 90.0f + ctx.tick * 13.0f;
            float r;
            float y;
            float s;
            if (p < 0.30f) {
                float e = Easing.EASE_IN_OUT_CUBIC.apply(act1);
                r = TrigLut.lerp(1.9f, 0.85f, e);
                y = groundY + 0.3f + idxFrac * 1.1f * e;
                s = 0.28f * e;
            } else if (p < 0.62f) {
                float e = Easing.EASE_OUT_EXPO.apply(act2);
                r = TrigLut.lerp(0.85f, 2.1f, e);
                y = groundY + 0.5f + idxFrac * 1.4f + 1.8f * e;
                s = 0.34f;
            } else {
                float fade = 1.0f - Easing.EASE_OUT_CUBIC.apply(act3);
                r = TrigLut.lerp(2.1f, 0.7f, act3);
                y = groundY + 2.3f + idxFrac * 1.4f + 2.4f * act3;
                s = 0.34f * fade;
            }
            t.leftRotation.setFromEulerYXZDeg(-angle, 0.0f, 0.0f);
            PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * r, y, TrigLut.sinDeg(angle) * r,
                    s, s * 1.15f, s, scratchHalf);
        }

        // Slots 9..12: Blooming Spirit Wing Plumes (2 left, 2 right)
        for (int i = 0; i < WING_PLUMES; i++) {
            int slot = WING_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = 0x67E8F9;
            if (p < 0.30f) {
                t.setHidden();
                continue;
            }
            int side = (i % 2 == 0) ? -1 : 1;
            int tier = i / 2;
            float bloom = Easing.EASE_OUT_BACK.apply(PresetHelper.phase(p, 0.30f, 0.60f));
            float fade = (p < 0.62f) ? 1.0f : (1.0f - Easing.EASE_OUT_CUBIC.apply(act3));
            float flap = 14.0f * TrigLut.sinDeg(ctx.tick * 15.0f);
            float spread = (1.1f + tier * 0.75f) * bloom;
            float y = groundY + 1.9f + tier * 0.55f + 1.8f * act3;
            t.leftRotation.setFromEulerYXZDeg(0.0f, 0.0f, side * (28.0f + tier * 14.0f + flap));
            PresetHelper.placeCenteredBlock(t, side * spread, y, 0.0f,
                    1.2f * bloom * fade, 0.22f * fade, 0.42f * fade, scratchHalf);
        }

        if (ctx.tick == 0) {
            out.emitAudio(
                    "particle.soul_escape", 0.95f, 0.75f,
                    "block.soul_sand.break", 0.8f, 0.85f,
                    "block.amethyst_block.chime", 0.6f, 1.1f, 5
            );
        } else if (ctx.tick == 17) {
            out.emitAudio(
                    "entity.allay.death", 0.7f, 0.75f,
                    "entity.vex.ambient", 0.65f, 0.65f,
                    "particle.soul_escape", 0.95f, 1.25f, 6
            );
            out.emitParticle(ParticleCue.Kind.SCULK_SOUL, 0.0, groundY + 1.4, 0.0, 0.8f, 0.14f, 16);
            out.emitParticle(ParticleCue.Kind.SOUL_FIRE_FLAME, 0.0, groundY + 1.2, 0.0, 0.9f, 0.12f, 18);
        } else if (ctx.tick == 36) {
            out.emitAudio(
                    "block.conduit.ambient.short", 0.7f, 1.35f,
                    "particle.soul_escape", 0.8f, 1.45f,
                    "block.amethyst_block.chime", 0.5f, 1.65f, 4
            );
        }

        if (ctx.tick % 2 == 0) {
            out.emitParticle(ParticleCue.Kind.SOUL_FIRE_FLAME, 0.0, groundY + 1.0 + 2.0 * p, 0.0, 0.65f, 0.07f, 5);
            out.emitDust(0.0, groundY + 1.4 + 1.8 * p, 0.0, 0.55f, 4, 0x22D3EE, 1.2f);
        }
    }
}
