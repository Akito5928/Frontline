package com.frontline.game;

import com.frontline.map.ObjectiveDef;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;

/**
 * Builds the arena described by the map: floor, perimeter wall, a small building around every objective
 * and scattered cover. Intended for a flat (Superflat) world; it only adds blocks.
 */
public final class ArenaBuilder {
    private static final BlockState FLOOR = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState WALL = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState PAD = Blocks.GOLD_BLOCK.defaultBlockState();
    private static final BlockState[] COVER = {
            Blocks.COBBLESTONE.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(),
            Blocks.IRON_BLOCK.defaultBlockState(), Blocks.DEEPSLATE_BRICKS.defaultBlockState()};

    private ArenaBuilder() {}

    public static void build(ServerLevel level, ArenaLayout l) {
        int fy = l.floorY();
        int minX = l.x0() + (int) l.map().minX() - 2;
        int maxX = l.x0() + (int) l.map().maxX() + 2;
        int minZ = l.z0() + (int) l.map().minZ() - 2;
        int maxZ = l.z0() + (int) l.map().maxZ() + 2;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                set(level, x, fy, z, FLOOR);
                if (x == minX || x == maxX || z == minZ || z == maxZ) {
                    for (int h = 1; h <= 6; h++) {
                        set(level, x, fy + h, z, WALL);
                    }
                }
            }
        }

        List<ObjectiveDef> objectives = l.map().objectives();
        for (ObjectiveDef o : objectives) {
            int ox = l.x0() + (int) o.x();
            int oz = l.z0() + (int) o.z();
            building(level, ox, fy, oz);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    set(level, ox + dx, fy, oz + dz, PAD);
                }
            }
        }

        // Scattered cover, deterministic per map. Keeps clear of objective buildings and the centre spawn lanes.
        Random rnd = new Random(l.map().id().hashCode());
        int placed = 0;
        int attempts = 0;
        while (placed < 70 && attempts++ < 1000) {
            int rx = (int) (l.map().minX() + 16 + rnd.nextInt((int) (l.map().maxX() - l.map().minX() - 32)));
            int rz = (int) (l.map().minZ() + 6 + rnd.nextInt((int) (l.map().maxZ() - l.map().minZ() - 12)));
            boolean tooClose = false;
            for (ObjectiveDef o : objectives) {
                if (Math.abs(rx - o.x()) < 14 && Math.abs(rz - o.z()) < 14) {
                    tooClose = true;
                }
            }
            if (tooClose) {
                continue;
            }
            int sx = 1 + rnd.nextInt(3);
            int sz = 1 + rnd.nextInt(4);
            int sy = 1 + rnd.nextInt(2);
            box(level, l.x0() + rx, fy, l.z0() + rz, sx, sy, sz, COVER[rnd.nextInt(COVER.length)]);
            placed++;
        }
    }

    /** Hollow 11x11 building, 4 high, no roof, with a 3-wide door in the middle of every side. */
    private static void building(ServerLevel level, int cx, int fy, int cz) {
        int half = 5;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                boolean edge = Math.abs(dx) == half || Math.abs(dz) == half;
                if (!edge) {
                    continue;
                }
                boolean door = (Math.abs(dx) <= 1 && Math.abs(dz) == half) || (Math.abs(dz) <= 1 && Math.abs(dx) == half);
                for (int h = 1; h <= 4; h++) {
                    if (door && h <= 3) {
                        continue;
                    }
                    set(level, cx + dx, fy + h, cz + dz, WALL);
                }
            }
        }
    }

    private static void box(ServerLevel level, int x, int fy, int z, int sx, int sy, int sz, BlockState state) {
        for (int dx = 0; dx < sx; dx++) {
            for (int dy = 1; dy <= sy; dy++) {
                for (int dz = 0; dz < sz; dz++) {
                    set(level, x + dx, fy + dy, z + dz, state);
                }
            }
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_CLIENTS);
    }
}
