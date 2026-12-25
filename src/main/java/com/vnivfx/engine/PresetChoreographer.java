package com.vnivfx.engine;

import com.vnivfx.packet.DisplaySpec;

import java.util.List;

/**
 * Pure deterministic choreographer for a single VFX preset.
 * Produces virtual DisplaySpec layouts and evaluates per-tick transforms, particles, and 3-layer spatial audio.
 */
public interface PresetChoreographer {

    PresetId id();

    /**
     * Ordered list of DisplaySpec definitions used by this preset.
     * Index i corresponds directly to {@link FrameOutput#transform(int)} slot i.
     */
    List<DisplaySpec> displaySpecs();

    default int maxDisplaySlots() {
        return displaySpecs().size();
    }

    default int durationTicks() {
        return id().defaultDurationTicks();
    }

    default boolean isContinuous() {
        return id().isContinuous();
    }

    /**
     * Populates zero-GC display transforms, particle cues, and spatial audio cues for the given tick context.
     * Must never produce NaN or Infinity values.
     */
    void evaluateFrame(FrameContext ctx, FrameOutput out);
}
