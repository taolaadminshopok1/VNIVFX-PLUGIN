package com.vnivfx.engine;

import org.bukkit.Material;

import java.util.Locale;

/**
 * Canonical catalog of all 16 choreographed VFX presets in VNIVFX.
 */
public enum PresetId {

    // Kill Effects (6) — 3-act choreography: Charge -> Impact Shockwave -> Afterglow
    VOID_RIFT(EffectCategory.KILL, "Void Rift", "&#8B5CF6", Material.CRYING_OBSIDIAN, 56, false, 0x8B5CF6),
    SOLAR_SMITE(EffectCategory.KILL, "Solar Smite", "&#FBBF24", Material.SUNFLOWER, 54, false, 0xFBBF24),
    FROST_SHATTER(EffectCategory.KILL, "Frost Shatter", "&#38BDF8", Material.BLUE_ICE, 54, false, 0x38BDF8),
    BLOOD_ECLIPSE(EffectCategory.KILL, "Blood Eclipse", "&#EF4444", Material.REDSTONE_BLOCK, 56, false, 0xEF4444),
    CHRONO_FREEZE(EffectCategory.KILL, "Chrono Freeze", "&#34D399", Material.CLOCK, 58, false, 0x34D399),
    SOUL_ASCENSION(EffectCategory.KILL, "Soul Ascension", "&#22D3EE", Material.SOUL_LANTERN, 56, false, 0x22D3EE),

    // Auras & 3D Wings (6) — continuous loops reacting to yaw/movement/sprint/jump
    SERAPH_WINGS(EffectCategory.AURA, "Seraph Wings", "&#FDE68A", Material.FEATHER, 100, true, 0xFDE68A),
    ORBITAL_RUNES(EffectCategory.AURA, "Orbital Runes", "&#A78BFA", Material.AMETHYST_CLUSTER, 100, true, 0xA78BFA),
    SOLAR_CORONA(EffectCategory.AURA, "Solar Corona", "&#FB923C", Material.BLAZE_POWDER, 100, true, 0xFB923C),
    FROST_CROWN(EffectCategory.AURA, "Frost Crown", "&#7DD3FC", Material.PACKED_ICE, 100, true, 0x7DD3FC),
    VOID_HALO(EffectCategory.AURA, "Void Halo", "&#6366F1", Material.OBSIDIAN, 100, true, 0x6366F1),
    PHANTOM_CLOAK(EffectCategory.AURA, "Phantom Cloak", "&#2DD4BF", Material.PHANTOM_MEMBRANE, 100, true, 0x2DD4BF),

    // Movement Trails (4) — velocity-aligned / terrain-snapped trails
    PRISM_RIBBON(EffectCategory.TRAIL, "Prism Ribbon", "&#C084FC", Material.AMETHYST_SHARD, 100, true, 0xC084FC),
    EMBER_WAKE(EffectCategory.TRAIL, "Ember Wake", "&#F97316", Material.MAGMA_CREAM, 100, true, 0xF97316),
    FROST_STEP(EffectCategory.TRAIL, "Frost Step", "&#67E8F9", Material.SNOWBALL, 100, true, 0x67E8F9),
    RIFT_SPARKS(EffectCategory.TRAIL, "Rift Sparks", "&#818CF8", Material.ENDER_PEARL, 100, true, 0x818CF8);

    private final EffectCategory primaryCategory;
    private final String displayName;
    private final String accentHex;
    private final Material guiIcon;
    private final int defaultDurationTicks;
    private final boolean continuous;
    private final int accentRgb;
    private final String permission;

    PresetId(
            EffectCategory primaryCategory,
            String displayName,
            String accentHex,
            Material guiIcon,
            int defaultDurationTicks,
            boolean continuous,
            int accentRgb
    ) {
        this.primaryCategory = primaryCategory;
        this.displayName = displayName;
        this.accentHex = accentHex;
        this.guiIcon = guiIcon;
        this.defaultDurationTicks = defaultDurationTicks;
        this.continuous = continuous;
        this.accentRgb = accentRgb;
        this.permission = "vnivfx.preset." + name().toLowerCase(Locale.ROOT);
    }

    public EffectCategory primaryCategory() {
        return primaryCategory;
    }

    public String displayName() {
        return displayName;
    }

    public String accentHex() {
        return accentHex;
    }

    public Material guiIcon() {
        return guiIcon;
    }

    public int defaultDurationTicks() {
        return defaultDurationTicks;
    }

    public boolean isContinuous() {
        return continuous;
    }

    public int accentRgb() {
        return accentRgb;
    }

    public String permission() {
        return permission;
    }

    /**
     * Join cinematic slot accepts any of the 16 presets; other slots accept matching category presets.
     */
    public boolean fitsCategory(EffectCategory category) {
        if (category == null) {
            return false;
        }
        return category == EffectCategory.JOIN || this.primaryCategory == category;
    }

    public static PresetId fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        for (PresetId id : values()) {
            if (id.name().equals(normalized)) {
                return id;
            }
        }
        return null;
    }
}
