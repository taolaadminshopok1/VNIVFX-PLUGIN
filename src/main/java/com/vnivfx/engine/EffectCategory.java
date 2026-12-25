package com.vnivfx.engine;

import java.util.Locale;

/**
 * Equipment and GUI categories supported by VNIVFX.
 */
public enum EffectCategory {
    KILL("kill", "Kill Effects"),
    AURA("aura", "Auras & 3D Wings"),
    TRAIL("trail", "Movement Trails"),
    JOIN("join", "Join Cinematics");

    private final String key;
    private final String defaultDisplayName;

    EffectCategory(String key, String defaultDisplayName) {
        this.key = key;
        this.defaultDisplayName = defaultDisplayName;
    }

    public String key() {
        return key;
    }

    public String defaultDisplayName() {
        return defaultDisplayName;
    }

    public static EffectCategory fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        for (EffectCategory c : values()) {
            if (c.name().equals(norm) || c.key.equalsIgnoreCase(norm)) {
                return c;
            }
        }
        return null;
    }
}
