package com.vnivfx.config;

import com.vnivfx.engine.EffectCategory;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Typed configuration snapshot backed by config.yml.
 */
public final class VfxConfig {

    private String language = "en";
    private double viewDistance = 36.0;
    private int globalDisplayCap = 512;
    private int maxOneShotSessions = 96;
    private double lodStepDownMspt = 42.0;
    private double lodPauseAuraMspt = 48.0;
    private double previewDistance = 3.0;
    private int previewCooldownSeconds = 5;
    private int joinCooldownSeconds = 30;
    private boolean soundEnabled = true;
    private float soundMasterVolume = 1.0f;
    private boolean killTriggerOnMobs = false;
    private boolean bedrockReducedDensity = true;
    private final Map<EffectCategory, Boolean> categoryEnabled = new EnumMap<>(EffectCategory.class);

    public VfxConfig() {
        for (EffectCategory c : EffectCategory.values()) {
            categoryEnabled.put(c, Boolean.TRUE);
        }
    }

    public void reloadFrom(FileConfiguration cfg) {
        if (cfg == null) {
            return;
        }
        String rawLang = cfg.getString("language", "en");
        this.language = (rawLang != null && rawLang.trim().toLowerCase(Locale.ROOT).equals("vi")) ? "vi" : "en";
        this.viewDistance = clampDouble(cfg.getDouble("engine.view-distance", 36.0), 8.0, 128.0);
        this.globalDisplayCap = clampInt(cfg.getInt("engine.global-display-cap", 512), 32, 4096);
        this.maxOneShotSessions = clampInt(cfg.getInt("engine.max-oneshot-sessions", 96), 8, 512);
        this.lodStepDownMspt = clampDouble(cfg.getDouble("engine.lod.step-down-mspt", 42.0), 20.0, 80.0);
        this.lodPauseAuraMspt = clampDouble(cfg.getDouble("engine.lod.pause-aura-mspt", 48.0), this.lodStepDownMspt + 2.0, 100.0);
        this.previewDistance = clampDouble(cfg.getDouble("preview.distance", 3.0), 1.5, 6.0);
        this.previewCooldownSeconds = clampInt(cfg.getInt("preview.cooldown-seconds", 5), 0, 120);
        this.joinCooldownSeconds = clampInt(cfg.getInt("join.cooldown-seconds", 30), 0, 600);
        this.soundEnabled = cfg.getBoolean("audio.enabled", true);
        this.soundMasterVolume = (float) clampDouble(cfg.getDouble("audio.master-volume", 1.0), 0.0, 2.0);
        this.killTriggerOnMobs = cfg.getBoolean("triggers.kill-on-mobs", false);
        this.bedrockReducedDensity = cfg.getBoolean("compatibility.bedrock-reduced-density", true);

        categoryEnabled.put(EffectCategory.KILL, cfg.getBoolean("categories.kill", true));
        categoryEnabled.put(EffectCategory.AURA, cfg.getBoolean("categories.aura", true));
        categoryEnabled.put(EffectCategory.TRAIL, cfg.getBoolean("categories.trail", true));
        categoryEnabled.put(EffectCategory.JOIN, cfg.getBoolean("categories.join", true));
    }

    public String language() {
        return language;
    }

    public double viewDistance() {
        return viewDistance;
    }

    public int globalDisplayCap() {
        return globalDisplayCap;
    }

    public int maxOneShotSessions() {
        return maxOneShotSessions;
    }

    public double lodStepDownMspt() {
        return lodStepDownMspt;
    }

    public double lodPauseAuraMspt() {
        return lodPauseAuraMspt;
    }

    public double previewDistance() {
        return previewDistance;
    }

    public int previewCooldownSeconds() {
        return previewCooldownSeconds;
    }

    public int joinCooldownSeconds() {
        return joinCooldownSeconds;
    }

    public boolean soundEnabled() {
        return soundEnabled;
    }

    public float soundMasterVolume() {
        return soundMasterVolume;
    }

    public boolean killTriggerOnMobs() {
        return killTriggerOnMobs;
    }

    public boolean bedrockReducedDensity() {
        return bedrockReducedDensity;
    }

    public boolean isCategoryEnabled(EffectCategory category) {
        return category != null && Boolean.TRUE.equals(categoryEnabled.getOrDefault(category, Boolean.TRUE));
    }

    private static double clampDouble(double val, double min, double max) {
        if (!Double.isFinite(val)) {
            return min;
        }
        return Math.max(min, Math.min(max, val));
    }

    private static int clampInt(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
