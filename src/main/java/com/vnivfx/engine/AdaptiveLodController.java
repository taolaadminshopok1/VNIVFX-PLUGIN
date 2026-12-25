package com.vnivfx.engine;

import java.util.function.DoubleSupplier;

/**
 * Adaptive MSPT Level-of-Detail controller.
 * Automatically scales down display density and particle emission when server MSPT > 42ms,
 * and pauses non-essential ambient auras above 48ms to preserve smooth 20 TPS gameplay.
 */
public final class AdaptiveLodController {

    public enum LodTier {
        FULL(1.0f, 1.0f, false),
        REDUCED(0.70f, 0.60f, false),
        LOW(0.45f, 0.35f, false),
        CRITICAL(0.25f, 0.15f, true);

        private final float displayDensity;
        private final float particleDensity;
        private final boolean pauseAmbientAuras;

        LodTier(float displayDensity, float particleDensity, boolean pauseAmbientAuras) {
            this.displayDensity = displayDensity;
            this.particleDensity = particleDensity;
            this.pauseAmbientAuras = pauseAmbientAuras;
        }

        public float displayDensity() {
            return displayDensity;
        }

        public float particleDensity() {
            return particleDensity;
        }

        public boolean pauseAmbientAuras() {
            return pauseAmbientAuras;
        }

        public int percentage() {
            return Math.round(displayDensity * 100.0f);
        }
    }

    public static final double DEFAULT_STEP_DOWN_MSPT = 42.0;
    public static final double DEFAULT_PAUSE_AURA_MSPT = 48.0;

    private final DoubleSupplier msptSupplier;
    private volatile double stepDownMspt;
    private volatile double pauseAuraMspt;
    private volatile double lastMeasuredMspt;
    private volatile LodTier currentTier = LodTier.FULL;

    public AdaptiveLodController(DoubleSupplier msptSupplier) {
        this(msptSupplier, DEFAULT_STEP_DOWN_MSPT, DEFAULT_PAUSE_AURA_MSPT);
    }

    public AdaptiveLodController(DoubleSupplier msptSupplier, double stepDownMspt, double pauseAuraMspt) {
        this.msptSupplier = msptSupplier;
        configure(stepDownMspt, pauseAuraMspt);
    }

    public void configure(double stepDownMspt, double pauseAuraMspt) {
        double safeLow = Math.max(10.0, Double.isFinite(stepDownMspt) ? stepDownMspt : DEFAULT_STEP_DOWN_MSPT);
        double safeHigh = Math.max(safeLow + 2.0, Double.isFinite(pauseAuraMspt) ? pauseAuraMspt : DEFAULT_PAUSE_AURA_MSPT);
        this.stepDownMspt = safeLow;
        this.pauseAuraMspt = safeHigh;
    }

    /**
     * Samples the latest MSPT and computes the corresponding LOD tier.
     */
    public LodTier sample() {
        double raw = msptSupplier.getAsDouble();
        double mspt = Double.isFinite(raw) && raw >= 0.0 ? raw : 0.0;
        this.lastMeasuredMspt = mspt;
        this.currentTier = evaluateTier(mspt);
        return this.currentTier;
    }

    public LodTier evaluateTier(double mspt) {
        if (!Double.isFinite(mspt) || mspt <= stepDownMspt) {
            return LodTier.FULL;
        }
        if (mspt > pauseAuraMspt) {
            return LodTier.CRITICAL;
        }
        double midpoint = stepDownMspt + (pauseAuraMspt - stepDownMspt) * 0.5;
        if (mspt <= midpoint) {
            return LodTier.REDUCED;
        }
        return LodTier.LOW;
    }

    public LodTier currentTier() {
        return currentTier;
    }

    public double lastMeasuredMspt() {
        return lastMeasuredMspt;
    }

    public double stepDownMspt() {
        return stepDownMspt;
    }

    public double pauseAuraMspt() {
        return pauseAuraMspt;
    }

    /**
     * Computes how many display slots out of maxSlots should be rendered under current LOD.
     */
    public int allowedSlots(int maxSlots) {
        if (maxSlots <= 0) {
            return 0;
        }
        return Math.max(1, Math.round(maxSlots * currentTier.displayDensity()));
    }
}
