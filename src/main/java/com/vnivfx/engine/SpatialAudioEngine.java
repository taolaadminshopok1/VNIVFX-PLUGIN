package com.vnivfx.engine;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cross-version registry-safe 3-layer spatial audio dispatcher:
 * Layer 1: Sub-bass impact
 * Layer 2: Harmonic mid
 * Layer 3: Delayed decay tail (ticked cleanly on the main thread without per-sound BukkitRunnables)
 */
public final class SpatialAudioEngine {

    private record DelayedTail(
            int remainingTicks,
            String worldName,
            double x,
            double y,
            double z,
            String soundKey,
            float volume,
            float pitch,
            List<UUID> viewers
    ) {
        DelayedTail decremented() {
            return new DelayedTail(remainingTicks - 1, worldName, x, y, z, soundKey, volume, pitch, viewers);
        }
    }

    private final Map<String, Sound> soundCache = new ConcurrentHashMap<>();
    private final List<DelayedTail> pendingTails = new ArrayList<>();
    private volatile float masterVolume = 1.0f;
    private volatile boolean enabled = true;

    public void setMasterVolume(float volume) {
        this.masterVolume = Math.max(0.0f, Math.min(2.0f, Float.isFinite(volume) ? volume : 1.0f));
    }

    public float masterVolume() {
        return masterVolume;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Dispatches a 3-layer spatial audio chord strictly to the filtered viewer list.
     * Must be invoked on the server main thread.
     */
    public void playChord(
            String worldName,
            double x,
            double y,
            double z,
            AudioCue cue,
            List<UUID> viewers
    ) {
        if (!enabled || masterVolume <= 0.001f || cue == null || !cue.isFinite() || viewers == null || viewers.isEmpty()) {
            return;
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return;
        }
        Location loc = new Location(world, x, y, z);

        // Layer 1: Sub-bass impact
        if (cue.subBassKey != null && cue.subBassVolume > 0.0f) {
            playLayer(loc, cue.subBassKey, cue.subBassVolume * masterVolume, cue.subBassPitch, viewers);
        }
        // Layer 2: Harmonic mid
        if (cue.harmonicKey != null && cue.harmonicVolume > 0.0f) {
            playLayer(loc, cue.harmonicKey, cue.harmonicVolume * masterVolume, cue.harmonicPitch, viewers);
        }
        // Layer 3: Decay tail (immediate or scheduled in main-thread queue)
        if (cue.decayTailKey != null && cue.decayTailVolume > 0.0f) {
            if (cue.decayTailDelayTicks <= 0) {
                playLayer(loc, cue.decayTailKey, cue.decayTailVolume * masterVolume, cue.decayTailPitch, viewers);
            } else {
                pendingTails.add(new DelayedTail(
                        cue.decayTailDelayTicks,
                        worldName,
                        x,
                        y,
                        z,
                        cue.decayTailKey,
                        cue.decayTailVolume * masterVolume,
                        cue.decayTailPitch,
                        new ArrayList<>(viewers)
                ));
            }
        }
    }

    /**
     * Advances queued decay-tail sounds on the main server tick.
     */
    public void tick() {
        if (pendingTails.isEmpty()) {
            return;
        }
        for (int i = pendingTails.size() - 1; i >= 0; i--) {
            DelayedTail tail = pendingTails.get(i);
            if (tail.remainingTicks <= 1) {
                pendingTails.remove(i);
                World world = Bukkit.getWorld(tail.worldName);
                if (world != null && enabled) {
                    Location loc = new Location(world, tail.x, tail.y, tail.z);
                    playLayer(loc, tail.soundKey, tail.volume, tail.pitch, tail.viewers);
                }
            } else {
                pendingTails.set(i, tail.decremented());
            }
        }
    }

    public void clearPending() {
        pendingTails.clear();
    }

    private void playLayer(Location loc, String key, float volume, float pitch, List<UUID> viewers) {
        if (volume <= 0.001f) {
            return;
        }
        float clampedPitch = Math.max(0.5f, Math.min(2.0f, pitch));
        Sound resolved = resolveSound(key);
        for (int i = 0; i < viewers.size(); i++) {
            Player viewer = Bukkit.getPlayer(viewers.get(i));
            if (viewer == null || !viewer.isOnline() || viewer.getWorld() != loc.getWorld()) {
                continue;
            }
            if (resolved != null) {
                viewer.playSound(loc, resolved, SoundCategory.PLAYERS, volume, clampedPitch);
            } else {
                // Fallback to string key so custom/newer 1.21.x sounds still work safely
                viewer.playSound(loc, key, SoundCategory.PLAYERS, volume, clampedPitch);
            }
        }
    }

    /**
     * Cross-version registry-safe sound lookup using Registry.SOUND_EVENT (no deprecated Sound.valueOf).
     */
    public Sound resolveSound(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        return soundCache.computeIfAbsent(rawKey, key -> {
            try {
                NamespacedKey nsKey = key.contains(":")
                        ? NamespacedKey.fromString(key)
                        : NamespacedKey.minecraft(key);
                if (nsKey == null) {
                    return null;
                }
                return Registry.SOUND_EVENT.get(nsKey);
            } catch (Throwable ignored) {
                return null;
            }
        });
    }
}
