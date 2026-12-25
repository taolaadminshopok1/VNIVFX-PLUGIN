package com.vnivfx.hook;

import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetId;
import com.vnivfx.engine.VfxEngine;
import com.vnivfx.storage.PlayerVfxProfile;
import com.vnivfx.storage.SqliteProfileRepository;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * PlaceholderAPI expansion providing:
 * %vnivfx_kill%, %vnivfx_aura%, %vnivfx_trail%, %vnivfx_enabled%
 * plus bonus %vnivfx_join%, %vnivfx_lod%, %vnivfx_displays%.
 */
public final class PlaceholderApiHook extends PlaceholderExpansion {

    private final String pluginVersion;
    private final SqliteProfileRepository repository;
    private final VfxEngine engine;

    public PlaceholderApiHook(
            String pluginVersion,
            SqliteProfileRepository repository,
            VfxEngine engine
    ) {
        this.pluginVersion = pluginVersion;
        this.repository = repository;
        this.engine = engine;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "vnivfx";
    }

    @Override
    public @NotNull String getAuthor() {
        return "VNIVFX";
    }

    @Override
    public @NotNull String getVersion() {
        return pluginVersion;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        String key = params.toLowerCase(Locale.ROOT);
        if ("lod".equals(key)) {
            return engine.lodController().currentTier().name();
        }
        if ("displays".equals(key)) {
            return String.valueOf(engine.displayManager().activeDisplayCount());
        }
        if (player == null) {
            return "";
        }
        PlayerVfxProfile profile = repository.getCached(player.getUniqueId());
        if (profile == null) {
            return "None";
        }
        return switch (key) {
            case "kill" -> formatPreset(profile.equipped(EffectCategory.KILL));
            case "aura" -> formatPreset(profile.equipped(EffectCategory.AURA));
            case "trail" -> formatPreset(profile.equipped(EffectCategory.TRAIL));
            case "join" -> formatPreset(profile.equipped(EffectCategory.JOIN));
            case "enabled" -> profile.vfxEnabled() ? "ON" : "OFF";
            default -> null;
        };
    }

    private static String formatPreset(PresetId preset) {
        return preset != null ? preset.displayName() : "None";
    }
}
