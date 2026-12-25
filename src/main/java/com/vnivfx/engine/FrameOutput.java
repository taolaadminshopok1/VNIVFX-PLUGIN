package com.vnivfx.engine;

import com.vnivfx.math.DisplayTransform;

/**
 * Pre-allocated zero-GC output buffer populated by a PresetChoreographer during a single tick.
 * Eliminates per-tick list/array allocations in the 20 TPS render loop.
 */
public final class FrameOutput {

    public static final int MAX_PARTICLES_PER_FRAME = 32;
    public static final int MAX_AUDIO_CUES_PER_FRAME = 4;

    private final DisplayTransform[] transforms;
    private final ParticleCue[] particles;
    private final AudioCue[] audioCues;

    private int activeTransformCount;
    private int particleCount;
    private int audioCueCount;

    public FrameOutput(int maxDisplaySlots) {
        int slots = Math.max(1, maxDisplaySlots);
        this.transforms = new DisplayTransform[slots];
        for (int i = 0; i < slots; i++) {
            this.transforms[i] = new DisplayTransform();
        }
        this.particles = new ParticleCue[MAX_PARTICLES_PER_FRAME];
        for (int i = 0; i < MAX_PARTICLES_PER_FRAME; i++) {
            this.particles[i] = new ParticleCue();
        }
        this.audioCues = new AudioCue[MAX_AUDIO_CUES_PER_FRAME];
        for (int i = 0; i < MAX_AUDIO_CUES_PER_FRAME; i++) {
            this.audioCues[i] = new AudioCue();
        }
    }

    public void beginFrame(int slotCount) {
        this.activeTransformCount = Math.min(slotCount, transforms.length);
        for (int i = 0; i < activeTransformCount; i++) {
            transforms[i].reset();
        }
        this.particleCount = 0;
        this.audioCueCount = 0;
    }

    public int transformCapacity() {
        return transforms.length;
    }

    public int activeTransformCount() {
        return activeTransformCount;
    }

    public DisplayTransform transform(int slotIndex) {
        return transforms[slotIndex];
    }

    public void emitParticle(
            ParticleCue.Kind kind,
            double offsetX, double offsetY, double offsetZ,
            float spreadX, float spreadY, float spreadZ,
            float speed, int count,
            int rgbHex, float dustScale
    ) {
        if (particleCount >= particles.length || count <= 0) {
            return;
        }
        particles[particleCount++].set(
                kind, offsetX, offsetY, offsetZ,
                spreadX, spreadY, spreadZ,
                speed, count, rgbHex, dustScale
        );
    }

    public void emitParticle(
            ParticleCue.Kind kind,
            double offsetX, double offsetY, double offsetZ,
            float spread, float speed, int count
    ) {
        emitParticle(kind, offsetX, offsetY, offsetZ, spread, spread, spread, speed, count, 0xFFFFFF, 1.0f);
    }

    public void emitDust(
            double offsetX, double offsetY, double offsetZ,
            float spread, int count, int rgbHex, float dustScale
    ) {
        emitParticle(ParticleCue.Kind.DUST, offsetX, offsetY, offsetZ, spread, spread, spread, 0.0f, count, rgbHex, dustScale);
    }

    public int particleCount() {
        return particleCount;
    }

    public ParticleCue particle(int index) {
        return particles[index];
    }

    public void emitAudio(
            String subBassKey, float subBassVolume, float subBassPitch,
            String harmonicKey, float harmonicVolume, float harmonicPitch,
            String decayTailKey, float decayTailVolume, float decayTailPitch,
            int decayTailDelayTicks
    ) {
        if (audioCueCount >= audioCues.length) {
            return;
        }
        audioCues[audioCueCount++].set(
                subBassKey, subBassVolume, subBassPitch,
                harmonicKey, harmonicVolume, harmonicPitch,
                decayTailKey, decayTailVolume, decayTailPitch,
                decayTailDelayTicks
        );
    }

    public int audioCueCount() {
        return audioCueCount;
    }

    public AudioCue audioCue(int index) {
        return audioCues[index];
    }
}
