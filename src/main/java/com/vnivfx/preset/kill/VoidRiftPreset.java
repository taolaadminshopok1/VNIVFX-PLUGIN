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
 * VOID_RIFT — 3-act kill effect:
 * Act 1 (0.00-0.30) Charge: Collapsing dark obsidian/amethyst singularity vortex with converging ring blades.
 * Act 2 (0.30-0.62) Impact Shockwave: Violent dimensional tear monolith, terrain-snapped void shockwave slabs, end-rod burst.
 * Act 3 (0.62-1.00) Afterglow: Floating rotating amethyst fissure shards imploding back into nothingness.
 */
public final class VoidRiftPreset implements PresetChoreographer {

    private static final int RING_SHARDS = 8;
    private static final int SHOCK_SLABS = 6;
    private static final int CORE_INDEX = 0;
    private static final int RIFT_BLADE_INDEX = 1;
    private static final int RING_START = 2;
    private static final int SHOCK_START = RING_START + RING_SHARDS;

    private final List<DisplaySpec> specs;
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf scratchQuat = new Quaternionf();

    public VoidRiftPreset() {
        DisplaySpec[] arr = new DisplaySpec[2 + RING_SHARDS + SHOCK_SLABS];
        arr[CORE_INDEX] = DisplaySpec.block("minecraft:crying_obsidian")
                .interpolation(3, 2).glow(0x8B5CF6).build();
        arr[RIFT_BLADE_INDEX] = DisplaySpec.block("minecraft:purple_stained_glass")
                .interpolation(2, 2).glow(0xC084FC).build();
        for (int i = 0; i < RING_SHARDS; i++) {
            String mat = (i % 2 == 0) ? "minecraft:amethyst_block" : "minecraft:obsidian";
            arr[RING_START + i] = DisplaySpec.block(mat)
                    .interpolation(3, 2).glow(0xA855F7).build();
        }
        for (int i = 0; i < SHOCK_SLABS; i++) {
            arr[SHOCK_START + i] = DisplaySpec.block("minecraft:purple_concrete")
                    .interpolation(2, 2).glow(0x6D28D9).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.VOID_RIFT;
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

        // Slot 0: Singularity Core
        if (slots > CORE_INDEX) {
            DisplayTransform core = out.transform(CORE_INDEX);
            core.transformationDuration = 3;
            core.glowing = true;
            core.glowColorOverride = 0x8B5CF6;
            float s;
            float y;
            if (p < 0.30f) {
                float e = Easing.EASE_IN_OUT_CUBIC.apply(act1);
                s = TrigLut.lerp(0.15f, 0.85f, e) * (1.0f - 0.35f * act1 * act1);
                y = TrigLut.lerp(0.4f, 1.35f, e);
            } else if (p < 0.62f) {
                float e = Easing.ELASTIC.apply(act2);
                s = TrigLut.lerp(0.55f, 1.25f, e);
                y = 1.35f + 0.25f * TrigLut.sinDeg(act2 * 360.0f);
            } else {
                float e = Easing.EASE_OUT_EXPO.apply(act3);
                s = TrigLut.lerp(1.25f, 0.0f, e);
                y = 1.35f + 0.5f * e;
            }
            core.leftRotation.setFromEulerYXZDeg(ctx.tick * 16.0f, ctx.tick * 11.0f, 45.0f);
            PresetHelper.placeCenteredBlock(core, 0.0f, y, 0.0f, s, s, s, scratchHalf);
        }

        // Slot 1: Vertical Dimensional Tear Fissure Blade
        if (slots > RIFT_BLADE_INDEX) {
            DisplayTransform blade = out.transform(RIFT_BLADE_INDEX);
            blade.transformationDuration = 2;
            blade.glowing = true;
            blade.glowColorOverride = 0xC084FC;
            if (p < 0.28f) {
                blade.setHidden();
            } else if (p < 0.65f) {
                float e = Easing.EASE_OUT_BACK.apply(PresetHelper.phase(p, 0.28f, 0.56f));
                float sx = TrigLut.lerp(0.08f, 0.42f, e);
                float sy = TrigLut.lerp(0.2f, 3.6f, e);
                float sz = 0.10f;
                blade.leftRotation.setFromEulerYXZDeg(ctx.tick * 9.0f, 0.0f, 14.0f * TrigLut.sinDeg(ctx.tick * 12.0f));
                PresetHelper.placeCenteredBlock(blade, 0.0f, 1.75f, 0.0f, sx, sy, sz, scratchHalf);
            } else {
                float fade = 1.0f - Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(p, 0.65f, 1.0f));
                blade.leftRotation.setFromEulerYXZDeg(ctx.tick * 14.0f, 0.0f, 0.0f);
                PresetHelper.placeCenteredBlock(blade, 0.0f, 1.75f, 0.0f, 0.42f * fade, 3.6f * fade, 0.10f * fade, scratchHalf);
            }
        }

        // Slots 2..9: Tilted Vortex Ring Shards (converge in Act 1, fling wide in Act 2, drift & shrink in Act 3)
        for (int i = 0; i < RING_SHARDS; i++) {
            int slot = RING_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = (i % 2 == 0) ? 0xA855F7 : 0x7C3AED;
            float baseAngle = (360.0f / RING_SHARDS) * i;
            float spin = baseAngle + ctx.tick * (p < 0.30f ? 14.0f : 8.5f);
            float radius;
            float y;
            float scale;
            if (p < 0.30f) {
                float e = Easing.EASE_IN_OUT_CUBIC.apply(act1);
                radius = TrigLut.lerp(2.5f, 0.55f, e);
                y = 1.15f + 0.55f * TrigLut.sinDeg(spin + i * 45.0f);
                scale = TrigLut.lerp(0.18f, 0.42f, e);
            } else if (p < 0.62f) {
                float e = Easing.EASE_OUT_EXPO.apply(act2);
                radius = TrigLut.lerp(0.55f, 2.75f, e);
                y = 1.25f + 0.7f * TrigLut.sinDeg(spin);
                scale = TrigLut.lerp(0.45f, 0.34f, e);
            } else {
                float e = Easing.EASE_OUT_CUBIC.apply(act3);
                radius = TrigLut.lerp(2.75f, 1.6f, e);
                y = 1.35f + 1.15f * e + 0.25f * TrigLut.sinDeg(spin);
                scale = TrigLut.lerp(0.34f, 0.0f, e);
            }
            float px = TrigLut.cosDeg(spin) * radius;
            float pz = TrigLut.sinDeg(spin) * radius;
            PresetHelper.composeAxisTiltSpin(t.leftRotation, 1.0f, 0.0f, 0.4f, 28.0f, -spin, scratchQuat);
            PresetHelper.placeCenteredBlock(t, px, y, pz, scale * 0.7f, scale * 1.45f, scale * 0.7f, scratchHalf);
        }

        // Slots 10..15: Terrain-snapped Void Shockwave Ring Slabs (Act 2 expansion -> Act 3 collapse)
        for (int i = 0; i < SHOCK_SLABS; i++) {
            int slot = SHOCK_START + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 2;
            t.glowing = true;
            t.glowColorOverride = 0x6D28D9;
            if (p < 0.30f) {
                t.setHidden();
                continue;
            }
            float angle = (360.0f / SHOCK_SLABS) * i + ctx.tick * 5.0f;
            float r;
            float sx;
            float sy;
            if (p < 0.65f) {
                float e = Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(p, 0.30f, 0.65f));
                r = TrigLut.lerp(0.4f, 3.3f, e);
                sx = TrigLut.lerp(0.3f, 0.95f, e);
                sy = TrigLut.lerp(0.35f, 0.14f, e);
            } else {
                float fade = 1.0f - Easing.EASE_IN_CUBIC.apply(PresetHelper.phase(p, 0.65f, 1.0f));
                r = 3.3f + 0.6f * (1.0f - fade);
                sx = 0.95f * fade;
                sy = 0.14f * fade;
            }
            float px = TrigLut.cosDeg(angle) * r;
            float pz = TrigLut.sinDeg(angle) * r;
            t.leftRotation.setFromEulerYXZDeg(-angle, 0.0f, 0.0f);
            PresetHelper.placeCenteredBlock(t, px, groundY + 0.12f, pz, sx, sy, 0.28f * (sx > 0.01f ? 1.0f : 0.0f), scratchHalf);
        }

