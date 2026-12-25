package com.vnivfx.math;

/**
 * Reusable zero-GC mutable 3D float vector for display translations, scales, and velocity alignment.
 */
public final class Vec3f {

    public float x;
    public float y;
    public float z;

    public Vec3f() {
    }

    public Vec3f(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Vec3f set(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    public Vec3f set(Vec3f other) {
        this.x = other.x;
        this.y = other.y;
        this.z = other.z;
        return this;
    }

    public Vec3f add(float dx, float dy, float dz) {
        this.x += dx;
        this.y += dy;
        this.z += dz;
        return this;
    }

    public Vec3f scale(float factor) {
        this.x *= factor;
        this.y *= factor;
        this.z *= factor;
        return this;
    }

    public float lengthSquared() {
        return x * x + y * y + z * z;
    }

    public float length() {
        return (float) Math.sqrt(lengthSquared());
    }

    public Vec3f normalize() {
        float lenSq = lengthSquared();
        if (lenSq > 1.0e-12f && Float.isFinite(lenSq)) {
            float inv = 1.0f / (float) Math.sqrt(lenSq);
            this.x *= inv;
            this.y *= inv;
            this.z *= inv;
        } else {
            this.x = 0.0f;
            this.y = 1.0f;
            this.z = 0.0f;
        }
        return this;
    }

    public float dot(Vec3f other) {
        return x * other.x + y * other.y + z * other.z;
    }

    public Vec3f cross(Vec3f a, Vec3f b) {
        float cx = a.y * b.z - a.z * b.y;
        float cy = a.z * b.x - a.x * b.z;
        float cz = a.x * b.y - a.y * b.x;
        this.x = cx;
        this.y = cy;
        this.z = cz;
        return this;
    }

    public boolean isFinite() {
        return Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z);
    }

    public void sanitize(float fallback) {
        if (!Float.isFinite(x)) {
            x = fallback;
        }
        if (!Float.isFinite(y)) {
            y = fallback;
        }
        if (!Float.isFinite(z)) {
            z = fallback;
        }
    }

    public Vec3f copy() {
        return new Vec3f(x, y, z);
    }
}
