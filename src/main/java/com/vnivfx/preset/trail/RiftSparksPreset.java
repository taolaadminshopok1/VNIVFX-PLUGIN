package com.vnivfx.preset.trail;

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
 * RIFT_SPARKS — Velocity-aligned dimensional rift shards & end-rod spatial tear flashes
 * flickering and collapsing in the player's slipstream wake.
 */
public final class RiftSparksPreset implements PresetChoreographer {

    private static final int SHARDS = 8;

    private final List<DisplaySpec> specs;
    private final Vec3f dir = new Vec3f();
    private final Vec3f right = new Vec3f();
    private final Vec3f scratchHalf = new Vec3f();
    private final Quaternionf alignQuat = new Quaternionf();
    private final Quaternionf tiltQuat = new Quaternionf();

    public RiftSparksPreset() {
        DisplaySpec[] arr = new DisplaySpec[SHARDS];
        for (int i = 0; i < SHARDS; i++) {
            if (i % 3 == 0) {
                arr[i] = DisplaySpec.item("minecraft:amethyst_shard")
                        .interpolation(2, 2).glow(0x818CF8).build();
            } else {
                String mat = (i % 2 == 0) ? "minecraft:crying_obsidian" : "minecraft:purple_stained_glass";
                arr[i] = DisplaySpec.block(mat)
                        .interpolation(2, 2).glow(0xA855F7).build();
            }
        }
        this.specs = List.of(arr);
    }

    @Override
    public PresetId id() {
        return PresetId.RIFT_SPARKS;
    }

    @Override
    public List<DisplaySpec> displaySpecs() {
        return specs;
    }

    @Override
    public void evaluateFrame(FrameContext ctx, FrameOutput out) {
        int slots = Math.min(ctx.allowedDisplaySlots, SHARDS);
        float speed = PrismRibbonPreset.resolveTrailDirection(ctx, dir, right);
        float active = ctx.preview ? 1.0f : Math.min(1.0f, speed / 0.13f);
        alignQuat.setFromDirection(dir.x, dir.y, dir.z);

        for (int i = 0; i < SHARDS; i++) {
            if (i >= slots) {
                break;
            }
            DisplayTransform t = out.transform(i);
            t.transformationDuration = 2;
            t.glowing = true;
            t.glowColorOverride = (i % 2 == 0) ? 0x818CF8 : 0xC084FC;

            if (active < 0.12f) {
                t.setHidden();
                continue;
            }
            float cycle = ((ctx.tick * 0.16f) + (i / (float) SHARDS)) % 1.0f;
            float flash = Easing.EASE_OUT_EXPO.apply(PresetHelper.phase(cycle, 0.0f, 0.25f));
            float collapse = 1.0f - Easing.EASE_IN_CUBIC.apply(PresetHelper.phase(cycle, 0.45f, 1.0f));
            float scale = flash * collapse * active;

            float back = 0.35f + cycle * (2.5f + speed * 2.0f);
            float lateral = TrigLut.sinDeg(i * 115.0f + ctx.tick * 9.0f) * (0.28f + cycle * 0.35f);
            float vertical = 0.55f + 0.75f * Math.abs(TrigLut.cosDeg(i * 67.0f + cycle * 120.0f));

            float wx = -dir.x * back + right.x * lateral;
            float wz = -dir.z * back + right.z * lateral;

            tiltQuat.setFromEulerYXZDeg(i * 37.0f, ctx.tick * 16.0f, 45.0f);
            t.leftRotation.set(alignQuat).mul(tiltQuat);

            if (i % 3 == 0) {
                PresetHelper.placeCenteredItem(t, wx, vertical, wz, 0.55f * scale, 0.55f * scale, 0.55f * scale);
            } else {
                PresetHelper.placeCenteredBlock(t, wx, vertical, wz,
                        0.12f * scale, 0.46f * scale, 0.12f * scale, scratchHalf);
            }
        }

        if (active >= 0.15f && ctx.tick % 2 == 0) {
            out.emitParticle(ParticleCue.Kind.REVERSE_PORTAL, -dir.x * 0.7, 0.9, -dir.z * 0.7, 0.38f, 0.06f, 4);
            out.emitParticle(ParticleCue.Kind.ELECTRIC_SPARK, -dir.x * 0.9, 1.0, -dir.z * 0.9, 0.3f, 0.04f, 2);
            out.emitDust(-dir.x * 0.8, 0.9, -dir.z * 0.8, 0.35f, 2, 0x818CF8, 0.95f);
        }
    }
}
