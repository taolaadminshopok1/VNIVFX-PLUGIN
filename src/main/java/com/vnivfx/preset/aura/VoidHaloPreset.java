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
 * VOID_HALO — Counter-precessing obsidian & crying-obsidian halo ring with orbiting void satellite cubes
 * lagging smoothly behind movement and flaring vertically on jumps.
 */
public final class VoidHaloPreset implements PresetChoreographer {

    private static final int HALO_NODES = 6;
    private static final int SATELLITES = 3;
    private static final int TOTAL_SLOTS = HALO_NODES + SATELLITES;

    private final List<DisplaySpec> specs;
    private final Vec3f orbitVec = new Vec3f();
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf scratchQuat = new Quaternionf();

    public VoidHaloPreset() {
        DisplaySpec[] arr = new DisplaySpec[TOTAL_SLOTS];
        for (int i = 0; i < HALO_NODES; i++) {
            String mat = (i % 2 == 0) ? "minecraft:crying_obsidian" : "minecraft:obsidian";
            arr[i] = DisplaySpec.block(mat)
                    .interpolation(3, 2).glow(0x6366F1).build();
        }
        for (int i = 0; i < SATELLITES; i++) {
            arr[HALO_NODES + i] = DisplaySpec.block("minecraft:purple_stained_glass")
                    .interpolation(3, 2).glow(0xA855F7).build();
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.VOID_HALO;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, TOTAL_SLOTS);
        float precessionDeg = 14.0f + (ctx.sprinting ? 12.0f : 0.0f);
        float precAxisAngle = ctx.tick * 3.5f;
        float ax = TrigLut.cosDeg(precAxisAngle);
        float az = TrigLut.sinDeg(precAxisAngle);

        float haloY = 2.28f + (ctx.airborne ? 0.16f : 0.0f);
        float haloR = 0.62f + (ctx.sprinting ? 0.14f : 0.0f);

        for (int i = 0; i < HALO_NODES; i++) {
            if (i >= slots) {
                break;
            }
            DisplayTransform t = out.transform(i);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = 0x6366F1;

            float angle = (360.0f / HALO_NODES) * i + ctx.tick * 7.0f;
            float rx = TrigLut.cosDeg(angle) * haloR;
            float rz = TrigLut.sinDeg(angle) * haloR;
            Quaternionf.rotateRodrigues(rx, 0.0f, rz, ax, 0.0f, az, precessionDeg * TrigLut.DEG_TO_RAD, orbitVec);
            PresetHelper.composeAxisTiltSpin(t.leftRotation, ax, 0.0f, az, precessionDeg, -angle, scratchQuat);
            PresetHelper.placeCenteredBlock(t, orbitVec.x, haloY + orbitVec.y, orbitVec.z,
                    0.26f, 0.10f, 0.14f, scratchHalf);
        }

        // Orbiting Void Satellites around mid-body
        float satR = 1.05f + (ctx.airborne ? 0.35f : (ctx.sprinting ? 0.22f : 0.0f));
        for (int i = 0; i < SATELLITES; i++) {
            int slot = HALO_NODES + i;
            if (slot >= slots) {
                break;
            }
            DisplayTransform t = out.transform(slot);
            t.transformationDuration = 3;
            t.glowing = true;
            t.glowColorOverride = 0xA855F7;

            float angle = (360.0f / SATELLITES) * i - ctx.tick * (ctx.sprinting ? 12.0f : 6.5f);
            float y = 1.15f + 0.45f * TrigLut.sinDeg(ctx.tick * 8.0f + i * 120.0f);
            t.leftRotation.setFromEulerYXZDeg(ctx.tick * 15.0f + i * 45.0f, ctx.tick * 11.0f, 45.0f);
            PresetHelper.placeCenteredBlock(t, TrigLut.cosDeg(angle) * satR, y, TrigLut.sinDeg(angle) * satR,
                    0.22f, 0.22f, 0.22f, scratchHalf);
        }

        if (ctx.tick % 3 == 0) {
            out.emitParticle(ParticleCue.Kind.REVERSE_PORTAL, 0.0, haloY, 0.0, 0.4f, 0.04f, 3);
            out.emitDust(0.0, 1.25, 0.0, 0.6f, 2, 0x6366F1, 1.0f);
        }
    }
}
