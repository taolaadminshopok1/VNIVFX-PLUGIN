package com.vnivfx.math;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MathAndEasingTest {

    @Test
    void trigLutMatchesMathSinCosWithinPrecision() {
        for (int deg = -720; deg <= 720; deg += 7) {
            double rad = Math.toRadians(deg);
            assertEquals(Math.sin(rad), TrigLut.sinDeg(deg), 1.0e-3, "sinDeg(" + deg + ")");
            assertEquals(Math.cos(rad), TrigLut.cosDeg(deg), 1.0e-3, "cosDeg(" + deg + ")");
            assertEquals(Math.sin(rad), TrigLut.sinStep(deg), 1.0e-5, "sinStep(" + deg + ")");
            assertEquals(Math.cos(rad), TrigLut.cosStep(deg), 1.0e-5, "cosStep(" + deg + ")");
        }
        // Fractional degree interpolation
        assertEquals(Math.sin(Math.toRadians(37.5)), TrigLut.sinDeg(37.5f), 2.0e-3);
        assertEquals(Math.cos(Math.toRadians(142.25)), TrigLut.cosDeg(142.25f), 2.0e-3);
        // Non-finite guards
        assertEquals(0.0f, TrigLut.sinDeg(Float.NaN));
        assertEquals(1.0f, TrigLut.cosDeg(Float.POSITIVE_INFINITY));
    }

    @Test
    void quaternionAndRodriguesRotationsAgree() {
        Vec3f v = new Vec3f(1.0f, 0.25f, -0.5f);
        Vec3f outQuat = new Vec3f();
        Vec3f outRodrigues = new Vec3f();

        Quaternionf q = new Quaternionf().setFromAxisAngleDeg(0.3f, 1.0f, -0.4f, 117.5f);
        q.rotateVector(v, outQuat);
        Quaternionf.rotateRodrigues(v.x, v.y, v.z, 0.3f, 1.0f, -0.4f, 117.5f * TrigLut.DEG_TO_RAD, outRodrigues);

        assertEquals(outRodrigues.x, outQuat.x, 2.0e-3f);
        assertEquals(outRodrigues.y, outQuat.y, 2.0e-3f);
        assertEquals(outRodrigues.z, outQuat.z, 2.0e-3f);
        assertEquals(v.length(), outQuat.length(), 2.0e-3f);
    }

    @Test
    void quaternionDirectionAlignmentMapsPlusZToTarget() {
        Vec3f target = new Vec3f(2.0f, 1.0f, -3.0f).normalize();
        Quaternionf align = new Quaternionf().setFromDirection(target.x, target.y, target.z);
        Vec3f rotated = align.rotateVector(new Vec3f(0.0f, 0.0f, 1.0f), new Vec3f());

        assertEquals(target.x, rotated.x, 1.0e-3f);
        assertEquals(target.y, rotated.y, 1.0e-3f);
        assertEquals(target.z, rotated.z, 1.0e-3f);

        // Antiparallel edge case (-Z)
        Quaternionf opposite = new Quaternionf().setFromDirection(0.0f, 0.0f, -1.0f);
        Vec3f flipped = opposite.rotateVector(new Vec3f(0.0f, 0.0f, 1.0f), new Vec3f());
        assertEquals(0.0f, flipped.x, 1.0e-3f);
        assertEquals(0.0f, flipped.y, 1.0e-3f);
        assertEquals(-1.0f, flipped.z, 1.0e-3f);
    }

    @Test
    void quaternionSlerpAndCompositionStayUnitLength() {
        Quaternionf a = new Quaternionf().setFromEulerYXZDeg(20.0f, 10.0f, -15.0f);
        Quaternionf b = new Quaternionf().setFromEulerYXZDeg(195.0f, -30.0f, 40.0f);
        Quaternionf mid = new Quaternionf().setSlerp(a, b, 0.5f);

        assertTrue(mid.isFinite());
        float len = (float) Math.sqrt(mid.x * mid.x + mid.y * mid.y + mid.z * mid.z + mid.w * mid.w);
        assertEquals(1.0f, len, 1.0e-4f);

        Quaternionf prod = a.copy().mul(b);
        assertTrue(prod.isFinite());
    }

    @Test
    void allEasingCurvesRespectEndpointsAndFiniteOutput() {
        for (Easing easing : Easing.values()) {
            assertEquals(0.0f, easing.apply(0.0f), 1.0e-4f, easing + " at t=0");
            assertEquals(1.0f, easing.apply(1.0f), 1.0e-4f, easing + " at t=1");
            assertEquals(0.0f, easing.apply(-5.0f), 1.0e-4f, easing + " below 0");
            assertEquals(1.0f, easing.apply(5.0f), 1.0e-4f, easing + " above 1");
            assertTrue(Float.isFinite(easing.apply(Float.NaN)), easing + " NaN guard");
            for (int i = 0; i <= 100; i++) {
                float val = easing.apply(i / 100.0f);
                assertTrue(Float.isFinite(val), easing + " finite at i=" + i);
            }
        }
        // EASE_OUT_BACK and ELASTIC intentionally overshoot 1.0 mid-curve
        assertTrue(Easing.EASE_OUT_BACK.apply(0.75f) > 1.0f);
        assertTrue(Easing.ELASTIC.apply(0.15f) > 1.0f);
        assertTrue(Easing.ELASTIC.apply(0.30f) < 1.0f);
        assertTrue(Easing.EASE_OUT_EXPO.apply(0.3f) > 0.85f);
    }

    @Test
    void displayTransformSanitizesNonFiniteInputs() {
        DisplayTransform t = new DisplayTransform();
        t.translation.set(Float.NaN, Float.POSITIVE_INFINITY, 1.0f);
        t.leftRotation.set(Float.NaN, 0.0f, 0.0f, 0.0f);
        t.scale.set(Float.NEGATIVE_INFINITY, 1.0f, 1.0f);
        assertFalse(t.isFinite());

        t.sanitize();
        assertTrue(t.isFinite());
        assertEquals(0.0f, t.translation.x);
        assertEquals(0.0f, t.translation.y);
        assertEquals(1.0f, t.leftRotation.w);
    }
}