        // Particles & 3-Layer Spatial Audio Cues per Act
        if (ctx.tick == 0) {
            out.emitAudio(
                    "block.beacon.activate", 0.9f, 0.55f,
                    "entity.enderman.teleport", 0.85f, 0.72f,
                    "block.amethyst_cluster.hit", 0.7f, 0.9f, 5
            );
        } else if (ctx.tick == 17) {
            out.emitAudio(
                    "entity.warden.sonic_boom", 0.85f, 0.65f,
                    "block.respawn_anchor.deplete", 0.9f, 1.15f,
                    "block.portal.travel", 0.45f, 1.35f, 6
            );
            out.emitParticle(ParticleCue.Kind.REVERSE_PORTAL, 0.0, 1.4, 0.0, 0.8f, 0.25f, 18);
            out.emitParticle(ParticleCue.Kind.END_ROD, 0.0, 1.4, 0.0, 0.6f, 0.18f, 12);
        } else if (ctx.tick == 36) {
            out.emitAudio(
                    "block.amethyst_block.chime", 0.7f, 0.65f,
                    "entity.allay.ambient_without_item", 0.45f, 0.75f,
                    "block.amethyst_cluster.break", 0.5f, 1.4f, 4
            );
        }

        if (ctx.tick % 2 == 0) {
            float ringR = (p < 0.30f) ? TrigLut.lerp(2.2f, 0.5f, act1) : TrigLut.lerp(0.6f, 3.0f, act2);
            float a = ctx.tick * 24.0f;
            out.emitDust(TrigLut.cosDeg(a) * ringR, 1.2, TrigLut.sinDeg(a) * ringR, 0.12f, 4, 0x8B5CF6, 1.25f);
            out.emitParticle(ParticleCue.Kind.REVERSE_PORTAL, 0.0, 1.2, 0.0, 0.45f, 0.08f, 4);
        }
    }
}
