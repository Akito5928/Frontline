package com.frontline.game;

import com.frontline.map.MapDefinition;
import com.frontline.map.ObjectiveDef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;

/**
 * Builds the urban/industrial arena described by the map: roads, three kinds of fortified buildings around the
 * objectives (bunker, warehouse, two-story tower), container yards, barriers, lamp posts and a perimeter wall.
 * Everything is deterministic per map. Intended for a flat (Superflat) world; it only adds blocks.
 */
public final class ArenaBuilder {
    private static final BlockState FLOOR = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState ROAD = Blocks.BLACKSTONE.defaultBlockState();
    private static final BlockState ROAD_LINE = Blocks.YELLOW_CONCRETE.defaultBlockState();
    private static final BlockState WALL = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState PAD = Blocks.GOLD_BLOCK.defaultBlockState();
    private static final BlockState PAD_CAPTURED = Blocks.ORANGE_CONCRETE.defaultBlockState();
    private static final BlockState LANTERN = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState BARRIER = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState SHELF = Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState[] CONTAINERS = {
            Blocks.RED_TERRACOTTA.defaultBlockState(), Blocks.BLUE_TERRACOTTA.defaultBlockState(),
            Blocks.GREEN_TERRACOTTA.defaultBlockState(), Blocks.ORANGE_TERRACOTTA.defaultBlockState(),
            Blocks.GRAY_TERRACOTTA.defaultBlockState()};

    private ArenaBuilder() {}

