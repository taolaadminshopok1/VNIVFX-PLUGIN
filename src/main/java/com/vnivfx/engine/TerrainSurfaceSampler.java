package com.vnivfx.engine;

import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * Lightweight main-thread surface height sampler for terrain-snapped shockwaves and footprints.
 * Strictly guards loaded chunks and never touches Bukkit World/Block from async or Netty threads.
 */
public final class TerrainSurfaceSampler {

    private static final int DEFAULT_MAX_DROP = 6;
    private static final int DEFAULT_MAX_RISE = 3;

    /**
     * Samples the nearest solid supporting block surface Y around (x, y, z) on the main thread.
     * Falls back gracefully to the input Y when chunk is unloaded or open void.
     */
    public double sampleSurfaceY(World world, double x, double y, double z) {
        return sampleSurfaceY(world, x, y, z, DEFAULT_MAX_DROP, DEFAULT_MAX_RISE);
    }

    public double sampleSurfaceY(World world, double x, double y, double z, int maxDrop, int maxRise) {
        if (world == null || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            return Double.isFinite(y) ? y : 0.0;
        }
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int chunkX = bx >> 4;
        int chunkZ = bz >> 4;
        if (!world.isChunkLoaded(chunkX, chunkZ)) {
            return y;
        }

        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight() - 1;
        int startY = clampInt((int) Math.floor(y), minY, maxY);

        // If currently inside a solid block, scan slightly upward for open air above it.
        Block current = world.getBlockAt(bx, startY, bz);
        if (current.getType().isSolid()) {
            for (int dy = 1; dy <= maxRise; dy++) {
                int checkY = startY + dy;
                if (checkY > maxY) {
                    break;
                }
                if (!world.getBlockAt(bx, checkY, bz).getType().isSolid()) {
                    return checkY + 0.02;
                }
            }
            return y;
        }

        // Scan downward to snap cleanly onto ground surface.
        for (int dy = 1; dy <= maxDrop; dy++) {
            int checkY = startY - dy;
            if (checkY < minY) {
                break;
            }
            if (world.getBlockAt(bx, checkY, bz).getType().isSolid()) {
                return (checkY + 1.0) + 0.02;
            }
        }
        return y;
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
