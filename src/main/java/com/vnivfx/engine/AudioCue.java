package com.vnivfx.engine;

/**
 * Reusable 3-layer spatial audio chord cue (sub-bass impact + harmonic mid + decay tail).
 * Sound keys use standard Minecraft namespaced keys (without enum assumptions) for 1.21.x registry safety.
 */
public final class AudioCue {

    public String subBassKey;
    public float subBassVolume;
    public float subBassPitch;

    public String harmonicKey;
    public float harmonicVolume;
    public float harmonicPitch;

    public String decayTailKey;
    public float decayTailVolume;
    public float decayTailPitch;
    public int decayTailDelayTicks;

    public void set(
            String subBassKey, float subBassVolume, float subBassPitch,
            String harmonicKey, float harmonicVolume, float harmonicPitch,
            String decayTailKey, float decayTailVolume, float decayTailPitch,
            int decayTailDelayTicks
    ) {
        this.subBassKey = subBassKey;
        this.subBassVolume = subBassVolume;
        this.subBassPitch = subBassPitch;
        this.harmonicKey = harmonicKey;
        this.harmonicVolume = harmonicVolume;
        this.harmonicPitch = harmonicPitch;
        this.decayTailKey = decayTailKey;
        this.decayTailVolume = decayTailVolume;
        this.decayTailPitch = decayTailPitch;
        this.decayTailDelayTicks = Math.max(0, decayTailDelayTicks);
    }

    public boolean isFinite() {
        return Float.isFinite(subBassVolume) && Float.isFinite(subBassPitch)
                && Float.isFinite(harmonicVolume) && Float.isFinite(harmonicPitch)
                && Float.isFinite(decayTailVolume) && Float.isFinite(decayTailPitch);
    }
}
