package com.vnivfx.preset;

import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.FrameContext;
import com.vnivfx.engine.FrameOutput;
import com.vnivfx.engine.PresetChoreographer;
import com.vnivfx.engine.PresetId;
import com.vnivfx.math.DisplayTransform;
import com.vnivfx.packet.DisplayKind;
import com.vnivfx.packet.DisplaySpec;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PresetChoreographyTest {

    @Test
    void registryContainsAll16PresetsAcrossCategoriesAndAllThreeDisplayKinds() {
        PresetRegistry registry = new PresetRegistry();
        assertEquals(16, registry.count());
        assertEquals(6, registry.presetsForCategory(EffectCategory.KILL).size());
        assertEquals(6, registry.presetsForCategory(EffectCategory.AURA).size());
        assertEquals(4, registry.presetsForCategory(EffectCategory.TRAIL).size());
        assertEquals(16, registry.presetsForCategory(EffectCategory.JOIN).size());

        Set<DisplayKind> observedKinds = EnumSet.noneOf(DisplayKind.class);
        for (PresetId id : PresetId.values()) {
            PresetChoreographer choreographer = registry.newInstance(id);
            assertFalse(choreographer.displaySpecs().isEmpty(), id + " has no display specs");
            for (DisplaySpec spec : choreographer.displaySpecs()) {
                observedKinds.add(spec.kind());
            }
        }
        assertTrue(observedKinds.contains(DisplayKind.BLOCK_DISPLAY));
        assertTrue(observedKinds.contains(DisplayKind.ITEM_DISPLAY));
        assertTrue(observedKinds.contains(DisplayKind.TEXT_DISPLAY));
    }

    @Test
    void all16PresetsProduceStrictlyFiniteTransformsParticlesAndAudioAcrossAllStates() {
        PresetRegistry registry = new PresetRegistry();
        FrameContext ctx = new FrameContext();

        for (PresetId id : PresetId.values()) {
            PresetChoreographer choreographer = registry.newInstance(id);
            int maxSlots = choreographer.maxDisplaySlots();
            FrameOutput out = new FrameOutput(maxSlots);
            int totalFrames = choreographer.durationTicks();

            boolean sawVisibleDisplay = false;
            boolean sawParticles = false;
            int audioEvents = 0;

            for (int tick = 0; tick < totalFrames; tick++) {
                ctx.reset();
                ctx.anchorX = 100.0;
                ctx.anchorY = 65.0;
                ctx.anchorZ = -42.0;
                ctx.groundY = 64.02;
                ctx.yawDeg = (tick * 13.0f) % 360.0f;
                ctx.pitchDeg = -10.0f;
                ctx.velocityX = 0.22f;
                ctx.velocityY = (tick % 10 < 5) ? 0.14f : -0.05f;
                ctx.velocityZ = -0.18f;
                ctx.horizontalSpeed = 0.28f;
                ctx.sprinting = (tick % 20 >= 10);
                ctx.airborne = (tick % 16 >= 12);
                ctx.preview = (tick % 30 == 0);
                ctx.tick = tick;
                ctx.durationTicks = totalFrames;
                ctx.progress = tick / (float) Math.max(1, totalFrames - 1);
                ctx.allowedDisplaySlots = maxSlots;
                ctx.particleDensity = 1.0f;

                out.beginFrame(maxSlots);
                choreographer.evaluateFrame(ctx, out);

                for (int s = 0; s < out.activeTransformCount(); s++) {
                    DisplayTransform t = out.transform(s);
                    assertTrue(t.isFinite(), id + " produced non-finite transform at tick=" + tick + " slot=" + s);
                    if (t.visible && (t.scale.x > 0.01f || t.scale.y > 0.01f || t.scale.z > 0.01f)) {
                        sawVisibleDisplay = true;
                    }
                }
                for (int p = 0; p < out.particleCount(); p++) {
                    assertTrue(out.particle(p).isFinite(), id + " non-finite particle at tick=" + tick);
                    sawParticles = true;
                }
                for (int a = 0; a < out.audioCueCount(); a++) {
                    assertTrue(out.audioCue(a).isFinite(), id + " non-finite audio at tick=" + tick);
                    audioEvents++;
                }
            }

            assertTrue(sawVisibleDisplay, id + " never emitted a visible 3D display");
            assertTrue(sawParticles, id + " never emitted particles");
            if (id.primaryCategory() == EffectCategory.KILL) {
                assertTrue(audioEvents >= 3, id + " kill effect must emit 3-act spatial audio cues");
            }
        }
    }

    @Test
    void aurasReactToPlayerYawAndSprintState() {
        PresetRegistry registry = new PresetRegistry();
        for (PresetId id : registry.presetsForCategory(EffectCategory.AURA)) {
            PresetChoreographer choreographer = registry.newInstance(id);
            int slots = choreographer.maxDisplaySlots();
            FrameOutput idleOut = new FrameOutput(slots);
            FrameOutput sprintOut = new FrameOutput(slots);

            FrameContext ctx = new FrameContext();
            ctx.tick = 14;
            ctx.durationTicks = choreographer.durationTicks();
            ctx.allowedDisplaySlots = slots;
            ctx.yawDeg = 0.0f;
            ctx.sprinting = false;
            ctx.airborne = false;
            idleOut.beginFrame(slots);
            choreographer.evaluateFrame(ctx, idleOut);

            ctx.yawDeg = 90.0f;
            ctx.sprinting = true;
            ctx.airborne = true;
            ctx.horizontalSpeed = 0.35f;
            sprintOut.beginFrame(slots);
            choreographer.evaluateFrame(ctx, sprintOut);

            float totalDelta = 0.0f;
            for (int s = 0; s < slots; s++) {
                DisplayTransform a = idleOut.transform(s);
                DisplayTransform b = sprintOut.transform(s);
                totalDelta += Math.abs(a.translation.x - b.translation.x)
                        + Math.abs(a.translation.y - b.translation.y)
                        + Math.abs(a.translation.z - b.translation.z);
            }
            assertNotEquals(0.0f, totalDelta, id + " did not react to yaw/sprint/jump");
            assertTrue(totalDelta > 0.15f, id + " reaction delta too small: " + totalDelta);
        }
    }
}
