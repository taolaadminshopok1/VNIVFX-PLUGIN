package com.vnivfx.math;

/**
 * Precomputed 360-step trigonometric lookup table with zero heap allocation on hot paths.
 * Supports both direct integer-degree indexing and smooth linear interpolation between adjacent table steps.
 */
public final class TrigLut {

    public static final int STEPS = 360;
    public static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    public static final float RAD_TO_DEG = (float) (180.0 / Math.PI);
    public static final float TWO_PI = (float) (Math.PI * 2.0);

    private static final float[] SIN = new float[STEPS + 1];
    private static final float[] COS = new float[STEPS + 1];

    static {
        for (int i = 0; i <= STEPS; i++) {
            double rad = Math.toRadians(i);
            SIN[i] = (float) Math.sin(rad);
            COS[i] = (float) Math.cos(rad);
        }
        SIN[0] = 0.0f;
        COS[0] = 1.0f;
        SIN[90] = 1.0f;
        COS[90] = 0.0f;
        SIN[180] = 0.0f;
        COS[180] = -1.0f;
        SIN[270] = -1.0f;
        COS[270] = 0.0f;
        SIN[360] = 0.0f;
        COS[360] = 1.0f;
    }

    private TrigLut() {
    }

    /**
     * Exact table lookup for an integer degree value (wraps arbitrarily positive or negative).
     */
    public static float sinStep(int degrees) {
        int idx = degrees % STEPS;
        if (idx < 0) {
            idx += STEPS;
        }
        return SIN[idx];
    }

    /**
     * Exact table lookup for an integer degree value (wraps arbitrarily positive or negative).
     */
    public static float cosStep(int degrees) {
        int idx = degrees % STEPS;
        if (idx < 0) {
            idx += STEPS;
        }
        return COS[idx];
    }

    /**
     * Smoothly interpolated sine for any angle in degrees using the 360-step LUT.
     */
    public static float sinDeg(float degrees) {
        if (!Float.isFinite(degrees)) {
            return 0.0f;
        }
        float wrapped = degrees % 360.0f;
        if (wrapped < 0.0f) {
            wrapped += 360.0f;
        }
        int base = (int) wrapped;
        float frac = wrapped - base;
        float a = SIN[base];
        return a + (SIN[base + 1] - a) * frac;
    }

    /**
     * Smoothly interpolated cosine for any angle in degrees using the 360-step LUT.
     */
    public static float cosDeg(float degrees) {
        if (!Float.isFinite(degrees)) {
            return 1.0f;
        }
        float wrapped = degrees % 360.0f;
        if (wrapped < 0.0f) {
            wrapped += 360.0f;
        }
        int base = (int) wrapped;
        float frac = wrapped - base;
        float a = COS[base];
        return a + (COS[base + 1] - a) * frac;
    }

    /**
     * Smoothly interpolated sine for any angle in radians using the 360-step LUT.
     */
    public static float sinRad(float radians) {
        return sinDeg(radians * RAD_TO_DEG);
    }

    /**
     * Smoothly interpolated cosine for any angle in radians using the 360-step LUT.
     */
    public static float cosRad(float radians) {
        return cosDeg(radians * RAD_TO_DEG);
    }

    public static float clamp01(float value) {
        if (!Float.isFinite(value) || value <= 0.0f) {
            return 0.0f;
        }
        return Math.min(value, 1.0f);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
