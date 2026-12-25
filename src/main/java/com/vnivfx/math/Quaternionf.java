package com.vnivfx.math;

/**
 * Reusable zero-GC Quaternion with Rodrigues axis-angle rotation, Euler YXZ conversion,
 * vector rotation, slerp, and direction alignment.
 */
public final class Quaternionf {

    public float x;
    public float y;
    public float z;
    public float w;

    public Quaternionf() {
        this.w = 1.0f;
    }

    public Quaternionf(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    public Quaternionf identity() {
        this.x = 0.0f;
        this.y = 0.0f;
        this.z = 0.0f;
        this.w = 1.0f;
        return this;
    }

    public Quaternionf set(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
        return this;
    }

    public Quaternionf set(Quaternionf other) {
        this.x = other.x;
        this.y = other.y;
        this.z = other.z;
        this.w = other.w;
        return this;
    }

    /**
     * Sets this quaternion from an axis (normalized internally) and angle in radians.
     */
    public Quaternionf setFromAxisAngleRad(float ax, float ay, float az, float angleRad) {
        if (!Float.isFinite(ax) || !Float.isFinite(ay) || !Float.isFinite(az) || !Float.isFinite(angleRad)) {
            return identity();
        }
        float lenSq = ax * ax + ay * ay + az * az;
        if (lenSq <= 1.0e-12f) {
            return identity();
        }
        float invLen = 1.0f / (float) Math.sqrt(lenSq);
        float halfDeg = (angleRad * 0.5f) * TrigLut.RAD_TO_DEG;
        float s = TrigLut.sinDeg(halfDeg);
        float c = TrigLut.cosDeg(halfDeg);
        this.x = ax * invLen * s;
        this.y = ay * invLen * s;
        this.z = az * invLen * s;
        this.w = c;
        return normalize();
    }

    /**
     * Sets this quaternion from an axis and angle in degrees.
     */
    public Quaternionf setFromAxisAngleDeg(float ax, float ay, float az, float angleDeg) {
        return setFromAxisAngleRad(ax, ay, az, angleDeg * TrigLut.DEG_TO_RAD);
    }

    /**
     * Sets this quaternion from intrinsic Y (yaw) -> X (pitch) -> Z (roll) Euler angles in radians.
     */
    public Quaternionf setFromEulerYXZRad(float yawRad, float pitchRad, float rollRad) {
        if (!Float.isFinite(yawRad) || !Float.isFinite(pitchRad) || !Float.isFinite(rollRad)) {
            return identity();
        }
        float hy = (yawRad * 0.5f) * TrigLut.RAD_TO_DEG;
        float hp = (pitchRad * 0.5f) * TrigLut.RAD_TO_DEG;
        float hr = (rollRad * 0.5f) * TrigLut.RAD_TO_DEG;

        float sy = TrigLut.sinDeg(hy);
        float cy = TrigLut.cosDeg(hy);
        float sp = TrigLut.sinDeg(hp);
        float cp = TrigLut.cosDeg(hp);
        float sr = TrigLut.sinDeg(hr);
        float cr = TrigLut.cosDeg(hr);

        this.x = cy * sp * cr + sy * cp * sr;
        this.y = sy * cp * cr - cy * sp * sr;
        this.z = cy * cp * sr - sy * sp * cr;
        this.w = cy * cp * cr + sy * sp * sr;
        return normalize();
    }

    /**
     * Sets this quaternion from intrinsic Y (yaw) -> X (pitch) -> Z (roll) Euler angles in degrees.
     */
    public Quaternionf setFromEulerYXZDeg(float yawDeg, float pitchDeg, float rollDeg) {
        return setFromEulerYXZRad(
                yawDeg * TrigLut.DEG_TO_RAD,
                pitchDeg * TrigLut.DEG_TO_RAD,
                rollDeg * TrigLut.DEG_TO_RAD
        );
    }

    /**
     * Aligns local +Z axis to the given direction vector (useful for velocity-aligned trails/spears).
     */
    public Quaternionf setFromDirection(float dx, float dy, float dz) {
        if (!Float.isFinite(dx) || !Float.isFinite(dy) || !Float.isFinite(dz)) {
            return identity();
        }
        float lenSq = dx * dx + dy * dy + dz * dz;
        if (lenSq <= 1.0e-10f) {
            return identity();
        }
        float inv = 1.0f / (float) Math.sqrt(lenSq);
        float nx = dx * inv;
        float ny = dy * inv;
        float nz = dz * inv;

        // Shortest-arc rotation from (0, 0, 1) to (nx, ny, nz)
        float dot = nz;
        if (dot < -0.9999f) {
            return set(0.0f, 1.0f, 0.0f, 0.0f);
        }
        if (dot > 0.9999f) {
            return identity();
        }
        // cross((0,0,1), (nx,ny,nz)) = (-ny, nx, 0)
        this.x = -ny;
        this.y = nx;
        this.z = 0.0f;
        this.w = 1.0f + dot;
        return normalize();
    }

    /**
     * Multiplies this = this * right (Hamilton product) with zero allocations.
     */
    public Quaternionf mul(Quaternionf right) {
        float nx = w * right.x + x * right.w + y * right.z - z * right.y;
        float ny = w * right.y - x * right.z + y * right.w + z * right.x;
        float nz = w * right.z + x * right.y - y * right.x + z * right.w;
        float nw = w * right.w - x * right.x - y * right.y - z * right.z;
        this.x = nx;
        this.y = ny;
        this.z = nz;
        this.w = nw;
        return normalize();
    }

    /**
     * Rotates input vector v by this quaternion and writes into out (supports aliasing v == out).
     */
    public Vec3f rotateVector(Vec3f v, Vec3f out) {
        // v' = v + 2 * q.xyz x (q.xyz x v + q.w * v)
        float tx = 2.0f * (y * v.z - z * v.y);
        float ty = 2.0f * (z * v.x - x * v.z);
        float tz = 2.0f * (x * v.y - y * v.x);

        float ox = v.x + w * tx + (y * tz - z * ty);
        float oy = v.y + w * ty + (z * tx - x * tz);
        float oz = v.z + w * tz + (x * ty - y * tx);
        return out.set(ox, oy, oz);
    }

    /**
     * Direct Rodrigues rotation formula for rotating vector v around axis k by angleRad without allocating.
     * v_rot = v*cos(a) + (k x v)*sin(a) + k*(k . v)*(1 - cos(a))
     */
    public static Vec3f rotateRodrigues(
            float vx, float vy, float vz,
            float kx, float ky, float kz,
            float angleRad,
            Vec3f out
    ) {
        float kLenSq = kx * kx + ky * ky + kz * kz;
        if (kLenSq <= 1.0e-12f || !Float.isFinite(angleRad)) {
            return out.set(vx, vy, vz);
        }
        float inv = 1.0f / (float) Math.sqrt(kLenSq);
        float ax = kx * inv;
        float ay = ky * inv;
        float az = kz * inv;

        float cos = TrigLut.cosRad(angleRad);
        float sin = TrigLut.sinRad(angleRad);
        float oneMinusCos = 1.0f - cos;

        float dot = ax * vx + ay * vy + az * vz;
        float cx = ay * vz - az * vy;
        float cy = az * vx - ax * vz;
        float cz = ax * vy - ay * vx;

        return out.set(
                vx * cos + cx * sin + ax * dot * oneMinusCos,
                vy * cos + cy * sin + ay * dot * oneMinusCos,
                vz * cos + cz * sin + az * dot * oneMinusCos
        );
    }

    /**
     * Spherical linear interpolation from a to b at t in [0, 1], stored in this quaternion.
     */
    public Quaternionf setSlerp(Quaternionf a, Quaternionf b, float t) {
        float clamped = TrigLut.clamp01(t);
        float bx = b.x;
        float by = b.y;
        float bz = b.z;
        float bw = b.w;

        float dot = a.x * bx + a.y * by + a.z * bz + a.w * bw;
        if (dot < 0.0f) {
            dot = -dot;
            bx = -bx;
            by = -by;
            bz = -bz;
            bw = -bw;
        }
        if (dot > 0.9995f) {
            this.x = a.x + (bx - a.x) * clamped;
            this.y = a.y + (by - a.y) * clamped;
            this.z = a.z + (bz - a.z) * clamped;
            this.w = a.w + (bw - a.w) * clamped;
            return normalize();
        }
        double theta0 = Math.acos(Math.min(1.0, Math.max(-1.0, dot)));
        double theta = theta0 * clamped;
        double sinTheta = Math.sin(theta);
        double sinTheta0 = Math.sin(theta0);
        float s0 = (float) (Math.cos(theta) - dot * sinTheta / sinTheta0);
        float s1 = (float) (sinTheta / sinTheta0);

        this.x = a.x * s0 + bx * s1;
        this.y = a.y * s0 + by * s1;
        this.z = a.z * s0 + bz * s1;
        this.w = a.w * s0 + bw * s1;
        return normalize();
    }

    public Quaternionf normalize() {
        float lenSq = x * x + y * y + z * z + w * w;
        if (lenSq > 1.0e-12f && Float.isFinite(lenSq)) {
            float inv = 1.0f / (float) Math.sqrt(lenSq);
            x *= inv;
            y *= inv;
            z *= inv;
            w *= inv;
        } else {
            identity();
        }
        return this;
    }

    public boolean isFinite() {
        return Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z) && Float.isFinite(w);
    }

    public void sanitize() {
        if (!isFinite()) {
            identity();
        } else {
            normalize();
        }
    }

    public Quaternionf copy() {
        return new Quaternionf(x, y, z, w);
    }
}
