package com.vnivfx.storage;

import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable snapshot representing a player's equipped VFX slots and personal visibility setting.
 */
public final class PlayerVfxProfile {

    private final UUID playerId;
    private final PresetId killPreset;
    private final PresetId auraPreset;
    private final PresetId trailPreset;
    private final PresetId joinPreset;
    private final boolean vfxEnabled;

    public PlayerVfxProfile(
            UUID playerId,
            PresetId killPreset,
            PresetId auraPreset,
            PresetId trailPreset,
            PresetId joinPreset,
            boolean vfxEnabled
    ) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.killPreset = (killPreset != null && killPreset.fitsCategory(EffectCategory.KILL)) ? killPreset : null;
        this.auraPreset = (auraPreset != null && auraPreset.fitsCategory(EffectCategory.AURA)) ? auraPreset : null;
        this.trailPreset = (trailPreset != null && trailPreset.fitsCategory(EffectCategory.TRAIL)) ? trailPreset : null;
        this.joinPreset = (joinPreset != null && joinPreset.fitsCategory(EffectCategory.JOIN)) ? joinPreset : null;
        this.vfxEnabled = vfxEnabled;
    }

    public static PlayerVfxProfile defaultProfile(UUID playerId) {
        return new PlayerVfxProfile(playerId, null, null, null, null, true);
    }

    public UUID playerId() {
        return playerId;
    }

    public PresetId killPreset() {
        return killPreset;
    }

    public PresetId auraPreset() {
        return auraPreset;
    }

    public PresetId trailPreset() {
        return trailPreset;
    }

    public PresetId joinPreset() {
        return joinPreset;
    }

    public boolean vfxEnabled() {
        return vfxEnabled;
    }

    public PresetId equipped(EffectCategory category) {
        if (category == null) {
            return null;
        }
        return switch (category) {
            case KILL -> killPreset;
            case AURA -> auraPreset;
            case TRAIL -> trailPreset;
            case JOIN -> joinPreset;
        };
    }

    public PlayerVfxProfile withEquipped(EffectCategory category, PresetId preset) {
        if (category == null) {
            return this;
        }
        PresetId valid = (preset != null && preset.fitsCategory(category)) ? preset : null;
        return switch (category) {
            case KILL -> new PlayerVfxProfile(playerId, valid, auraPreset, trailPreset, joinPreset, vfxEnabled);
            case AURA -> new PlayerVfxProfile(playerId, killPreset, valid, trailPreset, joinPreset, vfxEnabled);
            case TRAIL -> new PlayerVfxProfile(playerId, killPreset, auraPreset, valid, joinPreset, vfxEnabled);
            case JOIN -> new PlayerVfxProfile(playerId, killPreset, auraPreset, trailPreset, valid, vfxEnabled);
        };
    }

    public PlayerVfxProfile withClearedAll() {
        return new PlayerVfxProfile(playerId, null, null, null, null, vfxEnabled);
    }

    public PlayerVfxProfile withVfxEnabled(boolean enabled) {
        return new PlayerVfxProfile(playerId, killPreset, auraPreset, trailPreset, joinPreset, enabled);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof PlayerVfxProfile other)) {
            return false;
        }
        return vfxEnabled == other.vfxEnabled
                && playerId.equals(other.playerId)
                && killPreset == other.killPreset
                && auraPreset == other.auraPreset
                && trailPreset == other.trailPreset
                && joinPreset == other.joinPreset;
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerId, killPreset, auraPreset, trailPreset, joinPreset, vfxEnabled);
    }
}