    public static void build(ServerLevel level, ArenaLayout l) {
        MapDefinition map = l.map();
        int fy = l.floorY();
        int minX = l.x0() + (int) map.minX() - 2;
        int maxX = l.x0() + (int) map.maxX() + 2;
        int minZ = l.z0() + (int) map.minZ() - 2;
        int maxZ = l.z0() + (int) map.maxZ() + 2;

        // ground and perimeter wall
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                set(level, x, fy, z, FLOOR);
                if (x == minX || x == maxX || z == minZ || z == maxZ) {
                    for (int h = 1; h <= 7; h++) {
                        set(level, x, fy + h, z, WALL);
                    }
                }
            }
        }

        // main road along the attack direction, cross streets at every sector
        for (int x = minX + 2; x <= maxX - 2; x++) {
            for (int dz = -3; dz <= 3; dz++) {
                set(level, x, fy, l.z0() + dz, ROAD);
            }
            if (Math.floorMod(x, 8) < 4) {
                set(level, x, fy, l.z0(), ROAD_LINE);
            }
        }
        for (int s = 0; s < map.sectorCount(); s++) {
            int cx = (int) Math.round(l.sectorCenterX(s) - 0.5D);
            for (int z = minZ + 2; z <= maxZ - 2; z++) {
                for (int dx = -2; dx <= 2; dx++) {
                    set(level, cx + dx, fy, z, ROAD);
                }
                if (Math.floorMod(z, 8) < 4) {
                    set(level, cx, fy, z, ROAD_LINE);
                }
            }
        }

        // objective buildings and pads
        List<ObjectiveDef> objectives = map.objectives();
        for (int i = 0; i < objectives.size(); i++) {
            ObjectiveDef o = objectives.get(i);
            int ox = l.x0() + (int) o.x();
            int oz = l.z0() + (int) o.z();
            boolean hq = o.sector() == map.sectorCount() - 1;
            int style = hq ? 2 : i % 3;
            switch (style) {
                case 0 -> bunker(level, ox, fy, oz);
                case 1 -> warehouse(level, ox, fy, oz);
                default -> tower(level, ox, fy, oz);
            }
            paintPad(level, l, o, false);
        }

        scatter(level, l, objectives);

        // lamp posts along the main road
        for (int x = minX + 12; x <= maxX - 12; x += 24) {
            for (int side = -1; side <= 1; side += 2) {
                int z = l.z0() + side * 5;
                for (int h = 1; h <= 5; h++) {
                    set(level, x, fy + h, z, Blocks.IRON_BARS.defaultBlockState());
                }
                set(level, x, fy + 6, z, LANTERN);
            }
        }
    }

    /** Pads are gold while contested and turn orange once the attackers hold them. */
    public static void paintPad(ServerLevel level, ArenaLayout l, ObjectiveDef o, boolean captured) {
        int ox = l.x0() + (int) o.x();
        int oz = l.z0() + (int) o.z();
        int fy = l.floorY();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                set(level, ox + dx, fy, oz + dz, captured ? PAD_CAPTURED : PAD);
            }
        }
    }

    // ------------------------------------------------------------------ cover

    private static boolean inSpawnZone(ArenaLayout l, double relX) {
        MapDefinition map = l.map();
        if (Math.abs(relX - map.attackerSpawnX()) < 9.0D) {
            return true;
        }
        for (int s = 0; s < map.sectorCount(); s++) {
            double sc = l.sectorCenterX(s) - l.x0() - 0.5D;
            if ((relX >= sc - 17 && relX <= sc - 7) || (relX >= sc + 23 && relX <= sc + 33)) {
                return true;
            }
        }
        return false;
    }

    private static void scatter(ServerLevel level, ArenaLayout l, List<ObjectiveDef> objectives) {
        MapDefinition map = l.map();
        int fy = l.floorY();
        Random rnd = new Random(map.id().hashCode());
        int yards = 0;
        int barriers = 0;
        int attempts = 0;
        while ((yards < 14 || barriers < 60) && attempts++ < 4000) {
            int rx = (int) (map.minX() + 12 + rnd.nextInt((int) (map.maxX() - map.minX() - 24)));
            int rz = (int) (map.minZ() + 5 + rnd.nextInt((int) (map.maxZ() - map.minZ() - 10)));
            if (inSpawnZone(l, rx) || Math.abs(rz) < 5) {
                continue;
            }
            boolean nearObjective = false;
            for (ObjectiveDef o : objectives) {
                if (Math.abs(rx - o.x()) < 17 && Math.abs(rz - o.z()) < 17) {
                    nearObjective = true;
                }
            }
            if (nearObjective) {
                continue;
            }
            int ax = l.x0() + rx;
            int az = l.z0() + rz;
            if (yards < 14 && rnd.nextBoolean()) {
                int n = 1 + rnd.nextInt(3);
                for (int i = 0; i < n; i++) {
                    fillBox(level, ax, fy + 1, az + i * 3, ax + 5, fy + 2, az + i * 3 + 1, CONTAINERS[rnd.nextInt(CONTAINERS.length)]);
                }
                yards++;
            } else if (barriers < 60) {
                if (rnd.nextBoolean()) {
                    fillBox(level, ax, fy + 1, az, ax + 2, fy + 1 + rnd.nextInt(2), az, BARRIER);
                } else {
                    fillBox(level, ax, fy + 1, az, ax, fy + 1 + rnd.nextInt(2), az + 2, BARRIER);
                }
                barriers++;
            }
        }
    }

    // ------------------------------------------------------------------ buildings

    /** 9x9 bunker: 4 high with a roof, doors along the attack axis and narrow firing slits on the sides. */
    private static void bunker(ServerLevel level, int cx, int fy, int cz) {
        int half = 4;
        fillBox(level, cx - half, fy + 1, cz - half, cx + half, fy + 4, cz + half, WALL);
        fillBox(level, cx - half + 1, fy + 1, cz - half + 1, cx + half - 1, fy + 4, cz + half - 1, AIR);
        fillBox(level, cx - half, fy + 5, cz - half, cx + half, fy + 5, cz + half, WALL);
        fillBox(level, cx - half, fy + 1, cz - 1, cx - half, fy + 3, cz + 1, AIR);          // door west
        fillBox(level, cx + half, fy + 1, cz - 1, cx + half, fy + 3, cz + 1, AIR);          // door east
        for (int dx = -2; dx <= 2; dx += 2) {                                               // slits
            fillBox(level, cx + dx, fy + 2, cz - half, cx + dx, fy + 3, cz - half, AIR);
            fillBox(level, cx + dx, fy + 2, cz + half, cx + dx, fy + 3, cz + half, AIR);
        }
        set(level, cx, fy + 4, cz, LANTERN);
    }

    /** 15x11 warehouse: pillars, shelving, big doors, skylight in the roof. */
    private static void warehouse(ServerLevel level, int cx, int fy, int cz) {
        int hx = 7;
        int hz = 5;
        fillBox(level, cx - hx, fy + 1, cz - hz, cx + hx, fy + 6, cz + hz, WALL);
        fillBox(level, cx - hx + 1, fy + 1, cz - hz + 1, cx + hx - 1, fy + 6, cz + hz - 1, AIR);
        fillBox(level, cx - hx, fy + 7, cz - hz, cx + hx, fy + 7, cz + hz, WALL);
        fillBox(level, cx - 2, fy + 7, cz - 1, cx + 2, fy + 7, cz + 1, AIR);                // skylight
        fillBox(level, cx - hx, fy + 1, cz - 2, cx - hx, fy + 4, cz + 2, AIR);              // big door west
        fillBox(level, cx + hx, fy + 1, cz - 2, cx + hx, fy + 4, cz + 2, AIR);              // big door east
        for (int dx = -4; dx <= 4; dx += 4) {                                               // pillars
            for (int dz = -2; dz <= 2; dz += 4) {
                fillBox(level, cx + dx, fy + 1, cz + dz, cx + dx, fy + 5, cz + dz, WALL);
            }
        }
        fillBox(level, cx - 5, fy + 1, cz - hz + 1, cx - 3, fy + 2, cz - hz + 1, SHELF);    // shelves
        fillBox(level, cx + 3, fy + 1, cz + hz - 1, cx + 5, fy + 2, cz + hz - 1, SHELF);
        for (int dz = -1; dz <= 1; dz += 2) {
            for (int dx = -7; dx <= 7; dx += 14) {
                // windows high up
                fillBox(level, cx + dx, fy + 5, cz + dz * 3, cx + dx, fy + 5, cz + dz * 3, AIR);
            }
        }
    }

    /** 11x11 two-story tower with an inner staircase, windows and a roof. */
    private static void tower(ServerLevel level, int cx, int fy, int cz) {
        int half = 5;
        fillBox(level, cx - half, fy + 1, cz - half, cx + half, fy + 9, cz + half, WALL);
        fillBox(level, cx - half + 1, fy + 1, cz - half + 1, cx + half - 1, fy + 9, cz + half - 1, AIR);
        fillBox(level, cx - half, fy + 10, cz - half, cx + half, fy + 10, cz + half, WALL);
        // upper floor with a stair opening
        int sx = cx - 4;
        int sz = cz + 3;
        fillBox(level, cx - half + 1, fy + 5, cz - half + 1, cx + half - 1, fy + 5, cz + half - 1, WALL);
        fillBox(level, sx, fy + 5, sz, sx + 3, fy + 5, sz, AIR);
        for (int k = 0; k < 5; k++) {
            if (k > 0) {
                fillBox(level, sx + k, fy + 1, sz, sx + k, fy + k, sz, WALL);
            }
            set(level, sx + k, fy + 1 + k, sz, Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.WEST));
        }
        // ground-floor doors
        fillBox(level, cx - half, fy + 1, cz - 1, cx - half, fy + 3, cz + 1, AIR);
        fillBox(level, cx + half, fy + 1, cz - 1, cx + half, fy + 3, cz + 1, AIR);
        // windows on both floors (not on the door sides)
        for (int d = -3; d <= 3; d += 2) {
            for (int h = 2; h <= 3; h++) {
                set(level, cx + d, fy + h, cz - half, AIR);
                set(level, cx + d, fy + h, cz + half, AIR);
            }
            for (int h = 7; h <= 8; h++) {
                set(level, cx + d, fy + h, cz - half, AIR);
                set(level, cx + d, fy + h, cz + half, AIR);
                set(level, cx - half, fy + h, cz + d, AIR);
                set(level, cx + half, fy + h, cz + d, AIR);
            }
        }
        set(level, cx, fy + 4, cz, LANTERN);
        set(level, cx, fy + 9, cz, LANTERN);
    }

    private static void fillBox(ServerLevel level, int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    set(level, x, y, z, state);
                }
            }
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_CLIENTS);
    }
}
