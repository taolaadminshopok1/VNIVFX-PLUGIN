package com.vnivfx.engine;

/**
 * Reusable zero-GC packet particle emission slot inside a FrameOutput buffer.
 */
public final class ParticleCue {

    public enum Kind {
        DUST,
        END_ROD,
        SOUL_FIRE_FLAME,
        SCULK_SOUL,
        FLAME,
        SMALL_FLAME,
        SNOWFLAKE,
        REVERSE_PORTAL,
        PORTAL,
        ELECTRIC_SPARK,
        WITCH,
        CRIMSON_SPORE,
        WARPED_SPORE,
        WHITE_ASH,
        GLOW,
        FIREWORK,
        ENCHANT,
        CRIT,
        CLOUD,
        SONIC_BOOM
    }

    public Kind kind = Kind.END_ROD;
    public double offsetX;
    public double offsetY;
    public double offsetZ;
    public float spreadX;
    public float spreadY;
    public float spreadZ;
    public float speed;
    public int count;
    public int rgbHex = 0xFFFFFF;
    public float dustScale = 1.0f;

    public void set(
            Kind kind,
            double offsetX, double offsetY, double offsetZ,
            float spreadX, float spreadY, float spreadZ,
            float speed, int count,
            int rgbHex, float dustScale
    ) {
        this.kind = kind;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
        this.spreadX = spreadX;
        this.spreadY = spreadY;
        this.spreadZ = spreadZ;
        this.speed = speed;
        this.count = count;
        this.rgbHex = rgbHex & 0xFFFFFF;
        this.dustScale = dustScale;
    }

    public boolean isFinite() {
        return Double.isFinite(offsetX) && Double.isFinite(offsetY) && Double.isFinite(offsetZ)
                && Float.isFinite(spreadX) && Float.isFinite(spreadY) && Float.isFinite(spreadZ)
                && Float.isFinite(speed) && Float.isFinite(dustScale)
                && count >= 0;
    }
}
