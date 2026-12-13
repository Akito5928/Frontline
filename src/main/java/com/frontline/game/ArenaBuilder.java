package com.frontline.game;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Builds the compact arena. Intended for a flat (Superflat) world: it only adds floor, walls and cover. */
public final class ArenaBuilder {
    private ArenaBuilder() {}

    public static void build(ServerLevel level, ArenaLayout l) {
        BlockState floor = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState wall = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState cover = Blocks.COBBLESTONE.defaultBlockState();
        BlockState pad = Blocks.GOLD_BLOCK.defaultBlockState();

        int minX = l.x0() - 6;
        int maxX = l.x0() + ArenaLayout.LENGTH + 6;
        int minZ = l.z0() - ArenaLayout.HALF_WIDTH - 3;
        int maxZ = l.z0() + ArenaLayout.HALF_WIDTH + 3;
        int fy = l.floorY();

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                boolean edge = x == minX || x == maxX || z == minZ || z == maxZ;
                set(level, x, fy, z, floor);
                if (edge) {
                    for (int h = 1; h <= 5; h++) {
                        set(level, x, fy + h, z, wall);
                    }
                }
            }
        }

        for (int i = 0; i < ArenaLayout.OBJECTIVE_COUNT; i++) {
            int ox = (int) l.objectiveX(i);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    set(level, ox + dx, fy, l.z0() + dz, pad);
                }
            }
            // cover around the objective and on the lanes towards the next one
            box(level, ox - 9, fy, l.z0() - 10, 1, 2, 6, cover);
            box(level, ox - 9, fy, l.z0() + 5, 1, 2, 6, cover);
            box(level, ox + 8, fy, l.z0() - 10, 1, 2, 6, cover);
            box(level, ox + 8, fy, l.z0() + 5, 1, 2, 6, cover);
            box(level, ox + 15, fy, l.z0() - 4, 2, 2, 2, cover);
            box(level, ox + 15, fy, l.z0() + 3, 2, 2, 2, cover);
            box(level, ox - 4, fy, l.z0() - 14, 5, 1, 1, cover);
            box(level, ox - 4, fy, l.z0() + 14, 5, 1, 1, cover);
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
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }
}
