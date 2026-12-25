package com.vnivfx.packet;

import com.vnivfx.math.DisplayTransform;

import java.util.Objects;

/**
 * Immutable specification describing a single virtual packet Display Entity primitive.
 */
public final class DisplaySpec {

    public static final byte ITEM_DISPLAY_FIXED = 8;
    public static final byte ITEM_DISPLAY_GROUND = 7;
    public static final byte ITEM_DISPLAY_HEAD = 5;

    private final DisplayKind kind;
    private final String materialKey;
    private final String textContent;
    private final byte itemDisplayContext;
    private final byte billboard;
    private final int transformationDuration;
    private final int posRotDuration;
    private final int brightnessOverride;
    private final float viewRange;
    private final float shadowRadius;
    private final int glowColorOverride;
    private final boolean glowing;
    private final int textBackgroundArgb;
    private final byte textOpacity;
    private final byte textStyleFlags;

    private DisplaySpec(Builder b) {
        this.kind = Objects.requireNonNull(b.kind, "kind");
        this.materialKey = b.materialKey;
        this.textContent = b.textContent;
        this.itemDisplayContext = b.itemDisplayContext;
        this.billboard = b.billboard;
        this.transformationDuration = b.transformationDuration;
        this.posRotDuration = b.posRotDuration;
        this.brightnessOverride = b.brightnessOverride;
        this.viewRange = b.viewRange;
        this.shadowRadius = b.shadowRadius;
        this.glowColorOverride = b.glowColorOverride;
        this.glowing = b.glowing;
        this.textBackgroundArgb = b.textBackgroundArgb;
        this.textOpacity = b.textOpacity;
        this.textStyleFlags = b.textStyleFlags;
    }

    public static Builder block(String blockKey) {
        return new Builder(DisplayKind.BLOCK_DISPLAY).materialKey(blockKey);
    }

    public static Builder item(String itemKey) {
        return new Builder(DisplayKind.ITEM_DISPLAY).materialKey(itemKey);
    }

    public static Builder text(String textContent) {
        return new Builder(DisplayKind.TEXT_DISPLAY).textContent(textContent);
    }

    public DisplayKind kind() {
        return kind;
    }

    public String materialKey() {
        return materialKey;
    }

    public String textContent() {
        return textContent;
    }

    public byte itemDisplayContext() {
        return itemDisplayContext;
    }

    public byte billboard() {
        return billboard;
    }

    public int transformationDuration() {
        return transformationDuration;
    }

    public int posRotDuration() {
        return posRotDuration;
    }

    public int brightnessOverride() {
        return brightnessOverride;
    }

    public float viewRange() {
        return viewRange;
    }

    public float shadowRadius() {
        return shadowRadius;
    }

    public int glowColorOverride() {
        return glowColorOverride;
    }

    public boolean glowing() {
        return glowing;
    }

    public int textBackgroundArgb() {
        return textBackgroundArgb;
    }

    public byte textOpacity() {
        return textOpacity;
    }

    public byte textStyleFlags() {
        return textStyleFlags;
    }

    public static final class Builder {
        private final DisplayKind kind;
        private String materialKey = "minecraft:glass";
        private String textContent = "";
        private byte itemDisplayContext = ITEM_DISPLAY_FIXED;
        private byte billboard = DisplayTransform.BILLBOARD_FIXED;
        private int transformationDuration = 3;
        private int posRotDuration = 3;
        private int brightnessOverride = (15 << 4) | (15 << 20);
        private float viewRange = 1.0f;
        private float shadowRadius = 0.0f;
        private int glowColorOverride = -1;
        private boolean glowing = false;
        private int textBackgroundArgb = 0x00000000;
        private byte textOpacity = (byte) -1;
        private byte textStyleFlags = 0x01;

        private Builder(DisplayKind kind) {
            this.kind = kind;
        }

        public Builder materialKey(String materialKey) {
            this.materialKey = materialKey;
            return this;
        }

        public Builder textContent(String textContent) {
            this.textContent = textContent;
            return this;
        }

        public Builder itemDisplayContext(byte context) {
            this.itemDisplayContext = context;
            return this;
        }

        public Builder billboard(byte billboard) {
            this.billboard = billboard;
            return this;
        }

        public Builder interpolation(int transformTicks, int posRotTicks) {
            this.transformationDuration = Math.max(0, transformTicks);
            this.posRotDuration = Math.max(0, posRotTicks);
            return this;
        }

        public Builder brightness(int blockLight, int skyLight) {
            this.brightnessOverride = ((blockLight & 0xF) << 4) | ((skyLight & 0xF) << 20);
            return this;
        }

        public Builder viewRange(float viewRange) {
            this.viewRange = viewRange;
            return this;
        }

        public Builder shadowRadius(float shadowRadius) {
            this.shadowRadius = shadowRadius;
            return this;
        }

        public Builder glow(int rgbHex) {
            this.glowing = true;
            this.glowColorOverride = rgbHex & 0xFFFFFF;
            return this;
        }

        public Builder textStyle(int backgroundArgb, byte opacity, byte styleFlags) {
            this.textBackgroundArgb = backgroundArgb;
            this.textOpacity = opacity;
            this.textStyleFlags = styleFlags;
            return this;
        }

        public DisplaySpec build() {
            return new DisplaySpec(this);
        }
    }
}
