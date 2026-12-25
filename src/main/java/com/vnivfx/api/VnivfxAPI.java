package com.vnivfx.api;

import com.vnivfx.engine.AdaptiveLodController;
import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import com.vnivfx.engine.VfxSession;
import com.vnivfx.preset.PresetRegistry;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Commercial public Java API for integrating VNIVFX with Crates, Bosses, Minigames,
 * or VNIAC dramatic ban cinematics.
 */
public final class VnivfxAPI {

    public interface Provider {
        VfxSession playCinematic(
                PresetId presetId,
                EffectCategory category,
                Location location,
                Player sourcePlayer,
                Player privateViewer,
                TriggerSource triggerSource
        );

        PresetId getEquipped(UUID playerId, EffectCategory category);

        boolean setEquipped(UUID playerId, EffectCategory category, PresetId presetId);

        boolean isEnabled(UUID playerId);

        void setEnabled(UUID playerId, boolean enabled);

        int getActiveDisplayCount();

        AdaptiveLodController.LodTier getLodTier();

        PresetRegistry getPresetRegistry();
    }

    private static volatile Provider provider;

    private VnivfxAPI() {
    }

    public static void bind(Provider instance) {
        provider = instance;
    }

    public static void unbind() {
        provider = null;
    }

    public static boolean isAvailable() {
        return provider != null;
    }

    public static VfxSession play(PresetId presetId, Location location) {
        Provider p = provider;
        if (p == null || presetId == null || location == null) {
            return null;
        }
        return p.playCinematic(presetId, presetId.primaryCategory(), location, null, null, TriggerSource.API);
    }

    public static VfxSession play(PresetId presetId, Player target) {
        Provider p = provider;
        if (p == null || presetId == null || target == null || !target.isOnline()) {
            return null;
        }
        return p.playCinematic(presetId, presetId.primaryCategory(), target.getLocation(), target, null, TriggerSource.API);
    }

    public static VfxSession play(String presetName, Location location) {
        PresetId id = PresetId.fromString(presetName);
        return id != null ? play(id, location) : null;
    }

    public static VfxSession playPrivate(PresetId presetId, Location location, Player viewer) {
        Provider p = provider;
        if (p == null || presetId == null || location == null || viewer == null || !viewer.isOnline()) {
            return null;
        }
        return p.playCinematic(presetId, presetId.primaryCategory(), location, viewer, viewer, TriggerSource.API);
    }

    public static VfxSession playCinematic(
            PresetId presetId,
            EffectCategory category,
            Location location,
            Player sourcePlayer,
            Player privateViewer,
            TriggerSource triggerSource
    ) {
        Provider p = provider;
        if (p == null || presetId == null || location == null) {
            return null;
        }
        return p.playCinematic(presetId, category, location, sourcePlayer, privateViewer, triggerSource);
    }

    public static PresetId getEquipped(UUID playerId, EffectCategory category) {
        Provider p = provider;
        return (p != null && playerId != null && category != null) ? p.getEquipped(playerId, category) : null;
    }

    public static boolean setEquipped(UUID playerId, EffectCategory category, PresetId presetId) {
        Provider p = provider;
        return p != null && playerId != null && category != null && p.setEquipped(playerId, category, presetId);
    }

    public static boolean isEnabled(UUID playerId) {
        Provider p = provider;
        return p == null || playerId == null || p.isEnabled(playerId);
    }

    public static void setEnabled(UUID playerId, boolean enabled) {
        Provider p = provider;
        if (p != null && playerId != null) {
            p.setEnabled(playerId, enabled);
        }
    }

    public static int getActiveDisplayCount() {
        Provider p = provider;
        return p != null ? p.getActiveDisplayCount() : 0;
    }

    public static AdaptiveLodController.LodTier getLodTier() {
        Provider p = provider;
        return p != null ? p.getLodTier() : AdaptiveLodController.LodTier.FULL;
    }

    public static PresetRegistry getPresetRegistry() {
        Provider p = provider;
        return p != null ? p.getPresetRegistry() : null;
    }
}
