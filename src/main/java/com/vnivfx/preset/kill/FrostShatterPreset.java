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
 * FROST_SHATTER — 3-act kill effect:
 * Act 1 (0.00-0.30) Charge: Hexagonal cryo prism cage crystallizing tightly around victim.
 * Act 2 (0.30-0.62) Impact Shockwave: Violent shatter flinging rotating ice shards radially + ground frost star.
 * Act 3 (0.62-1.00) Afterglow: Sublimating glacial diamond crystals drifting gently upward.
 */
public final class FrostShatterPreset implements PresetChoreographer {

    private static final int PRISM_SPIRES = 6;
    private static final int SHARD_COUNT = 8;
    private static final int CORE_INDEX = 0;
    private static final int SPIRE_START = 1;
    private static final int SHARD_START = SPIRE_START + PRISM_SPIRES;

    private final List<DisplaySpec> specs;
    private final Vec3f scratchHalf = new Vec3f();

    public FrostShatterPreset() {
        DisplaySpec[] arr = new DisplaySpec[1 + PRISM_SPIRES + SHARD_COUNT];
        arr[CORE_INDEX] = DisplaySpec.block("minecraft:blue_ice")
                .interpolation(2, 2).glow(0x38BDF8).build();
        for (int i = 0; i < PRISM_SPIRES; i++) {
            arr[SPIRE_START + i] = DisplaySpec.block((i % 2 == 0) ? "minecraft:packed_ice" : "minecraft:light_blue_stained_glass")
                    .interpolation(2, 2).glow(0x7DD3FC).build();
        }
        for (int i = 0; i < SHARD_COUNT; i++) {
            arr[SHARD_START + i] = DisplaySpec.block((i % 2 == 0) ? "minecraft:ice" : "minecraft:snow_block")
                    .interpolation(3, 2).glow(0xBAE6FD).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.FROST_SHATTER;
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

        // Slot 0: Core Cryo Octahedron (freezes in Act 1, shatters immediately in Act 2)
        if (slots > CORE_INDEX) {
            DisplayTransform core = out.transform(CORE_INDEX);
            core.transformationDuration = 2;
            core.glowing = true;
            core.glowColorOverride = 0x38BDF8;
            if (p < 0.32f) {
                float e = Easing.EASE_OUT_BACK.apply(act1);
                float s = TrigLut.lerp(0.1f, 1.15f, e);
                core.leftRotation.setFromEulerYXZDeg(ctx.tick * 7.0f, 45.0f, 45.0f);
                PresetHelper.placeCenteredBlock(core, 0.0f, groundY + 1.2f, 0.0f, s, s * 1.35f, s, scratchHalf);
            } else {
                float pop = 1.0f - Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(p, 0.32f, 0.45f));
                core.leftRotation.setFromEulerYXZDeg(ctx.tick * 25.0f, 45.0f, 45.0f);
                PresetHelper.placeCenteredBlock(core, 0.0f, groundY + 1.2f, 0.0f, 1.25f * pop, 1.6f * pop, 1.25f * pop, scratchHalf);
            }
        }

        // Slots 1..6: Hexagonal Cryo Cage -> Terrain-Snapped Frost Star Spires
        for (int i = 0; i < PRISM_SPIRES; i++) {
            int slot = SPIRE_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 2;
            t.glowing = true;
            t.glowColorOverride = 0x7DD3FC;
            float angle = (360.0f / PRISM_SPIRES) * i;
            if (p < 0.30f) {
                float e = Easing.EASE_IN_OUT_CUBIC.apply(act1);
                float r = TrigLut.lerp(1.9f, 0.85f, e);
                float h = TrigLut.lerp(0.15f, 1.85f, e);
                t.leftRotation.setFromEulerYXZDeg(-angle, 0.0f, 18.0f);
                PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * r, groundY + h * 0.5f, TrigLut.sinDeg(angle) * r,
                        0.26f, h, 0.26f, scratchHalf);
            } else if (p < 0.62f) {
                float e = Easing.EASE_OUT_EXPO.apply(act2);
                float r = TrigLut.lerp(0.85f, 3.25f, e);
                t.leftRotation.setFromEulerYXZDeg(-angle, 0.0f, TrigLut.lerp(18.0f, 75.0f, e));
                PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * r, groundY + 0.22f, TrigLut.sinDeg(angle) * r,
                        0.28f, 1.45f, 0.28f, scratchHalf);
            } else {
                float fade = 1.0f - Easing.EASE_OUT_CUBIC.apply(act3);
                float r = 3.25f + 0.45f * act3;
                t.leftRotation.setFromEulerYXZDeg(-angle, 0.0f, 75.0f);
                PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * r, groundY + 0.22f, TrigLut.sinDeg(angle) * r,
                        0.28f * fade, 1.45f * fade, 0.28f * fade, scratchHalf);
            }
        }

        // Slots 7..14: Ballistic Shatter Ice Shards (hidden during cage -> explode outward -> sublimate)
        for (int i = 0; i < SHARD_COUNT; i++) {
            int slot = SHARD_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = 0xBAE6FD;
            if (p < 0.30f) {
                t.setHidden();
                continue;
            }
            float angle = (360.0f / SHARD_COUNT) * i + 22.5f;
            float e = Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(p, 0.30f, 0.72f));
            float fade = (p < 0.62f) ? 1.0f : (1.0f - Easing.EASE_OUT_CUBIC.apply(act3));
            float r = TrigLut.lerp(0.25f, 3.0f + (i % 3) * 0.45f, e);
            float lift = 0.8f + (1.4f + (i % 2) * 0.6f) * TrigLut.sinDeg(e * 150.0f) + 0.5f * act3;
            float s = 0.34f * fade;
            t.leftRotation.setFromEulerYXZDeg(angle + ctx.tick * 22.0f, ctx.tick * 19.0f, ctx.tick * 13.0f);
            PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * r, groundY + lift, TrigLut.sinDeg(angle) * r,
                    s * 0.65f, s * 1.4f, s * 0.65f, scratchHalf);
        }

        if (ctx.tick == 0) {
            out.emitAudio(
                    "block.glass.place", 0.85f, 0.6f,
                    "entity.player.hurt_freeze", 0.75f, 1.25f,
                    "block.powder_snow.step", 0.7f, 1.4f, 4
            );
        } else if (ctx.tick == 16) {
            out.emitAudio(
                    "block.glass.break", 1.0f, 0.72f,
                    "block.amethyst_cluster.break", 0.9f, 1.35f,
                    "block.amethyst_block.chime", 0.65f, 1.75f, 5
            );
            out.emitParticle(ParticleCue.Kind.SNOWFLAKE, 0.0, groundY + 1.2, 0.0, 1.0f, 0.22f, 22);
            out.emitParticle(ParticleCue.Kind.FIREWORK, 0.0, groundY + 1.3, 0.0, 0.6f, 0.20f, 12);
        } else if (ctx.tick == 35) {
            out.emitAudio(
                    "block.amethyst_block.chime", 0.55f, 1.8f,
                    "block.snow.break", 0.5f, 1.2f,
                    "block.glass.hit", 0.4f, 1.6f, 4
            );
        }

        if (ctx.tick % 2 == 0) {
            out.emitDust(0.0, groundY + 1.1, 0.0, 0.75f, 5, 0x38BDF8, 1.15f);
            out.emitParticle(ParticleCue.Kind.SNOWFLAKE, 0.0, groundY + 1.5, 0.0, 0.9f, 0.06f, 4);
        }
    }
}
