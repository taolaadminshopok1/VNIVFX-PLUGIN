package com.vnivfx.preset;

import com.vnivfx.engine.EffectCategory;
import com.vnivfx.engine.PresetChoreographer;
import com.vnivfx.engine.PresetId;
import com.vnivfx.preset.aura.FrostCrownPreset;
import com.vnivfx.preset.aura.OrbitalRunesPreset;
import com.vnivfx.preset.aura.PhantomCloakPreset;
import com.vnivfx.preset.aura.SeraphWingsPreset;
import com.vnivfx.preset.aura.SolarCoronaPreset;
import com.vnivfx.preset.aura.VoidHaloPreset;
import com.vnivfx.preset.kill.BloodEclipsePreset;
import com.vnivfx.preset.kill.ChronoFreezePreset;
import com.vnivfx.preset.kill.FrostShatterPreset;
import com.vnivfx.preset.kill.SolarSmitePreset;
import com.vnivfx.preset.kill.SoulAscensionPreset;
import com.vnivfx.preset.kill.VoidRiftPreset;
import com.vnivfx.preset.trail.EmberWakePreset;
import com.vnivfx.preset.trail.FrostStepPreset;
import com.vnivfx.preset.trail.PrismRibbonPreset;
import com.vnivfx.preset.trail.RiftSparksPreset;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Immutable catalog mapping all 16 {@link PresetId} entries to their dedicated {@link PresetChoreographer} factories.
 * Each active session gets its own choreographer instance so zero-GC scratch fields never collide across sessions.
 */
public final class PresetRegistry {

    private final Map<PresetId, Supplier<PresetChoreographer>> factories = new EnumMap<>(PresetId.class);
    private final Map<PresetId, PresetChoreographer> prototypes = new EnumMap<>(PresetId.class);

    public PresetRegistry() {
        // Kill Effects (6)
        register(PresetId.VOID_RIFT, VoidRiftPreset::new);
        register(PresetId.SOLAR_SMITE, SolarSmitePreset::new);
        register(PresetId.FROST_SHATTER, FrostShatterPreset::new);
        register(PresetId.BLOOD_ECLIPSE, BloodEclipsePreset::new);
        register(PresetId.CHRONO_FREEZE, ChronoFreezePreset::new);
        register(PresetId.SOUL_ASCENSION, SoulAscensionPreset::new);

        // Auras & 3D Wings (6)
        register(PresetId.SERAPH_WINGS, SeraphWingsPreset::new);
        register(PresetId.ORBITAL_RUNES, OrbitalRunesPreset::new);
        register(PresetId.SOLAR_CORONA, SolarCoronaPreset::new);
        register(PresetId.FROST_CROWN, FrostCrownPreset::new);
        register(PresetId.VOID_HALO, VoidHaloPreset::new);
        register(PresetId.PHANTOM_CLOAK, PhantomCloakPreset::new);

        // Movement Trails (4)
        register(PresetId.PRISM_RIBBON, PrismRibbonPreset::new);
        register(PresetId.EMBER_WAKE, EmberWakePreset::new);
        register(PresetId.FROST_STEP, FrostStepPreset::new);
        register(PresetId.RIFT_SPARKS, RiftSparksPreset::new);

        if (factories.size() != PresetId.values().length) {
            throw new IllegalStateException("PresetRegistry missing choreographer mappings: "
                    + factories.size() + " != " + PresetId.values().length);
        }
    }

    private void register(PresetId id, Supplier<PresetChoreographer> factory) {
        factories.put(id, factory);
        prototypes.put(id, factory.get());
    }

    public PresetChoreographer newInstance(PresetId id) {
        Supplier<PresetChoreographer> factory = factories.get(id);
        if (factory == null) {
            throw new IllegalArgumentException("Unregistered preset: " + id);
        }
        return factory.get();
    }

    public PresetChoreographer prototype(PresetId id) {
        return prototypes.get(id);
    }

    public Collection<PresetId> allPresetIds() {
        return Collections.unmodifiableSet(factories.keySet());
    }

    public List<PresetId> presetsForCategory(EffectCategory category) {
        if (category == EffectCategory.JOIN) {
            return List.of(PresetId.values());
        }
        List<PresetId> list = new ArrayList<>();
        for (PresetId id : PresetId.values()) {
            if (id.primaryCategory() == category) {
                list.add(id);
            }
        }
        return Collections.unmodifiableList(list);
    }

    public int count() {
        return factories.size();
    }
}
