package com.vnivfx.math;

/**
 * Analytical easing curves for 3D Display Entity choreography and interpolation.
 * All functions sanitize non-finite inputs and clamp progress t to [0, 1].
 */
public enum Easing {

    LINEAR {
        @Override
        protected float compute(float t) {
            return t;
        }
    },

    EASE_OUT_EXPO {
        @Override
        protected float compute(float t) {
            if (t >= 1.0f) {
                return 1.0f;
            }
            if (t <= 0.0f) {
                return 0.0f;
            }
            return 1.0f - (float) Math.pow(2.0, -10.0 * t);
        }
    },

    EASE_OUT_BACK {
        private static final float C1 = 1.70158f;
        private static final float C3 = C1 + 1.0f;

        @Override
        protected float compute(float t) {
            if (t <= 0.0f) {
                return 0.0f;
            }
            if (t >= 1.0f) {
                return 1.0f;
            }
            float u = t - 1.0f;
            return 1.0f + C3 * u * u * u + C1 * u * u;
        }
    },

    EASE_IN_OUT_CUBIC {
        @Override
        protected float compute(float t) {
            if (t < 0.5f) {
                return 4.0f * t * t * t;
            }
            float f = -2.0f * t + 2.0f;
            return 1.0f - (f * f * f) * 0.5f;
        }
    },

    ELASTIC {
        private static final float C4 = (float) ((2.0 * Math.PI) / 3.0);

        @Override
        protected float compute(float t) {
            if (t <= 0.0f) {
                return 0.0f;
            }
            if (t >= 1.0f) {
                return 1.0f;
            }
            return (float) (Math.pow(2.0, -10.0 * t) * Math.sin((t * 10.0 - 0.75) * C4) + 1.0);
        }
    },

    EASE_OUT_CUBIC {
        @Override
        protected float compute(float t) {
            float u = 1.0f - t;
            return 1.0f - u * u * u;
        }
    },

    EASE_IN_CUBIC {
        @Override
        protected float compute(float t) {
            return t * t * t;
        }
    },

    EASE_IN_OUT_QUAD {
        @Override
        protected float compute(float t) {
            if (t < 0.5f) {
                return 2.0f * t * t;
            }
            float u = -2.0f * t + 2.0f;
            return 1.0f - (u * u) * 0.5f;
        }
    };

    protected abstract float compute(float t);

    /**
     * Evaluates this easing function for progress t clamped to [0, 1].
     */
    public float apply(float t) {
        float clamped = TrigLut.clamp01(t);
        float out = compute(clamped);
        return Float.isFinite(out) ? out : 0.0f;
    }

    /**
     * Evaluates easing between a start and end value.
     */
    public float lerp(float start, float end, float t) {
        return start + (end - start) * apply(t);
    }
}
