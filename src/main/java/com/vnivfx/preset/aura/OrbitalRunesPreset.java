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
 * ORBITAL_RUNES — Dual counter-rotating tilted crystal rings with floating arcane TextDisplay sigils.
 * Uses Rodrigues tilted orbit planes that accelerate and widen smoothly when sprinting or jumping.
 */
public final class OrbitalRunesPreset implements PresetChoreographer {

    private static final int RING_A_CRYSTALS = 5;
    private static final int RING_B_CRYSTALS = 5;
    private static final int RUNE_GLYPHS = 2;
    private static final int TOTAL_SLOTS = RING_A_CRYSTALS + RING_B_CRYSTALS + RUNE_GLYPHS;

    private final List<DisplaySpec> specs;
    private final Vec3f orbitVec = new Vec3f();
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf scratchQuat = new Quaternionf();

    public OrbitalRunesPreset() {
        DisplaySpec[] arr = new DisplaySpec[TOTAL_SLOTS];
        for (int i = 0; i < RING_A_CRYSTALS; i++) {
            arr[i] = DisplaySpec.block((i % 2 == 0) ? "minecraft:amethyst_block" : "minecraft:purple_stained_glass")
                    .interpolation(3, 2).glow(0xA78BFA).build();
        }
        for (int i = 0; i < RING_B_CRYSTALS; i++) {
            arr[RING_A_CRYSTALS + i] = DisplaySpec.block((i % 2 == 0) ? "minecraft:sea_lantern" : "minecraft:gold_block")
                    .interpolation(3, 2).glow(0x38BDF8).build();
        }
        arr[RING_A_CRYSTALS + RING_B_CRYSTALS] = DisplaySpec.text("&d[ AETHER ]")
                .billboard(DisplayTransform.BILLBOARD_CENTER)
                .interpolation(3, 2)
                .textStyle(0x00000000, (byte) -1, (byte) 0x01)
                .build();
        arr[RING_A_CRYSTALS + RING_B_CRYSTALS + 1] = DisplaySpec.text("&b[ RUNE ]")
                .billboard(DisplayTransform.BILLBOARD_CENTER)
                .interpolation(3, 2)
                .textStyle(0x00000000, (byte) -1, (byte) 0x01)
                .build();
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.ORBITAL_RUNES;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, TOTAL_SLOTS);
        float speedMult = ctx.airborne ? 1.85f : (ctx.sprinting ? 1.55f : 1.0f);
        float radiusBoost = ctx.sprinting ? 0.25f : (ctx.airborne ? 0.35f : 0.0f);
        float baseR = 1.18f + radiusBoost;
        float centerY = 1.15f + (ctx.airborne ? 0.15f : 0.0f);

        // Ring A: tilted +28 deg around X-Z diagonal
        for (int i = 0; i < RING_A_CRYSTALS; i++) {
            if (i >= slots) {
                break;
            }
            DisplayTransform t = out.transform(i);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = 0xA78BFA;
            float angle = (360.0f / RING_A_CRYSTALS) * i + ctx.tick * 7.5f * speedMult + ctx.yawDeg * 0.25f;
            float rx = TrigLut.cosDeg(angle) * baseR;
            float rz = TrigLut.sinDeg(angle) * baseR;
            Quaternionf.rotateRodrigues(rx, 0.0f, rz, 0.707f, 0.0f, 0.707f, 28.0f * TrigLut.DEG_TO_RAD, orbitVec);
            PresetHelper.composeAxisTiltSpin(t.leftRotation, 0.707f, 0.0f, 0.707f, 28.0f, angle * 1.4f, scratchQuat);
            PresetHelper.placeCenteredBlock(t, orbitVec.x, centerY + orbitVec.y, orbitVec.z,
                    0.18f, 0.34f, 0.18f, scratchHalf);
        }

        // Ring B: counter-rotating tilted -32 deg around perpendicular diagonal
        for (int i = 0; i < RING_B_CRYSTALS; i++) {
            int slot = RING_A_CRYSTALS + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = 0x38BDF8;
            float angle = (360.0f / RING_B_CRYSTALS) * i - ctx.tick * 6.5f * speedMult;
            float rx = TrigLut.cosDeg(angle) * (baseR + 0.18f);
            float rz = TrigLut.sinDeg(angle) * (baseR + 0.18f);
            Quaternionf.rotateRodrigues(rx, 0.0f, rz, -0.707f, 0.0f, 0.707f, -32.0f * TrigLut.DEG_TO_RAD, orbitVec);
            PresetHelper.composeAxisTiltSpin(t.leftRotation, -0.707f, 0.0f, 0.707f, -32.0f, -angle * 1.6f, scratchQuat);
            PresetHelper.placeCenteredBlock(t, orbitVec.x, centerY + orbitVec.y, orbitVec.z,
                    0.22f, 0.22f, 0.22f, scratchHalf);
        }

        // Orbiting TextDisplay Arcane Glyphs
        for (int i = 0; i < RUNE_GLYPHS; i++) {
            int slot = RING_A_CRYSTALS + RING_B_CRYSTALS + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.billboard = DisplayTransform.BILLBOARD_CENTER;
            float angle = i * 180.0f + ctx.tick * 5.0f * speedMult;
            float bob = 0.22f * TrigLut.sinDeg(ctx.tick * 10.0f + i * 180.0f);
            PresetHelper.placeCenteredItem(t,
                    TrigLut.cosDeg(angle) * (baseR + 0.28f),
                    centerY + 0.35f + bob,
                    TrigLut.sinDeg(angle) * (baseR + 0.28f),
                    0.52f, 0.52f, 0.52f);
        }

        if (ctx.tick % 3 == 0) {
            float a = ctx.tick * 18.0f;
            out.emitParticle(ParticleCue.Kind.ENCHANT, TrigLut.cosDeg(a) * baseR, centerY + 0.2, TrigLut.sinDeg(a) * baseR,
                    0.15f, 0.15f, 2);
            out.emitDust(0.0, centerY, 0.0, 0.65f, 2, 0xA78BFA, 0.9f);
        }
    }
}
