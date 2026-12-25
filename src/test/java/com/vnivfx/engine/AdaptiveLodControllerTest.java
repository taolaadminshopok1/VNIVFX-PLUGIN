package com.vnivfx.engine;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdaptiveLodControllerTest {

    @Test
    void stepsDownAbove42MsAndPausesAmbientAurasAbove48Ms() {
        AtomicReference<Double> mspt = new AtomicReference<>(18.5);
        AdaptiveLodController controller = new AdaptiveLodController(mspt::get, 42.0, 48.0);

        // Healthy server -> FULL
        assertEquals(AdaptiveLodController.LodTier.FULL, controller.sample());
        assertEquals(1.0f, controller.currentTier().displayDensity());
        assertEquals(1.0f, controller.currentTier().particleDensity());
        assertFalse(controller.currentTier().pauseAmbientAuras());
        assertEquals(16, controller.allowedSlots(16));

        // Slightly elevated (43.5ms) -> REDUCED
        mspt.set(43.5);
        assertEquals(AdaptiveLodController.LodTier.REDUCED, controller.sample());
        assertTrue(controller.currentTier().displayDensity() < 1.0f);
        assertTrue(controller.currentTier().particleDensity() < 1.0f);
        assertFalse(controller.currentTier().pauseAmbientAuras());
        assertTrue(controller.allowedSlots(16) < 16);

        // Heavy load (46.5ms) -> LOW
        mspt.set(46.5);
        assertEquals(AdaptiveLodController.LodTier.LOW, controller.sample());
        assertTrue(controller.currentTier().displayDensity() < AdaptiveLodController.LodTier.REDUCED.displayDensity());
        assertFalse(controller.currentTier().pauseAmbientAuras());

        // Critical (> 48ms) -> CRITICAL & pauses non-essential ambient auras
        mspt.set(51.2);
        assertEquals(AdaptiveLodController.LodTier.CRITICAL, controller.sample());
        assertTrue(controller.currentTier().pauseAmbientAuras());
        assertTrue(controller.allowedSlots(16) >= 1 && controller.allowedSlots(16) <= 6);

        // Recovery back below 42ms -> FULL
        mspt.set(28.0);
        assertEquals(AdaptiveLodController.LodTier.FULL, controller.sample());
        assertFalse(controller.currentTier().pauseAmbientAuras());
    }
}
